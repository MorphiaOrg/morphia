package dev.morphia.critter.parser;

import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.net.URL;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.morphia.annotations.IdField;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.critter.CritterClassLoader;
import dev.morphia.critter.parser.generator.CritterGenerator;
import dev.morphia.critter.parser.generator.GenerationUtils;
import dev.morphia.critter.parser.generator.NestmateAccessorGenerator;
import dev.morphia.critter.parser.generator.PropertyAccessorGenerator;
import dev.morphia.critter.parser.generator.PropertyModelGenerator;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.MappingException;
import dev.morphia.mapping.PropertyDiscovery;
import dev.morphia.mapping.codec.pojo.ClassHierarchy;
import dev.morphia.mapping.conventions.DiscoveryRules;
import dev.morphia.mapping.conventions.DiscoveryRules.AccessorPair;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks.CallbackMethod;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks.DeclaredMethod;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.smallrye.classfile.Annotation;
import io.smallrye.classfile.AttributedElement;
import io.smallrye.classfile.ClassFile;
import io.smallrye.classfile.ClassModel;
import io.smallrye.classfile.FieldModel;
import io.smallrye.classfile.MethodModel;
import io.smallrye.classfile.attribute.RuntimeVisibleAnnotationsAttribute;

import static io.smallrye.classfile.Attributes.runtimeVisibleAnnotations;
import static io.smallrye.classfile.Attributes.signature;

/**
 * Discovers entity properties (fields or getter methods) from a parsed class model
 * and produces the corresponding {@link PropertyModelGenerator} instances.
 *
 * @hidden
 * @morphia.internal
 */
@MorphiaInternal
public class PropertyFinder {
    private static final Logger LOG = LoggerFactory.getLogger(PropertyFinder.class);

    private final CritterClassLoader classLoader;
    private final boolean runtimeMode;
    private final CritterGenerator critterGenerator;
    private final PropertyDiscovery propertyDiscovery;
    private final MorphiaConfig config;
    // each class's parsed classfile, read once however many times one generation pass walks the hierarchy
    private final Map<Class<?>, ClassModel> classModels = new HashMap<>();
    // the properties whose getter and setter the generated accessors can't call
    private final Set<String> uncallable = new HashSet<>();

    /**
     * @param critterGenerator the generator emitting the accessors
     * @param mapper           the mapper whose configuration discovers the properties
     * @param classLoader      the loader that receives the generated classes
     * @param runtimeMode      {@code true} to generate hidden nestmate accessors for runtime use
     */
    public PropertyFinder(CritterGenerator critterGenerator, Mapper mapper, CritterClassLoader classLoader, boolean runtimeMode) {
        this.classLoader = classLoader;
        this.runtimeMode = runtimeMode;
        this.critterGenerator = critterGenerator;
        this.propertyDiscovery = mapper.getConfig().propertyDiscovery();
        this.config = mapper.getConfig();
    }

    /**
     * An entity's property model generators and the accessors they use, which aren't defined or registered until
     * {@code accessors} is run. The accessors' bytecode is already generated and everything that can rule out generating the
     * entity has been checked, so a failed entity leaves nothing behind.
     *
     * @param models    the property model generators
     * @param classes   at build time, the classes {@code accessors} registers by name: the accessors and the woven classes,
     *                  which include the entity. Empty at runtime.
     * @param accessors emits the accessors
     */
    public record Properties(List<PropertyModelGenerator> models, Map<String, byte[]> classes, Runnable accessors) {
    }

    /**
     * Discovers properties from {@code standinType}'s classfile but generates accessor and model
     * bytecode targeting {@code targetType}. Used for {@code @ExternalEntity} stand-ins where the
     * stand-in carries Morphia annotations but the target is the type actually persisted.
     *
     * @param standinType the class describing the mapping: the entity itself, or an {@code @ExternalEntity} stand-in
     * @param targetType  the persisted class
     * @return the properties
     */
    public Properties find(Class<?> standinType, Class<?> targetType) {
        List<PropertyModelGenerator> models = new ArrayList<>();
        Map<String, byte[]> classes = new LinkedHashMap<>();
        Runnable accessors;
        if (propertyDiscovery == PropertyDiscovery.FIELDS) {
            List<FieldInfo> fields = discoverAllFields(standinType);
            checkIdField(standinType, targetType, fields.stream().map(FieldInfo::name).toList(),
                    fields.stream().anyMatch(f -> isAnnotatedId(f.visibleAnnotations())));
            if (!runtimeMode) {
                checkAotCompatibility(fields, standinType, targetType);
            }
            List<FieldInfo> generated = new ArrayList<>();
            for (FieldInfo field : fields) {
                PropertyModelGenerator model = new PropertyModelGenerator(config, targetType, standinType, classLoader, field,
                        runtimeMode);
                if (runtimeMode || isReachable(field, standinType, targetType)) {
                    generated.add(field);
                } else {
                    reflective(model, field.name(), targetType, standinType != targetType ? targetType : field.declaringClass());
                }
                models.add(model);
            }
            if (runtimeMode) {
                accessors = critterGenerator.nestmateAccessors(classLoader, generated.stream()
                        .map(field -> new NestmateAccessorGenerator(targetType, field))
                        .toList());
            } else {
                classes.putAll(weaveFieldAccessors(standinType, targetType, generated));
                for (FieldInfo field : generated) {
                    add(classes, new PropertyAccessorGenerator(targetType, classLoader, field));
                }
                accessors = () -> classes.forEach(classLoader::register);
            }
        } else {
            List<MethodInfo> methods = discoverPropertyMethods(standinType, standinType != targetType);
            checkIdField(standinType, targetType, methods.stream().map(m -> DiscoveryRules.propertyName(m.name())).toList(),
                    methods.stream().anyMatch(m -> isAnnotatedId(m.visibleAnnotations())));
            if (!runtimeMode) {
                checkAotMethodCompatibility(methods, standinType, targetType);
            }
            List<MethodInfo> generated = new ArrayList<>();
            for (MethodInfo method : methods) {
                PropertyModelGenerator model = new PropertyModelGenerator(config, targetType, standinType, classLoader, method,
                        runtimeMode);
                String property = DiscoveryRules.propertyName(method.name());
                if (!uncallable.contains(property) && hasCallableSetter(targetType, method, property)) {
                    generated.add(method);
                } else {
                    reflective(model, property, targetType, standinType != targetType ? targetType : method.declaringClass());
                }
                models.add(model);
            }
            if (runtimeMode) {
                accessors = critterGenerator.nestmateAccessors(classLoader, generated.stream()
                        .map(method -> new NestmateAccessorGenerator(targetType, method))
                        .toList());
            } else {
                classes.put(targetType.getName(), critterGenerator.methodAccessors(targetType, classModel(targetType), generated));
                for (MethodInfo method : generated) {
                    add(classes, new PropertyAccessorGenerator(targetType, classLoader, method));
                }
                accessors = () -> classes.forEach(classLoader::register);
            }
        }
        // as in ConfigureProperties, an explicit @Id wins over the entity's @IdField
        boolean explicitId = models.stream().anyMatch(PropertyModelGenerator::isAnnotatedId);
        if (explicitId) {
            models.forEach(PropertyModelGenerator::ignoreIdField);
        }
        return new Properties(models, classes, accessors);
    }

    /**
     * Gives a property whose field or methods the generated accessors can't reach a reflective accessor, so that only that
     * property is mapped by reflection rather than the whole entity.
     */
    private static void reflective(PropertyModelGenerator model, String property, Class<?> targetType, Class<?> owner) {
        LOG.debug("Critter can't generate an accessor for {}.{}; it uses a reflective one", targetType.getName(), property);
        model.reflectiveAccessor(owner);
    }

    /**
     * @return whether the accessor methods woven into a build-time model can reach {@code field}. One woven into the class
     *         declaring the field can. One woven into the entity can reach a field accessible from it, and, for an
     *         {@code @ExternalEntity} stand-in, a field that isn't private or that the target declares.
     */
    private static boolean isReachable(FieldInfo field, Class<?> standinType, Class<?> targetType) {
        if (standinType != targetType) {
            return (field.access() & ClassFile.ACC_PRIVATE) == 0 || field.declaringClass() == targetType;
        }
        return accessorOwner(field, standinType, targetType) == field.declaringClass() || isAccessibleFrom(field, targetType);
    }

    /**
     * @return whether the generated accessors can call the setter {@code getter} was paired with: an
     *         {@code @ExternalEntity} stand-in's accessors call the target's setter of that name, which may be private
     */
    private static boolean hasCallableSetter(Class<?> targetType, MethodInfo getter, String property) {
        try {
            GenerationUtils.setterType(targetType, getter, "set" + DiscoveryRules.titleCase(property),
                    MethodTypeDesc.ofDescriptor(getter.desc()).returnType());
            return true;
        } catch (UnsupportedOperationException e) {
            return false;
        }
    }

    private static void add(Map<String, byte[]> classes, PropertyAccessorGenerator generator) {
        classes.put(generator.getGeneratedType(), generator.generate());
    }

    private static final String ID_ANNOTATION_DESC = "Ldev/morphia/annotations/Id;";

    /**
     * As in {@code ConfigureProperties}, an {@code @IdField} that names no property fails the mapping unless a property
     * is annotated {@code @Id}. Checked before anything is generated, so a failed entity leaves nothing behind.
     */
    private static void checkIdField(Class<?> standinType, Class<?> targetType, List<String> properties, boolean explicitId) {
        DiscoveryRules.idFieldProperty((IdField) ClassHierarchy.annotations(standinType).get(IdField.class), explicitId,
                properties, targetType.getName());
    }

    private static boolean isAnnotatedId(List<Annotation> annotations) {
        return annotations != null && annotations.stream()
                .anyMatch(a -> ID_ANNOTATION_DESC.equals(a.classSymbol().descriptorString()));
    }

    private void checkAotCompatibility(List<FieldInfo> fields, Class<?> standinType, Class<?> targetType) {
        // the accessors are woven into the target's classfile
        classModel(targetType);
        boolean hasIdOnField = fields.stream().anyMatch(field -> isAnnotatedId(field.visibleAnnotations()));
        // An entity without an @Id (e.g., an embedded type) is fine to generate from its fields. Only an @Id on a
        // getter needs the runtime, which can pick the discovery mode that finds it.
        if (!hasIdOnField) {
            checkIdOnGetter(standinType, targetType);
        }
    }

    /**
     * Weaves the {@code __readXxx}/{@code __writeXxx} accessor methods for {@code fields}. Each field's accessors are woven into
     * the class declaring it when that class can be rewritten alongside the entity, so inherited private and package-private
     * fields are reachable; the entity inherits those methods. Fields from other superclasses (e.g. from a library) are woven
     * into the entity itself.
     * <p>
     * What is woven into a class depends only on that class, so subclasses sharing a superclass all produce the same bytes for
     * it.
     *
     * @return the woven classes' bytecode, by class name
     */
    private Map<String, byte[]> weaveFieldAccessors(Class<?> standinType, Class<?> targetType, List<FieldInfo> fields) {
        Map<String, byte[]> classes = new LinkedHashMap<>();
        if (standinType != targetType) {
            classes.put(targetType.getName(), critterGenerator.fieldAccessors(targetType, classModel(targetType), fields));
            return classes;
        }
        Set<Class<?>> owners = new LinkedHashSet<>();
        owners.add(targetType);
        for (FieldInfo field : fields) {
            owners.add(accessorOwner(field, standinType, targetType));
        }
        for (Class<?> owner : owners) {
            List<FieldInfo> ownerFields = owner == targetType ? fields : discoverAllFields(owner);
            List<FieldInfo> woven = ownerFields.stream()
                    .filter(field -> accessorOwner(field, owner, owner) == owner)
                    .filter(field -> field.declaringClass() == owner || isAccessibleFrom(field, owner))
                    .toList();
            classes.put(owner.getName(), critterGenerator.fieldAccessors(owner, classModel(owner), woven));
        }
        return classes;
    }

    /**
     * @return the class whose bytecode receives the accessor methods for {@code field}
     */
    private static Class<?> accessorOwner(FieldInfo field, Class<?> standinType, Class<?> targetType) {
        Class<?> declaring = field.declaringClass();
        return standinType == targetType && canWeave(declaring, targetType) ? declaring : targetType;
    }

    /**
     * A superclass can be rewritten alongside the entity when both were loaded from the same location, i.e. the same
     * output directory or jar. A superclass from a library must be left alone.
     */
    private static boolean canWeave(Class<?> type, Class<?> entity) {
        if (type == entity) {
            return true;
        }
        URL location = location(type);
        return location != null && location.equals(location(entity));
    }

    private static URL location(Class<?> type) {
        CodeSource codeSource = type.getProtectionDomain().getCodeSource();
        return codeSource != null ? codeSource.getLocation() : null;
    }

    private static boolean isAccessibleFrom(FieldInfo field, Class<?> owner) {
        int flags = field.access();
        if ((flags & (ClassFile.ACC_PUBLIC | ClassFile.ACC_PROTECTED)) != 0) {
            return true;
        }
        return (flags & ClassFile.ACC_PRIVATE) == 0
                && field.declaringClass().getPackageName().equals(owner.getPackageName())
                && field.declaringClass().getClassLoader() == owner.getClassLoader();
    }

    private void checkAotMethodCompatibility(List<MethodInfo> methods, Class<?> standinType, Class<?> targetType) {
        // the accessors are woven into the target's classfile
        classModel(targetType);
        // If @Id is missing from the discovered methods, look for it on any getter in the hierarchy.
        boolean hasIdInMethods = methods.stream().anyMatch(m -> isAnnotatedId(m.visibleAnnotations()));
        if (hasIdInMethods) {
            return;
        }
        checkIdOnGetter(standinType, targetType);
    }

    /**
     * Skips AOT when {@code @Id} is on a getter anywhere in the hierarchy: the entity relies on METHODS discovery for
     * its id, so the runtime must pick the discovery mode. The scan walks {@code standinType}'s hierarchy, which differs
     * from {@code targetType} for {@code @ExternalEntity} stand-ins.
     */
    private void checkIdOnGetter(Class<?> standinType, Class<?> targetType) {
        for (Class<?> cls = standinType; cls != null && cls != Object.class; cls = cls.getSuperclass()) {
            for (MethodModel method : classModel(cls).methods()) {
                if (isAnnotatedId(visibleAnnotations(method))) {
                    throw new UnsupportedOperationException(
                            "AOT skip: @Id on getter in " + targetType.getName()
                                    + "; entity requires runtime property discovery");
                }
            }
        }
    }

    private List<FieldInfo> discoverAllFields(Class<?> entityType) {
        List<FieldInfo> fields = new ArrayList<>();
        Map<String, Class<?>> seen = new LinkedHashMap<>();
        for (Class<?> declaringClass = entityType; declaringClass != null
                && declaringClass != Object.class; declaringClass = declaringClass.getSuperclass()) {
            for (FieldInfo field : discoverFields(classModel(declaringClass), declaringClass)) {
                Class<?> shadowing = seen.putIfAbsent(field.name(), declaringClass);
                if (shadowing != null) {
                    // as for reflection, whose field discovery maps both fields to the same name
                    throw new MappingException("Field '%s' in %s shadows a field in %s".formatted(field.name(),
                            shadowing.getName(), declaringClass.getName()));
                }
                fields.add(field);
            }
        }
        return fields;
    }

    /**
     * Finds the entity's annotated lifecycle methods in its class files and its superclasses'.
     *
     * @param type the entity
     * @return the methods, in the order they're called
     */
    public List<CallbackMethod> callbackMethods(Class<?> type) {
        return LifecycleCallbacks.callbackMethods(type, current -> classModel(current).methods().stream()
                .map(method -> new DeclaredMethod(method.methodName().stringValue(), method.methodType().stringValue(),
                        (method.flags().flagsMask() & ClassFile.ACC_STATIC) != 0, visibleAnnotations(method).stream()
                                .map(annotation -> annotation.classSymbol().descriptorString())
                                .toList()))
                .toList());
    }

    /**
     * @return the parsed classfile of {@code type}, read the first time this pass asks for it
     * @throws UnsupportedOperationException if the classfile can't be found, so that the entity is mapped another way
     *                                       rather than without the class's properties
     */
    private ClassModel classModel(Class<?> type) {
        ClassModel model = classModels.computeIfAbsent(type, GenerationUtils::readClassModel);
        if (model == null) {
            throw new UnsupportedOperationException("Critter can't find the class file for " + type.getName());
        }
        return model;
    }

    private List<FieldInfo> discoverFields(ClassModel classModel, Class<?> declaringClass) {
        List<FieldInfo> result = new ArrayList<>();
        for (FieldModel field : classModel.fields()) {
            List<Annotation> visible = visibleAnnotations(field);
            int flags = field.flags().flagsMask();
            if (!DiscoveryRules.isIgnoredField(flags, annotationNames(visible))) {
                String sig = field.findAttribute(signature())
                        .map(a -> a.signature().stringValue())
                        .orElse(null);
                result.add(new FieldInfo(
                        field.fieldName().stringValue(),
                        field.fieldType().stringValue(),
                        sig,
                        flags,
                        visible,
                        declaringClass));
            }
        }
        return result;
    }

    private static List<String> annotationNames(List<Annotation> annotations) {
        return annotations.stream()
                .map(a -> a.classSymbol().descriptorString())
                .map(desc -> desc.substring(1, desc.length() - 1).replace('/', '.'))
                .toList();
    }

    /**
     * Pairs getters and setters the way {@link dev.morphia.mapping.conventions.MethodDiscovery} does: within each class
     * of the hierarchy, with a subclass's pair hiding a superclass's for the same property.
     */
    private List<MethodInfo> discoverPropertyMethods(Class<?> entityType, boolean standin) {
        Map<String, MethodInfo> properties = new LinkedHashMap<>();
        for (Class<?> current = entityType; current != null && current != Object.class; current = current.getSuperclass()) {
            for (AccessorPair<MethodModel> pair : DiscoveryRules.accessorPairs(classModel(current).methods(),
                    m -> m.methodName().stringValue(), m -> m.flags().flagsMask())) {
                if (!properties.containsKey(pair.property())) {
                    properties.put(pair.property(), toMethodInfo(pair, current, entityType, standin));
                }
            }
        }
        return new ArrayList<>(properties.values());
    }

    /**
     * @return the getter, paired with its setter and carrying the setter's annotations too. The property is recorded as
     *         {@link #uncallable} if the generated accessors can't call the pair: they take the getter to be a
     *         {@code get}/{@code is} method with no parameters and the setter to be named for the property and take the
     *         getter's type, returning anything. Build-time accessors are woven into the entity, so they also can't call a
     *         superclass's private methods or those hidden from the entity's package: see {@link #isCallable}
     */
    private MethodInfo toMethodInfo(AccessorPair<MethodModel> pair, Class<?> declaringClass, Class<?> entityType,
            boolean standin) {
        MethodTypeDesc getter = MethodTypeDesc.ofDescriptor(pair.getter().methodType().stringValue());
        MethodTypeDesc setter = MethodTypeDesc.ofDescriptor(pair.setter().methodType().stringValue());
        String getterName = pair.getter().methodName().stringValue();
        boolean supported = (getterName.startsWith("get") || getterName.startsWith("is"))
                && getter.parameterCount() == 0
                && !getter.returnType().equals(ConstantDescs.CD_void)
                && pair.setter().methodName().stringValue().equals("set" + DiscoveryRules.titleCase(pair.property()))
                && setter.parameterCount() == 1
                && setter.parameterType(0).equals(getter.returnType())
                && isCallable(pair.getter().flags().flagsMask(), declaringClass, entityType, standin)
                && isCallable(pair.setter().flags().flagsMask(), declaringClass, entityType, standin);
        if (!supported) {
            uncallable.add(pair.property());
        }
        return toMethodInfo(pair.getter(), declaringClass).withSetter(toMethodInfo(pair.setter(), declaringClass));
    }

    /**
     * Whether the generated accessors can call a method. Runtime accessors are nestmates of the declaring class, so they
     * can call any. A method woven into the entity can call one the entity declares, a public or protected one it
     * inherits, or a package-private one declared in the entity's package by the same loader. An {@code @ExternalEntity}
     * stand-in's accessors call the target's methods of the same name, found as a non-private one.
     */
    private boolean isCallable(int flags, Class<?> declaringClass, Class<?> entityType, boolean standin) {
        if (standin) {
            return (flags & ClassFile.ACC_PRIVATE) == 0;
        }
        if (runtimeMode || declaringClass == entityType || (flags & (ClassFile.ACC_PUBLIC | ClassFile.ACC_PROTECTED)) != 0) {
            return true;
        }
        return (flags & ClassFile.ACC_PRIVATE) == 0
                && declaringClass.getPackageName().equals(entityType.getPackageName())
                && declaringClass.getClassLoader() == entityType.getClassLoader();
    }

    private MethodInfo toMethodInfo(MethodModel method, Class<?> declaringClass) {
        String sig = method.findAttribute(signature())
                .map(a -> a.signature().stringValue())
                .orElse(null);
        return new MethodInfo(
                method.methodName().stringValue(),
                method.methodType().stringValue(),
                sig,
                method.flags().flagsMask(),
                visibleAnnotations(method),
                declaringClass);
    }

    private List<Annotation> visibleAnnotations(AttributedElement element) {
        return element.findAttribute(runtimeVisibleAnnotations())
                .map(RuntimeVisibleAnnotationsAttribute::annotations)
                .orElse(List.of());
    }
}
