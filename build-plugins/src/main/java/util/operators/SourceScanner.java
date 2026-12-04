package util.operators;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jboss.forge.roaster.Roaster;
import org.jboss.forge.roaster.model.JavaType;
import org.jboss.forge.roaster.model.Type;
import org.jboss.forge.roaster.model.TypeVariable;
import org.jboss.forge.roaster.model.source.AnnotationTargetSource;
import org.jboss.forge.roaster.model.source.EnumConstantSource;
import org.jboss.forge.roaster.model.source.FieldHolderSource;
import org.jboss.forge.roaster.model.source.FieldSource;
import org.jboss.forge.roaster.model.source.JavaDocCapableSource;
import org.jboss.forge.roaster.model.source.JavaDocSource;
import org.jboss.forge.roaster.model.source.JavaEnumSource;
import org.jboss.forge.roaster.model.source.JavaInterfaceSource;
import org.jboss.forge.roaster.model.source.JavaSource;
import org.jboss.forge.roaster.model.source.MethodHolderSource;
import org.jboss.forge.roaster.model.source.MethodSource;
import org.jboss.forge.roaster.model.source.ParameterSource;
import org.jboss.forge.roaster.model.source.TypeHolderSource;
import org.jboss.forge.roaster.model.source.VisibilityScopedSource;

/**
 * Finds every operator tag on core's public API, with the javadoc label and anchor of each tagged element.
 */
public class SourceScanner {
    private static final Pattern OPERATOR = Pattern.compile("\\$\\$?[A-Za-z][A-Za-z0-9_]*|\\$|\\$\\[]|\\$\\[<identifier>]");

    private final List<String> errors = new ArrayList<>();
    private final Set<String> typeIndex = new TreeSet<>();
    private final Set<String> packages = new TreeSet<>();

    /**
     * @return the problems found while scanning; the data must not be published while there are any
     */
    public List<String> errors() {
        return errors;
    }

    /**
     * @param sourceRoot the root of the Java sources to scan
     * @return every operator tag on a public, non-internal element
     * @throws IOException if the sources can't be read
     */
    public List<TagUse> scan(Path sourceRoot) throws IOException {
        List<JavaSource<?>> types = new ArrayList<>();
        try (Stream<Path> files = Files.walk(sourceRoot)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).sorted().collect(Collectors.toList())) {
                String name = file.getFileName().toString();
                if (name.equals("package-info.java") || name.equals("module-info.java")) {
                    continue;
                }
                JavaType<?> type = Roaster.parse(JavaType.class, file.toFile());
                if (type instanceof JavaSource<?> source) {
                    collect(source, types);
                }
            }
        }
        for (JavaSource<?> type : types) {
            typeIndex.add(type.getCanonicalName());
            packages.add(type.getPackage());
        }

        List<TagUse> uses = new ArrayList<>();
        for (JavaSource<?> type : types) {
            scanType(type, uses);
        }
        return uses;
    }

    private void collect(JavaSource<?> type, List<JavaSource<?>> types) {
        types.add(type);
        if (type instanceof TypeHolderSource<?> holder) {
            for (JavaSource<?> nested : holder.getNestedTypes()) {
                collect(nested, types);
            }
        }
    }

    private void scanType(JavaSource<?> type, List<TagUse> uses) {
        if (!published(type)) {
            return;
        }
        tags(type.getJavaDoc(), type.getCanonicalName(), new Member(typeLabel(type), page(type)), true, uses);

        if (type instanceof MethodHolderSource<?> holder) {
            for (MethodSource<?> method : holder.getMethods()) {
                if (published(method, type)) {
                    String label = typeLabel(type) + "#" + method.getName() + signature(method, type, false);
                    String anchor = page(type) + "#" + method.getName() + signature(method, type, true);
                    tags(method.getJavaDoc(), label, new Member(label, anchor), false, uses);
                }
            }
        }
        if (type instanceof FieldHolderSource<?> holder) {
            for (FieldSource<?> field : holder.getFields()) {
                if (published(field, type)) {
                    String label = typeLabel(type) + "#" + field.getName();
                    tags(field.getJavaDoc(), label, new Member(label, page(type) + "#" + field.getName()), false, uses);
                }
            }
        }
        if (type instanceof JavaEnumSource enumType) {
            for (EnumConstantSource constant : enumType.getEnumConstants()) {
                if (!internal(constant)) {
                    String label = typeLabel(type) + "#" + constant.getName();
                    tags(constant.getJavaDoc(), label, new Member(label, page(type) + "#" + constant.getName()), false, uses);
                }
            }
        }
    }

    private void tags(JavaDocSource<?> javaDoc, String where, Member member, boolean typeTag, List<TagUse> uses) {
        javaDoc.getTags().forEach(tag -> {
            OperatorType type = OperatorType.forTag(tag.getName());
            if (type != null) {
                String operator = unescape(tag.getValue().trim());
                if (OPERATOR.matcher(operator).matches()) {
                    uses.add(new TagUse(type, operator, member, typeTag));
                } else {
                    errors.add(String.format("%s: @%s '%s' isn't an operator", where, type.tag(), operator));
                }
            }
        });
    }

    private static String unescape(String text) {
        return text.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
    }

    private boolean published(JavaSource<?> type) {
        for (JavaSource<?> current = type; current != null; current = current.getEnclosingType() == current ? null
                : current.getEnclosingType()) {
            JavaSource<?> enclosing = current.getEnclosingType() == current ? null : current.getEnclosingType();
            boolean inInterface = enclosing instanceof JavaInterfaceSource;
            if (!(current.isPublic() || inInterface && !current.isPrivate()) || internal(current)) {
                return false;
            }
        }
        return true;
    }

    private static <T extends VisibilityScopedSource<?> & JavaDocCapableSource<?> & AnnotationTargetSource<?, ?>> boolean published(
            T member, JavaSource<?> owner) {
        boolean visible = owner instanceof JavaInterfaceSource ? !member.isPrivate() : member.isPublic();
        return visible && !internal(member);
    }

    private static boolean internal(Object element) {
        if (element instanceof JavaDocCapableSource<?> documented && documented.hasJavaDoc()) {
            Set<String> names = documented.getJavaDoc().getTagNames();
            if (names.contains("@hidden") || names.contains("@morphia.internal")) {
                return true;
            }
        }
        if (element instanceof AnnotationTargetSource<?, ?> annotated) {
            return annotated.getAnnotations().stream()
                    .anyMatch(a -> a.getName().equals("MorphiaInternal") || a.getQualifiedName().endsWith(".MorphiaInternal"));
        }
        return false;
    }

    private static String typeLabel(JavaSource<?> type) {
        return type.getCanonicalName().substring(type.getPackage().length() + 1);
    }

    private static String page(JavaSource<?> type) {
        return type.getPackage().replace('.', '/') + "/" + typeLabel(type) + ".html";
    }

    private String signature(MethodSource<?> method, JavaSource<?> owner, boolean qualified) {
        return method.getParameters().stream()
                .map(parameter -> parameter(parameter, method, owner, qualified))
                .collect(Collectors.joining(",", "(", ")"));
    }

    private String parameter(ParameterSource<?> parameter, MethodSource<?> method, JavaSource<?> owner, boolean qualified) {
        Type<?> type = parameter.getType();
        String name = erase(type.getName());
        String resolved = qualified ? resolve(name, type, method, owner) : simpleName(name, method, owner);
        String suffix = "[]".repeat(type.isArray() ? type.getArrayDimensions() : 0);
        return resolved + suffix + (parameter.isVarArgs() ? "..." : "");
    }

    private String simpleName(String name, MethodSource<?> method, JavaSource<?> owner) {
        TypeVariable<?> variable = typeVariable(name, method, owner);
        if (variable != null) {
            return variable.getBounds().isEmpty() ? "Object" : simple(erase(variable.getBounds().get(0).getName()));
        }
        return simple(name);
    }

    private static String simple(String name) {
        // javadoc's labels keep a nested type's enclosing names only when the source does
        return name.contains(".") && Character.isLowerCase(name.charAt(0)) ? name.substring(name.lastIndexOf('.') + 1) : name;
    }

    private String resolve(String name, Type<?> type, MethodSource<?> method, JavaSource<?> owner) {
        if (type.isPrimitive()) {
            return name;
        }
        TypeVariable<?> variable = typeVariable(name, method, owner);
        if (variable != null) {
            if (variable.getBounds().isEmpty()) {
                return "java.lang.Object";
            }
            Type<?> bound = variable.getBounds().get(0);
            return resolve(erase(bound.getName()), bound, method, owner);
        }
        if (typeIndex.contains(name)) {
            return name;
        }
        String first = name.contains(".") ? name.substring(0, name.indexOf('.')) : name;
        String rest = name.substring(first.length());
        // a member type of the declaring type or one enclosing it shadows anything else by that name
        for (JavaSource<?> current = owner; current != null; current = current.getEnclosingType() == current ? null
                : current.getEnclosingType()) {
            String candidate = current.getCanonicalName() + "." + first;
            if (typeIndex.contains(candidate)) {
                return candidate + rest;
            }
        }
        // Roaster resolves single-type imports correctly, but can resolve a simple name through a static on-demand import
        // (import static a.b.Type.*) as a member of that type, so try the declaring package before trusting it
        String samePackage = owner.getPackage() + "." + name;
        if (typeIndex.contains(samePackage)) {
            return samePackage;
        }
        String qualified = erase(type.getQualifiedName());
        if (typeIndex.contains(qualified)) {
            return qualified;
        }
        if (!qualified.contains(".") || packages.stream().anyMatch(pkg -> qualified.startsWith(pkg + "."))) {
            errors.add(String.format("%s#%s: can't resolve parameter type %s", owner.getCanonicalName(), method.getName(), name));
        }
        return qualified;
    }

    private static TypeVariable<?> typeVariable(String name, MethodSource<?> method, JavaSource<?> owner) {
        if (method.getTypeVariable(name) != null) {
            return method.getTypeVariable(name);
        }
        for (JavaSource<?> current = owner; current != null; current = current.getEnclosingType() == current ? null
                : current.getEnclosingType()) {
            if (current instanceof org.jboss.forge.roaster.model.GenericCapable<?> generic && generic.getTypeVariable(name) != null) {
                return generic.getTypeVariable(name);
            }
        }
        return null;
    }

    private static String erase(String name) {
        int generic = name.indexOf('<');
        String erased = generic >= 0 ? name.substring(0, generic) : name;
        return erased.replace("[]", "").replace("...", "").trim();
    }
}
