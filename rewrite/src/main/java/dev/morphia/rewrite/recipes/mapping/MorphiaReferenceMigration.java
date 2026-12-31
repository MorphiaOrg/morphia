package dev.morphia.rewrite.recipes.mapping;

import java.util.Comparator;
import java.util.List;

import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;
import org.openrewrite.Cursor;
import org.openrewrite.ExecutionContext;
import org.openrewrite.NlsRewrite.Description;
import org.openrewrite.NlsRewrite.DisplayName;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.Tree;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.RemoveImport;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.Flag;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JRightPadded;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.Space;
import org.openrewrite.java.tree.TypeTree;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.marker.Markers;
import org.openrewrite.marker.SearchResult;

import static dev.morphia.rewrite.recipes.RewriteUtils.findMorphiaDependencies;
import static dev.morphia.rewrite.recipes.RewriteUtils.isSideEffectFree;

/**
 * Migrates the experimental {@code MorphiaReference<T>} wrapper, removed in 3.0, to a plain {@code T} property
 * annotated with {@code @Reference}.
 * <p>
 * {@code MorphiaReference} stored the referenced ids, or a DBRef for an entity of another type than the declared one, and
 * loaded the entities when {@code get()} was first called. The annotation keeps that: {@code lazy = true}, and
 * {@code idOnly = true} unless the declared type is an interface or abstract, which always holds other types. A final
 * class or a record can't be loaded through a lazy proxy, so its reference loads with the entity instead. So:
 * <ul>
 * <li>a {@code MorphiaReference<T>} field becomes a {@code T} field with the annotation, and a local variable,
 * parameter or return type of {@code MorphiaReference<T>} becomes {@code T};</li>
 * <li>{@code MorphiaReference.wrap(datastore, value)} becomes {@code value}, and {@code reference.get()} becomes
 * {@code reference}.</li>
 * </ul>
 * Some code can't be migrated automatically and is marked for a person to look at: a {@code MorphiaReference} used as
 * a type argument, such as {@code List<MorphiaReference<T>>}; calls to its other methods, such as {@code getIds()} or
 * {@code isResolved()}, and method references; a {@code get()} on its own as a statement or followed by a field read;
 * and a {@code wrap(..)} whose datastore argument has side effects.
 * <p>
 * In Kotlin, which the annotation can't be added to here, each use is marked instead.
 */
public class MorphiaReferenceMigration extends Recipe {
    private static final String MORPHIA_REFERENCE = "dev.morphia.mapping.experimental.MorphiaReference";

    private static final String REFERENCE = "dev.morphia.annotations.Reference";

    private static final MethodMatcher WRAP = new MethodMatcher(MORPHIA_REFERENCE + " wrap(..)");

    private static final MethodMatcher GET = new MethodMatcher(MORPHIA_REFERENCE + " get()", true);

    private static final MethodMatcher ANY = new MethodMatcher(MORPHIA_REFERENCE + " *(..)", true);

    /** Creates a new instance. */
    public MorphiaReferenceMigration() {
    }

    @Override
    public @DisplayName String getDisplayName() {
        return "Replace MorphiaReference with @Reference";
    }

    @Override
    public @Description String getDescription() {
        return "Replaces the removed experimental MorphiaReference wrapper with the referenced type, annotating fields with "
                + "@Reference(idOnly = true, lazy = true), which stores and loads them the way MorphiaReference did.";
    }

    @Override
    public @NotNull TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesType<>(MORPHIA_REFERENCE, true), new JavaVisitor<>() {
            // a MorphiaReference type left in the file, marked for a person, which still needs the import
            private boolean typeMarked;

            @Override
            public J visitCompilationUnit(J.CompilationUnit cu, ExecutionContext ctx) {
                typeMarked = false;
                J result = super.visitCompilationUnit(cu, ctx);
                if (result != cu) {
                    // the unwrapped declarations keep MorphiaReference in their types, so only forcing removes the import
                    if (!typeMarked) {
                        doAfterVisit(new RemoveImport<>(MORPHIA_REFERENCE, true));
                    }
                    doAfterVisit(new RemoveImport<>(MORPHIA_REFERENCE + ".wrap", true));
                }
                return result;
            }

            @Override
            public J visitVariableDeclarations(J.VariableDeclarations multiVariable, ExecutionContext ctx) {
                J.VariableDeclarations declarations = multiVariable;
                if (declarations.getTypeExpression() instanceof J.Identifier raw
                        && TypeUtils.isOfClassType(raw.getType(), MORPHIA_REFERENCE)) {
                    typeMarked = true;
                    return SearchResult.found(super.visitVariableDeclarations(declarations, ctx), "MorphiaReference was removed "
                            + "in 3.0: declare the referenced type with @Reference(idOnly = true, lazy = true) instead of the raw type");
                }
                boolean annotated = declarations.getLeadingAnnotations().stream()
                        .anyMatch(annotation -> TypeUtils.isOfClassType(annotation.getType(), REFERENCE));
                if (annotated && unwrappable(declarations.getTypeExpression())) {
                    return SearchResult.found(super.visitVariableDeclarations(declarations, ctx), "MorphiaReference was removed "
                            + "in 3.0: set idOnly and lazy on this @Reference to keep how MorphiaReference stored and loaded it");
                }
                if (unwrappable(declarations.getTypeExpression()) && plainCollection(
                        (J.ParameterizedType) declarations.getTypeExpression())) {
                    typeMarked = true;
                    return SearchResult.found(declarations, "MorphiaReference was removed in 3.0: declare this as a List, Set "
                            + "or Map of the referenced type with @Reference(idOnly = true, lazy = true), which 3.0 loads; it "
                            + "loads any other collection as a single reference");
                }
                if (!kotlin() && isField() && unwrappable(declarations.getTypeExpression())) {
                    declarations = JavaTemplate.builder(annotation(
                            (J.ParameterizedType) declarations.getTypeExpression()))
                            .javaParser(JavaParser.fromJavaVersion().classpath(findMorphiaDependencies()))
                            .imports(REFERENCE)
                            .build()
                            .apply(getCursor(), declarations.getCoordinates()
                                    .addAnnotation(Comparator.comparing(J.Annotation::getSimpleName)));
                    maybeAddImport(REFERENCE);
                }
                return super.visitVariableDeclarations(declarations, ctx);
            }

            @Override
            public J visitParameterizedType(J.ParameterizedType type, ExecutionContext ctx) {
                J.ParameterizedType visited = (J.ParameterizedType) super.visitParameterizedType(type, ctx);
                if (!TypeUtils.isOfClassType(visited.getClazz().getType(), MORPHIA_REFERENCE)) {
                    return visited;
                }
                // as a type argument, such as List<MorphiaReference<T>>, T alone would embed the entities
                if (kotlin() || !unwrappable(visited)
                        || getCursor().getParentTreeCursor().getValue() instanceof J.ParameterizedType) {
                    typeMarked = true;
                    return SearchResult.found(visited, "MorphiaReference was removed in 3.0: use the referenced type "
                            + "with @Reference(idOnly = true, lazy = true) on the property instead");
                }
                return ((J) visited.getTypeParameters().get(0)).withPrefix(visited.getPrefix());
            }

            @Override
            public J visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation visited = (J.MethodInvocation) super.visitMethodInvocation(method, ctx);
                if (kotlin() && (WRAP.matches(method) || GET.matches(method))) {
                    return SearchResult.found(visited, "MorphiaReference was removed in 3.0: use the referenced type with "
                            + "@Reference(idOnly = true, lazy = true) on the property instead");
                }
                Object parent = getCursor().getParentTreeCursor().getValue();
                if (WRAP.matches(method)) {
                    List<Expression> arguments = visited.getArguments();
                    // dropping the datastore argument must not drop what evaluating it does
                    if (!droppable(arguments.get(0)) || statement(parent)) {
                        return SearchResult.found(visited, "MorphiaReference was removed in 3.0: assign the value itself, "
                                + "keeping whatever evaluating the datastore argument does");
                    }
                    return grouped(arguments.get(arguments.size() - 1), parent, method).withPrefix(visited.getPrefix());
                }
                if (GET.matches(method) && visited.getSelect() != null) {
                    // a statement on its own loaded the reference; a field read on a lazy proxy wouldn't load it; and a
                    // raw MorphiaReference keeps its type, so get() still returns the wrapper
                    if (statement(parent) || parent instanceof J.FieldAccess access && access.getTarget() == method
                            || !(method.getSelect().getType() instanceof JavaType.Parameterized)) {
                        return SearchResult.found(visited, "MorphiaReference was removed in 3.0: the property now holds "
                                + "the entity, or a proxy that loads it when one of its methods is called");
                    }
                    return grouped(visited.getSelect(), parent, method).withPrefix(visited.getPrefix());
                }
                if (ANY.matches(method)) {
                    return SearchResult.found(visited, "%s() was removed with MorphiaReference in 3.0: the property now "
                            .formatted(method.getSimpleName()) + "holds the referenced entity itself");
                }
                return visited;
            }

            @Override
            public J visitMemberReference(J.MemberReference memberRef, ExecutionContext ctx) {
                J result = super.visitMemberReference(memberRef, ctx);
                JavaType.Method type = memberRef.getMethodType();
                return type != null && TypeUtils.isOfClassType(type.getDeclaringType(), MORPHIA_REFERENCE)
                        ? SearchResult.found(result, "MorphiaReference was removed in 3.0: replace this method reference, "
                                + "since the property now holds the referenced entity itself")
                        : result;
            }

            /**
             * @return true if the call is a statement of its own, where the expression that replaces it couldn't stand:
             *         a block's statement, the body of an if, a loop or a label, or a lambda's body, which may be void
             */
            private boolean statement(Object parent) {
                return parent instanceof J.Block || parent instanceof J.If || parent instanceof J.If.Else
                        || parent instanceof J.WhileLoop || parent instanceof J.DoWhileLoop || parent instanceof J.ForLoop
                        || parent instanceof J.ForEachLoop || parent instanceof J.Label || parent instanceof J.Lambda
                        || parent instanceof J.Case || parent instanceof J.ForLoop.Control;
            }

            /**
             * @return the expression that replaces the call, in parentheses where the call was a receiver and the expression
             *         binds less tightly than one, as {@code (ready ? a : b).name()} does
             */
            private Expression grouped(Expression replacement, Object parent, J.MethodInvocation call) {
                boolean receiver = parent instanceof J.MethodInvocation invocation && invocation.getSelect() == call
                        || parent instanceof J.FieldAccess access && access.getTarget() == call;
                boolean primary = replacement instanceof J.Identifier || replacement instanceof J.FieldAccess
                        || replacement instanceof J.MethodInvocation || replacement instanceof J.Parentheses<?>
                        || replacement instanceof J.Literal || replacement instanceof J.ArrayAccess;
                return receiver && !primary
                        ? new J.Parentheses<>(Tree.randomId(), Space.EMPTY, Markers.EMPTY,
                                JRightPadded.build(replacement.withPrefix(Space.EMPTY)))
                        : replacement;
            }

            /**
             * A datastore argument {@code wrap(..)} can drop: one without side effects, or a getter such as {@code getDs()}.
             */
            private boolean droppable(Expression datastore) {
                if (datastore instanceof J.MethodInvocation getter) {
                    return getter.getSimpleName().startsWith("get")
                            && getter.getArguments().stream().allMatch(J.Empty.class::isInstance)
                            && (getter.getSelect() == null || droppable(getter.getSelect()));
                }
                return isSideEffectFree(getCursor(), datastore);
            }

            private boolean kotlin() {
                return getCursor().firstEnclosing(J.CompilationUnit.class) == null;
            }

            private boolean isField() {
                Cursor parent = getCursor().getParentTreeCursor();
                return parent.getValue() instanceof J.Block && parent.getParentTreeCursor().getValue() instanceof J.ClassDeclaration;
            }

            /**
             * The annotation that stores and loads the property the way {@code MorphiaReference} did. It stored the ids,
             * but a DBRef for an entity of another type than the declared one, which an interface or abstract type always
             * holds, and only a type Morphia can subclass can be loaded through a lazy proxy.
             */
            private String annotation(J.ParameterizedType reference) {
                JavaType referenced = reference.getTypeParameters().get(0).getType();
                // a collection or map is proxied as a whole, so only its elements' types matter for idOnly
                if (referenced instanceof JavaType.Parameterized parameterized
                        && (TypeUtils.isAssignableTo("java.util.Collection", parameterized)
                                || TypeUtils.isAssignableTo("java.util.Map", parameterized))) {
                    List<JavaType> arguments = parameterized.getTypeParameters();
                    JavaType.FullyQualified element = TypeUtils.asFullyQualified(arguments.get(arguments.size() - 1));
                    return polymorphic(element) ? "@Reference(lazy = true)" : "@Reference(idOnly = true, lazy = true)";
                }
                JavaType.FullyQualified type = TypeUtils.asFullyQualified(referenced);
                // the proxy subclasses the type from a class loader of its own, so through a public class and a no-argument
                // constructor it can call
                boolean proxyable = type == null || type.getKind() == JavaType.FullyQualified.Kind.Interface
                        || type.hasFlags(Flag.Public) && !type.hasFlags(Flag.Final)
                                && type.getKind() != JavaType.FullyQualified.Kind.Record && constructible(type);
                if (polymorphic(type)) {
                    return proxyable ? "@Reference(lazy = true)" : "@Reference";
                }
                return proxyable ? "@Reference(idOnly = true, lazy = true)" : "@Reference(idOnly = true)";
            }

            private boolean plainCollection(J.ParameterizedType reference) {
                JavaType referenced = reference.getTypeParameters().get(0).getType();
                return TypeUtils.isAssignableTo("java.util.Collection", referenced)
                        && !TypeUtils.isAssignableTo("java.util.List", referenced)
                        && !TypeUtils.isAssignableTo("java.util.Set", referenced);
            }

            private boolean constructible(JavaType.FullyQualified type) {
                List<JavaType.Method> constructors = type.getMethods().stream().filter(JavaType.Method::isConstructor).toList();
                return constructors.isEmpty() || constructors.stream().anyMatch(constructor -> constructor.getParameterTypes().isEmpty()
                        && (constructor.hasFlags(Flag.Public) || constructor.hasFlags(Flag.Protected)));
            }

            private boolean polymorphic(JavaType.@Nullable FullyQualified type) {
                return type != null && (type.getKind() == JavaType.FullyQualified.Kind.Interface || type.hasFlags(Flag.Abstract));
            }

            /**
             * @return true if the type is a {@code MorphiaReference<T>}, which can be replaced with {@code T}
             */
            private boolean unwrappable(@Nullable TypeTree type) {
                return type instanceof J.ParameterizedType parameterized
                        && TypeUtils.isOfClassType(parameterized.getClazz().getType(), MORPHIA_REFERENCE)
                        && parameterized.getTypeParameters() != null
                        && parameterized.getTypeParameters().size() == 1
                        && !(parameterized.getTypeParameters().get(0) instanceof J.Wildcard);
            }
        });
    }
}
