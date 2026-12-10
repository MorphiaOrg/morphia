package dev.morphia.mapping.codec.pojo;

import java.lang.annotation.Annotation;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import com.mongodb.WriteConcern;
import com.mongodb.lang.NonNull;
import com.mongodb.lang.Nullable;

import dev.morphia.EntityListener;
import dev.morphia.MorphiaDatastore;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.EntityListeners;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.ShardKeys;
import dev.morphia.annotations.Version;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.InstanceCreatorFactory;
import dev.morphia.mapping.InstanceCreatorFactoryImpl;
import dev.morphia.mapping.MappingException;
import dev.morphia.mapping.codec.Conversions;
import dev.morphia.mapping.codec.MorphiaInstanceCreator;
import dev.morphia.mapping.internal.Instantiator;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks.CallbackMethod;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks.MethodCall;
import dev.morphia.sofia.Sofia;

import org.bson.Document;

import static java.lang.String.format;
import static java.util.Arrays.stream;
import static java.util.Collections.emptyList;

/**
 * A model of metadata about a type
 *
 * @hidden
 * @morphia.internal
 * @since 2.0
 */
@MorphiaInternal
@SuppressWarnings({ "unchecked", "deprecation" })
public class EntityModel {

    private final Map<Class<? extends Annotation>, Annotation> annotations = new HashMap<>();
    private final Map<String, PropertyModel> propertyModelsByName = new UniqueMap();
    private final Collection<PropertyModel> propertyView = Collections.unmodifiableCollection(propertyModelsByName.values());
    final Map<String, PropertyModel> propertyModelsByMappedName = new UniqueMap();

    private List<PropertyModel> shardKeys;

    private InstanceCreatorFactory creatorFactory;
    // generated instantiators, by their constructor's descriptor
    private final Map<String, Instantiator> instantiators = new HashMap<>();
    private boolean discriminatorEnabled;
    private String discriminatorKey;
    private String discriminator;
    private Class<?> type;
    private String collectionName;
    private final Set<EntityModel> subtypes = new CopyOnWriteArraySet<>();
    // the models this one is a direct subtype of, so a change below can invalidate every ancestor's subtype list
    private final Set<EntityModel> parents = new CopyOnWriteArraySet<>();
    // bumped whenever a subtype is linked anywhere below this model
    private final AtomicLong subtypesVersion = new AtomicLong();
    // every subtype below this model and the discriminators of the hierarchy, as of a subtypesVersion; rebuilt on first
    // use after a change
    private volatile HierarchySnapshot hierarchy;
    // the @Entity write concern, looked up by name on first use
    @Nullable
    private volatile Optional<WriteConcern> writeConcern;
    private EntityModel superClass;
    private PropertyModel idProperty;
    private PropertyModel versionProperty;
    // the entity's annotated lifecycle methods, as its mapper discovered them; a copy reuses them rather than rediscovering
    private List<MethodCall> lifecycleMethods = List.of();
    // its own callbacks, without the global listeners; set up with the listeners
    @Nullable
    private LifecycleCallbacks callbacks;
    // its callbacks followed by those of the global listeners last asked for
    @Nullable
    private volatile LifecycleCallbacks chain;

    public EntityModel(Class<?> type) {
        if (!Modifier.isStatic(type.getModifiers()) && type.isMemberClass()) {
            throw new MappingException(Sofia.noInnerClasses(type.getName()));
        }
        this.type = type;
        creatorFactory = new InstanceCreatorFactoryImpl(this);
    }

    public EntityModel(EntityModel other) {
        type = other.type;

        discriminatorEnabled = other.discriminatorEnabled;
        discriminatorKey = other.discriminatorKey;
        discriminator = other.discriminator;

        this.annotations.putAll(other.annotations);
        other.propertyModelsByName.values()
                .forEach(otherProperty -> {
                    // PropertyModel's copy constructor already copies loadNames verbatim, so
                    // just register them against this (new) EntityModel's lookup map directly.
                    // Routing through alternateNames() here would re-append the same names onto
                    // loadNames on every clone, and would throw on any name also registered by
                    // addProperty() (e.g. a load name equal to the property's own mapped name) —
                    // harmless on a single clone since propertyModelsByMappedName starts empty,
                    // but a duplicate re-processed on a second clone (e.g. a session copy of a
                    // cloned mapper) trips EntityModel.UniqueMap's duplicate check.
                    PropertyModel model = new PropertyModel(this, otherProperty);
                    addProperty(model);
                    model.getLoadNames().forEach(name -> propertyModelsByMappedName.putIfAbsent(name, model));
                });

        ShardKeys shardKeys = getAnnotation(ShardKeys.class);
        if (shardKeys != null) {
            this.shardKeys = stream(shardKeys.value())
                    .map(k -> getProperty(k.value()))
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        } else {
            this.shardKeys = emptyList();
        }

        this.collectionName = other.collectionName;
        instantiators.putAll(other.instantiators);
        creatorFactory = new InstanceCreatorFactoryImpl(this);

        PropertyModel otherId = other.idProperty;
        idProperty = otherId != null ? getProperty(otherId.getName()) : null;

        PropertyModel otherVersion = other.versionProperty;
        versionProperty = otherVersion != null ? getProperty(otherVersion.getName()) : null;

        lifecycleMethods = other.lifecycleMethods;
        initializeListeners();
    }

    public boolean addProperty(PropertyModel property) {
        var added = propertyModelsByName.putIfAbsent(property.getName(), property) == null;
        added &= propertyModelsByMappedName.put(property.getMappedName(), property) == null;

        if (added) {
            property.slot(propertyModelsByName.size() - 1);
            if (property.hasAnnotation(Id.class)) {
                idProperty = property;
            } else if (property.hasAnnotation(Version.class)) {
                versionProperty = property;
            }
        }
        return added;
    }

    /**
     * @param name the Java name of the property
     * @return the property with that Java name, or null. Unlike {@link #getProperty(String)}, this doesn't match mapped
     *         names.
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public PropertyModel getPropertyByName(String name) {
        return propertyModelsByName.get(name);
    }

    /**
     * Renames a registered property, re-keying it in both the name and mapped-name lookups. The property keeps its
     * position, so the order properties are encoded in doesn't change. Alternate (load) names are left as they are, and
     * the old mapped name keeps resolving to the property if it's also one of them.
     *
     * @param property   the registered property to rename
     * @param name       the new Java name
     * @param mappedName the new mapped (document) name
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public void renameProperty(PropertyModel property, String name, String mappedName) {
        rekey(propertyModelsByName, property.getName(), name, property);
        if (property.getLoadNames().contains(property.getMappedName())) {
            // the old mapped name is also a declared load name, so it must keep resolving to the property
            if (propertyModelsByMappedName.get(mappedName) != property) {
                propertyModelsByMappedName.put(mappedName, property);
            }
        } else {
            rekey(propertyModelsByMappedName, property.getMappedName(), mappedName, property);
        }
        property.name(name)
                .mappedName(mappedName);
    }

    private void rekey(Map<String, PropertyModel> map, String oldKey, String newKey, PropertyModel property) {
        if (map.get(oldKey) != property) {
            throw new IllegalArgumentException("%s isn't registered as '%s' on %s".formatted(property, oldKey, type.getName()));
        }
        if (oldKey.equals(newKey)) {
            return;
        }
        List<Map.Entry<String, PropertyModel>> entries = new ArrayList<>(map.entrySet());
        map.clear();
        for (Map.Entry<String, PropertyModel> entry : entries) {
            String key = entry.getKey().equals(oldKey) ? newKey : entry.getKey();
            // the property may already be registered under the new name, e.g. as an alternate name; keep one entry
            if (map.get(key) != entry.getValue()) {
                map.put(key, entry.getValue());
            }
        }
    }

    public void annotation(Annotation annotation) {
        annotations.putIfAbsent(annotation.annotationType(), annotation);
    }

    /**
     * Invokes any lifecycle methods
     *
     * @param event     the event to run
     * @param entity    the entity to use
     * @param document  the document used in persistence, or null when no listener for the event takes one
     * @param datastore the Datastore to use
     */
    public void callLifecycleMethods(Class<? extends Annotation> event, Object entity, @Nullable Document document,
            MorphiaDatastore datastore) {
        lifecycle(datastore.getMapper().getGlobalListeners()).invoke(event, entity, document, datastore);
    }

    /**
     * @param globalListeners the mapper's configured global listeners
     * @return the entity's resolved callbacks, followed by the global listeners'
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public LifecycleCallbacks lifecycle(List<EntityListener<?>> globalListeners) {
        LifecycleCallbacks resolved = chain;
        // a model belongs to one mapper, whose list doesn't change, so this is worked out once
        if (resolved == null || resolved.globalListeners() != globalListeners) {
            resolved = callbacks().withGlobals(globalListeners, getType());
            chain = resolved;
        }
        return resolved;
    }

    public void discriminator(String discriminator) {
        this.discriminator = discriminator;
    }

    public EntityModel discriminatorKey(String discriminatorKey) {
        this.discriminatorKey = discriminatorKey;
        return this;
    }

    public EntityModel discriminatorEnabled(boolean discriminatorEnabled) {
        this.discriminatorEnabled = discriminatorEnabled;
        return this;
    }

    /**
     * @param clazz the annotation class
     * @param <A>   the annotation type
     * @return the annotation instance or null if not found
     */
    @Nullable
    public <A extends Annotation> A getAnnotation(Class<A> clazz) {
        return (A) annotations.get(clazz);
    }

    /**
     * @return the mapped collection name for the type
     */
    @NonNull
    public final String collectionName() {
        if (collectionName == null) {
            throw new MappingException(Sofia.noMappedCollection(getType().getName()));
        }
        return collectionName;
    }

    public EntityModel collectionName(String collectionName) {
        this.collectionName = collectionName;
        return this;
    }

    /**
     * @return the shard keys
     */
    public List<PropertyModel> getShardKeys() {
        if (shardKeys == null) {
            ShardKeys ann = getAnnotation(ShardKeys.class);
            if (ann != null) {
                shardKeys = stream(ann.value())
                        .map(k -> getProperty(k.value()))
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList());
            } else {
                shardKeys = emptyList();
            }
        }
        return shardKeys;
    }

    /**
     * @return the discriminator
     */
    public final String discriminator() {
        return discriminator;
    }

    /**
     * @return the discriminator key
     */
    public final String discriminatorKey() {
        return discriminatorKey;
    }

    /**
     * @return the entityAn
     */
    @Nullable
    public Entity getEntityAnnotation() {
        return getAnnotation(Entity.class);
    }

    /**
     * @return the write concern named by {@link Entity#concern()}, or null if none is named
     * @throws MappingException if the name isn't one of {@link WriteConcern}'s
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @Nullable
    public final WriteConcern writeConcern() {
        Optional<WriteConcern> concern = writeConcern;
        if (concern == null) {
            Entity entity = getEntityAnnotation();
            String name = entity != null ? entity.concern() : "";
            WriteConcern named = name.isEmpty() ? null : WriteConcern.valueOf(name);
            if (!name.isEmpty() && named == null) {
                // an unknown name mustn't quietly fall back to the database's default concern
                throw new MappingException("Unknown write concern '%s' on %s".formatted(name, type.getName()));
            }
            concern = Optional.ofNullable(named);
            writeConcern = concern;
        }
        return concern.orElse(null);
    }

    /**
     * @return the model for the id property
     */
    @Nullable
    public PropertyModel getIdProperty() {
        return idProperty;
    }

    @Nullable
    public void setIdProperty(PropertyModel model) {
        idProperty = model;
    }

    /**
     * @param conversions the Conversions instance to use
     * @return a new InstanceCreator instance for the ClassModel
     */
    public MorphiaInstanceCreator getInstanceCreator(Conversions conversions) {
        return creatorFactory.create(conversions);
    }

    /**
     * @param constructor the constructor
     * @return the instantiator generated for the constructor, or null if there isn't one
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @Nullable
    public Instantiator getInstantiator(Constructor<?> constructor) {
        return instantiators.isEmpty() ? null
                : instantiators.get(MethodType.methodType(void.class, constructor.getParameterTypes()).toMethodDescriptorString());
    }

    /**
     * @param descriptor   the descriptor of the constructor the instantiator calls
     * @param instantiator the instantiator
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public void instantiator(String descriptor, Instantiator instantiator) {
        instantiators.put(descriptor, instantiator);
    }

    /**
     * @return the name of this model
     */
    public String getName() {
        return type.getSimpleName();
    }

    /**
     * Returns all the properties on this model annotated by the given type
     *
     * @param type the annotation type
     * @return the list of properties
     */
    public List<PropertyModel> getProperties(Class<? extends Annotation> type) {
        return propertyModelsByName.values().stream()
                .filter(model -> model.hasAnnotation(type))
                .collect(Collectors.toList());
    }

    /**
     * Returns all the properties on this model
     *
     * @return the list of properties
     */
    public List<PropertyModel> getProperties() {
        return new ArrayList<>(propertyModelsByName.values());
    }

    /**
     * A live, read-only view of this model's properties for the codecs, which iterate them for every document and so
     * shouldn't pay for the copy {@link #getProperties()} makes.
     */
    Collection<PropertyModel> properties() {
        return propertyView;
    }

    /**
     * @param name the property name
     * @return the named PropertyModel or null if it does not exist
     */
    @Nullable
    public PropertyModel getProperty(@Nullable String name) {
        if (name == null) {
            return null;
        }
        // not getOrDefault: its default argument would be looked up every time
        PropertyModel property = propertyModelsByMappedName.get(name);
        return property != null ? property : propertyModelsByName.get(name);
    }

    /**
     * Get the subtypes of this model
     *
     * @return the subtypes
     */
    public Set<EntityModel> getSubtypes() {
        return new HashSet<>(allSubtypes());
    }

    /**
     * @return every subtype below this model, nearest first, each once. Cached until a subtype is linked anywhere below
     *         this model.
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public List<EntityModel> allSubtypes() {
        return hierarchySnapshot().subtypes();
    }

    /**
     * @param polymorphic true to include the discriminators of every subtype
     * @return this model's discriminator, then, if polymorphic, those of its subtypes in {@link #allSubtypes()} order.
     *         The list is unmodifiable and cached like the subtypes.
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public List<String> discriminatorValues(boolean polymorphic) {
        return polymorphic ? hierarchySnapshot().discriminators() : List.of(discriminator());
    }

    private HierarchySnapshot hierarchySnapshot() {
        long version = subtypesVersion.get();
        HierarchySnapshot cached = hierarchy;
        if (cached != null && cached.version() == version) {
            return cached;
        }
        // a model can be reached along several paths (e.g. linked under an interface and under its superinterface), so
        // expand each one only once
        Set<EntityModel> found = new LinkedHashSet<>();
        Deque<EntityModel> pending = new ArrayDeque<>(subtypes);
        while (!pending.isEmpty()) {
            EntityModel subtype = pending.removeFirst();
            if (found.add(subtype)) {
                pending.addAll(subtype.subtypes);
            }
        }
        // links don't say how far down a subtype is: one mapped before its superclass is linked under a farther ancestor
        // and stays there, so order by actual inheritance distance (stable, so ties keep link order)
        List<EntityModel> ordered = new ArrayList<>(found);
        Map<EntityModel, Integer> distances = new HashMap<>();
        for (EntityModel subtype : ordered) {
            distances.put(subtype, distanceFrom(subtype.getType()));
        }
        ordered.sort(Comparator.comparingInt(distances::get));
        List<EntityModel> models = List.copyOf(ordered);
        List<String> discriminators = new ArrayList<>();
        discriminators.add(discriminator());
        models.forEach(model -> discriminators.add(model.discriminator()));
        // tagged with the version read before walking, so a subtype linked during the walk makes it stale at once
        HierarchySnapshot current = new HierarchySnapshot(version, models, Collections.unmodifiableList(discriminators));
        hierarchy = current;
        return current;
    }

    /**
     * @return the fewest superclass or interface steps from the given type up to this model's type
     */
    private int distanceFrom(Class<?> subtype) {
        Map<Class<?>, Integer> steps = new HashMap<>();
        Deque<Class<?>> pending = new ArrayDeque<>();
        steps.put(subtype, 0);
        pending.add(subtype);
        while (!pending.isEmpty()) {
            Class<?> current = pending.removeFirst();
            int step = steps.get(current);
            if (current == type) {
                return step;
            }
            List<Class<?>> parents = new ArrayList<>(Arrays.asList(current.getInterfaces()));
            if (current.getSuperclass() != null) {
                parents.add(0, current.getSuperclass());
            }
            for (Class<?> parent : parents) {
                if (steps.putIfAbsent(parent, step + 1) == null) {
                    pending.add(parent);
                }
            }
        }
        return Integer.MAX_VALUE;
    }

    private void subtypesChanged() {
        // an ancestor can be reached along many paths (a model is linked under every interface it inherits), so visit
        // each one once; following every path is exponential in the depth of an interface chain
        Set<EntityModel> visited = new HashSet<>();
        Deque<EntityModel> pending = new ArrayDeque<>();
        pending.add(this);
        while (!pending.isEmpty()) {
            EntityModel model = pending.removeFirst();
            if (visited.add(model)) {
                model.subtypesVersion.incrementAndGet();
                pending.addAll(model.parents);
            }
        }
    }

    /**
     * The hierarchy below a model as of a {@code subtypesVersion}.
     *
     * @param version        the version it was built at
     * @param subtypes       every subtype below the model, nearest first, without the model itself
     * @param discriminators the model's own discriminator, then those of {@code subtypes} in the same order
     */
    private record HierarchySnapshot(long version, List<EntityModel> subtypes, List<String> discriminators) {
    }

    /**
     * Adds a direct subtype: a subclass, or a class implementing this interface. The subtype's
     * {@link #getSuperClass() superclass} is set only if this model is its actual superclass.
     *
     * @param subtype the subtype
     */
    public void addSubtype(EntityModel subtype) {
        subtypes.add(subtype);
        subtype.parents.add(this);
        if (subtype.getType().getSuperclass() == type) {
            subtype.superClass = this;
        }
        subtypesChanged();
    }

    /**
     * @return the model of the superclass of this type or null
     */
    @Nullable
    public EntityModel getSuperClass() {
        return superClass;
    }

    /**
     * @return the type of this model
     */
    public Class<?> getType() {
        return type;
    }

    public void setType(Class<?> type) {
        this.type = type;
    }

    /**
     * Creates the TypeData of a property's type, resolving the type variables this type's superclasses declare.
     *
     * @param genericType the property's generic type, as declared in this type or one of its superclasses
     * @return the TypeData
     */
    public TypeData<?> getTypeData(Type genericType) {
        return TypeData.get(TypeResolver.resolve(type, genericType));
    }

    /**
     * @return the version property for the class
     */
    @Nullable
    public PropertyModel getVersionProperty() {
        return versionProperty;
    }

    public void setVersionProperty(PropertyModel model) {
        versionProperty = model;
    }

    /**
     * @param type the lifecycle event type
     * @return true if that even has been configured
     */
    public boolean hasLifecycle(Class<? extends Annotation> type) {
        return !callbacks().calls(type).isEmpty();
    }

    /**
     * @param type the lifecycle event type
     * @return true if one of this model's own listeners takes the {@code Document} for that event
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public boolean lifecycleUsesDocument(Class<? extends Annotation> type) {
        return callbacks().usesDocument(type);
    }

    /**
     * Creates the instances of the {@code @EntityListeners} classes and resolves the entity's own callbacks, with the
     * annotated methods its mapper found. Whatever builds the model ({@link ReflectiveEntityModelBuilder}, or a generated
     * {@code CritterEntityModel}) must call this after its properties have been set up.
     *
     * @param methods the entity's annotated lifecycle methods, in {@link LifecycleCallbacks#callbackMethods} order
     * @throws MappingException if an {@code @EntityListeners} class can't be created, implements none of the per-event
     *                          listener interfaces, or declares annotated lifecycle methods, or the entity implements
     *                          two listener interfaces for one event
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public void initializeListeners(List<CallbackMethod> methods) {
        lifecycleMethods = LifecycleCallbacks.bind(getType(), methods);
        initializeListeners();
    }

    private LifecycleCallbacks callbacks() {
        // a model whose listeners were never set up has no callbacks of its own
        LifecycleCallbacks own = callbacks;
        return own != null ? own : LifecycleCallbacks.none(getType());
    }

    private void initializeListeners() {
        List<EntityListener<?>> listeners = new ArrayList<>();
        final EntityListeners entityLisAnn = getAnnotation(EntityListeners.class);
        if (entityLisAnn != null) {
            for (Class<? extends EntityListener<?>> type : entityLisAnn.value()) {
                listeners.add(LifecycleCallbacks.create(type));
            }
        }
        callbacks = LifecycleCallbacks.resolve(getType(), listeners, lifecycleMethods);
        chain = null;
    }

    @Override
    public String toString() {
        String properties = propertyModelsByName.values().stream()
                .map(PropertyModel::toString)
                .collect(Collectors.joining(", "));
        return format("%s<%s> { %s } ", EntityModel.class.getSimpleName(), type.getSimpleName(), properties);
    }

    /**
     * This is an internal method subject to change without notice.
     *
     * @return true if the EntityModel is abstract
     * @since 1.3
     */
    public final boolean isAbstract() {
        return Modifier.isAbstract(getType().getModifiers());
    }

    /**
     * @return true if the EntityModel is an interface
     */
    public final boolean isInterface() {
        return getType().isInterface();
    }

    /**
     * @return true if the discriminator should be used
     */
    public final boolean useDiscriminator() {
        return discriminatorEnabled;
    }

    private class UniqueMap extends LinkedHashMap<String, PropertyModel> {
        @Override
        public PropertyModel put(String name, PropertyModel value) {
            PropertyModel propertyModel = putIfAbsent(name, value);
            if (propertyModel != null) {
                throw new MappingException(Sofia.duplicatedMappedName(type.getCanonicalName(), name));
            }
            return propertyModel;
        }
    }
}
