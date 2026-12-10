package dev.morphia.rewrite.recipes.mapping;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.NlsRewrite.Description;
import org.openrewrite.NlsRewrite.DisplayName;
import org.openrewrite.Recipe;
import org.openrewrite.Tree;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.Loop;
import org.openrewrite.java.tree.TypeTree;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.marker.SearchResult;

import static dev.morphia.rewrite.recipes.RewriteUtils.isKotlin;

/**
 * An OpenRewrite recipe that migrates a custom {@code DiscriminatorFunction} from 2.x's {@code compute(EntityModelBuilder builder)}
 * to 3.0's {@code public String compute(Class<?> type)}. A body that only reads {@code builder.type()} is rewritten to use
 * {@code type}; one that uses the builder for anything else is marked for review, since 3.0 only passes the class.
 */
public class DiscriminatorFunctionMigration extends Recipe {
    /** Creates a new instance. */
    public DiscriminatorFunctionMigration() {
    }

    private static final String FUNCTION = "dev.morphia.mapping.DiscriminatorFunction";

    private static final String BUILDER = "dev.morphia.mapping.codec.pojo.EntityModelBuilder";

    @Override
    public @DisplayName String getDisplayName() {
        return "Migrate DiscriminatorFunction.compute(EntityModelBuilder)";
    }

    @Override
    public @Description String getDescription() {
        return "Rewrites a custom DiscriminatorFunction's compute(EntityModelBuilder) to 3.0's compute(Class<?>).";
    }

    @Override
    public @NotNull TreeVisitor<?, ExecutionContext> getVisitor() {
        return new JavaIsoVisitor<>() {
            @Override
            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                J.MethodDeclaration m = super.visitMethodDeclaration(method, ctx);
                JavaType.Method type = m.getMethodType();
                if (!m.getSimpleName().equals("compute") || type == null
                        || !TypeUtils.isAssignableTo(FUNCTION, type.getDeclaringType())
                        || type.getParameterTypes().size() != 1 || !TypeUtils.isOfClassType(type.getParameterTypes().get(0), BUILDER)) {
                    return m;
                }
                J.Identifier builder = ((J.VariableDeclarations) m.getParameters().get(0)).getVariables().get(0).getName();
                if (needsReview(m.getBody(), builder)) {
                    return SearchResult.found(m, "3.0's compute(Class<?> type) only receives the entity's class: migrate by hand");
                }
                JavaType classType = JavaType.ShallowClass.build("java.lang.Class");
                J.VariableDeclarations decl = (J.VariableDeclarations) m.getParameters().get(0);
                J.VariableDeclarations.NamedVariable variable = decl.getVariables().get(0);
                JavaType.Variable fieldType = variable.getName().getFieldType() == null ? null
                        : variable.getName().getFieldType().withName("type").withType(classType);
                TypeTree typeExpression = decl.getTypeExpression();
                // an identifier holding the whole generic type prints as written in either language
                decl = decl.withTypeExpression(new J.Identifier(Tree.randomId(), typeExpression.getPrefix(), typeExpression.getMarkers(),
                        List.of(), isKotlin(getCursor()) ? "Class<*>" : "Class<?>", classType, null))
                        .withVariables(List.of(variable.withName(variable.getName().withSimpleName("type").withType(classType)
                                .withFieldType(fieldType)).withVariableType(fieldType)));
                JavaType.Method methodType = type.withParameterTypes(List.of(classType)).withParameterNames(List.of("type"));
                J.MethodDeclaration rewritten = m.withParameters(List.of(decl)).withMethodType(methodType)
                        .withName(m.getName().withType(methodType));
                rewritten = rewritten.withBody((J.Block) new JavaVisitor<Integer>() {
                    @Override
                    public J visitMethodInvocation(J.MethodInvocation invocation, Integer p) {
                        if (isBuilderType(invocation, builder)) {
                            return new J.Identifier(Tree.randomId(), invocation.getPrefix(), invocation.getMarkers(), List.of(), "type",
                                    classType, fieldType);
                        }
                        return super.visitMethodInvocation(invocation, p);
                    }
                }.visit(rewritten.getBody(), 0));
                // the 3.0 method is public, and an override can't narrow 2.x's protected
                rewritten = rewritten.withModifiers(ListUtils.map(rewritten.getModifiers(),
                        mod -> mod.getType() == J.Modifier.Type.Protected
                                ? mod.withType(J.Modifier.Type.Public).withKeyword(mod.getKeyword() == null ? null : "public")
                                : mod));
                maybeRemoveImport(BUILDER);
                return rewritten;
            }
        };
    }

    private static boolean isBuilderType(J.MethodInvocation invocation, J.Identifier builder) {
        return invocation.getSimpleName().equals("type") && invocation.getArguments().stream().allMatch(a -> a instanceof J.Empty)
                && invocation.getSelect() instanceof J.Identifier select && select.getSimpleName().equals(builder.getSimpleName());
    }

    /**
     * Whether the body reads the builder other than through {@code builder.type()}, or already refers to something named
     * {@code type} (a local, a field, a captured variable) that the new parameter would shadow, or holds a nested class.
     */
    private static boolean needsReview(J.@Nullable Block body, J.Identifier builder) {
        AtomicBoolean found = new AtomicBoolean();
        new JavaIsoVisitor<AtomicBoolean>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation invocation, AtomicBoolean f) {
                if (!isBuilderType(invocation, builder)) {
                    return super.visitMethodInvocation(invocation, f);
                }
                // builder.type() standing as a statement can't become a bare identifier
                Object parent = getCursor().getParentTreeCursor().getValue();
                if (parent instanceof J.Block || parent instanceof J.If || parent instanceof J.If.Else || parent instanceof J.Case
                        || parent instanceof J.Lambda || parent instanceof Loop || parent instanceof J.ForLoop.Control
                        || parent instanceof J.Label) {
                    f.set(true);
                }
                return invocation;
            }

            @Override
            public J.Lambda visitLambda(J.Lambda lambda, AtomicBoolean f) {
                // Kotlin's implicit it would shadow a parameter named it, and its type information doesn't tell the two apart
                if (builder.getSimpleName().equals("it")) {
                    f.set(true);
                }
                return super.visitLambda(lambda, f);
            }

            @Override
            public J.Block visitBlock(J.Block block, AtomicBoolean f) {
                // a nested class body may inherit its own type that would shadow the new parameter
                if (getCursor().getParentTreeCursor().getValue() instanceof J.ClassDeclaration
                        || getCursor().getParentTreeCursor().getValue() instanceof J.NewClass) {
                    f.set(true);
                }
                return super.visitBlock(block, f);
            }

            @Override
            public J.Identifier visitIdentifier(J.Identifier identifier, AtomicBoolean f) {
                // a variable's identifier carries a field type; method and type names don't
                if (identifier.getFieldType() != null
                        && (identifier.getSimpleName().equals(builder.getSimpleName()) || identifier.getSimpleName().equals("type"))) {
                    f.set(true);
                }
                return identifier;
            }
        }.visit(body, found);
        return found.get();
    }
}
