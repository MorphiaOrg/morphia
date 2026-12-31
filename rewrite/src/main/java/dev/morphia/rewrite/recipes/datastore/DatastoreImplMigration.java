package dev.morphia.rewrite.recipes.datastore;

import java.util.List;
import java.util.stream.Stream;

import com.mongodb.lang.Nullable;

import org.jetbrains.annotations.NotNull;
import org.openrewrite.ExecutionContext;
import org.openrewrite.NlsRewrite.Description;
import org.openrewrite.NlsRewrite.DisplayName;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.ChangeType;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.Flag;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.marker.SearchResult;

/**
 * Moves references to the internal 2.x {@code DatastoreImpl} to the public {@code Datastore}. Casts to
 * {@code DatastoreImpl} of an expression that's already a {@code Datastore} are dropped, and uses with no
 * {@code Datastore} equivalent (calls to methods {@code Datastore} doesn't declare, constructor calls, subclasses) are
 * marked for a manual fix.
 */
public class DatastoreImplMigration extends Recipe {
    private static final String DATASTORE = "dev.morphia.Datastore";

    private static final String DATASTORE_IMPL = "dev.morphia.DatastoreImpl";

    private static final String NEW_MESSAGE = "DatastoreImpl is internal and Datastore is an interface: "
            + "create the datastore with Morphia.createDatastore(client, config)";

    /** Creates a new instance. */
    public DatastoreImplMigration() {
    }

    @NotNull
    @Override
    public @DisplayName String getDisplayName() {
        return "Replace DatastoreImpl with Datastore";
    }

    @NotNull
    @Override
    public @Description String getDescription() {
        return "Changes references to the internal DatastoreImpl to Datastore, and marks uses Datastore has no equivalent for.";
    }

    // runs after this recipe's visitor, which needs the DatastoreImpl types to find what to mark
    @Override
    public List<Recipe> getRecipeList() {
        return List.of(new ChangeType(DATASTORE_IMPL, DATASTORE, false));
    }

    @NotNull
    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesType<>(DATASTORE_IMPL, false), new JavaVisitor<>() {
            @Override
            public J visitTypeCast(J.TypeCast typeCast, ExecutionContext ctx) {
                J.TypeCast cast = (J.TypeCast) super.visitTypeCast(typeCast, ctx);
                // Java only: a Kotlin `as` also asserts non-null, so ChangeType leaves it as `as Datastore`
                if (getCursor().firstEnclosing(J.CompilationUnit.class) != null
                        && TypeUtils.isOfClassType(cast.getType(), DATASTORE_IMPL)
                        && TypeUtils.isAssignableTo(DATASTORE, cast.getExpression().getType())) {
                    return cast.getExpression().withPrefix(cast.getPrefix());
                }
                return cast;
            }

            // ((DatastoreImpl) ds).find(..): once the cast is gone, its parentheses are too
            @Override
            public <T extends J> J visitParentheses(J.Parentheses<T> parens, ExecutionContext ctx) {
                J visited = super.visitParentheses(parens, ctx);
                if (parens.getTree() instanceof J.TypeCast && visited instanceof J.Parentheses<?> result
                        && (result.getTree() instanceof J.Identifier || result.getTree() instanceof J.FieldAccess
                                || result.getTree() instanceof J.MethodInvocation)) {
                    return ((J) result.getTree()).withPrefix(result.getPrefix());
                }
                return visited;
            }

            @Override
            public J visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation invocation = (J.MethodInvocation) super.visitMethodInvocation(method, ctx);
                // the receiver as written: a cast to DatastoreImpl on it is gone by now
                return markImplOnly(invocation, method.getSelect() == null ? null : method.getSelect().getType(),
                        invocation.getMethodType());
            }

            @Override
            public J visitMemberReference(J.MemberReference memberRef, ExecutionContext ctx) {
                J.MemberReference reference = (J.MemberReference) super.visitMemberReference(memberRef, ctx);
                JavaType.Method type = reference.getMethodType();
                if (type != null && type.isConstructor() && TypeUtils.isOfClassType(type.getDeclaringType(), DATASTORE_IMPL)) {
                    return SearchResult.found(reference, NEW_MESSAGE);
                }
                return markImplOnly(reference, memberRef.getContaining().getType(), type);
            }

            @Override
            public J visitFieldAccess(J.FieldAccess fieldAccess, ExecutionContext ctx) {
                J.FieldAccess access = (J.FieldAccess) super.visitFieldAccess(fieldAccess, ctx);
                JavaType.Variable field = access.getName().getFieldType();
                if (field == null || !(field.getOwner() instanceof JavaType.FullyQualified owner)
                        || !TypeUtils.isOfClassType(owner, DATASTORE_IMPL)) {
                    return access;
                }
                // Datastore declares no fields, so any public DatastoreImpl field is implementation-only. A Kotlin property
                // reads a getter instead and resolves to its private backing field: datastore.database is fine, since
                // Datastore has getDatabase(), but datastore.classLoader isn't
                boolean publicField = owner.getMembers().stream()
                        .anyMatch(member -> member.getName().equals(field.getName()) && member.hasFlags(Flag.Public));
                return publicField || !hasGetter(findDatastore(owner), field.getName())
                        ? SearchResult.found(access, message(field.getName()))
                        : access;
            }

            @Override
            public J visitNewClass(J.NewClass newClass, ExecutionContext ctx) {
                J.NewClass created = (J.NewClass) super.visitNewClass(newClass, ctx);
                // the class named, not the result type, which is the subclass for an anonymous class
                return created.getClazz() != null && TypeUtils.isOfClassType(created.getClazz().getType(), DATASTORE_IMPL)
                        ? SearchResult.found(created, NEW_MESSAGE)
                        : created;
            }

            @Override
            public J visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                J.ClassDeclaration declaration = (J.ClassDeclaration) super.visitClassDeclaration(classDecl, ctx);
                // Kotlin lists its superclass with the interfaces
                boolean extendsImpl = Stream.concat(Stream.ofNullable(declaration.getExtends()),
                        declaration.getImplements() == null ? Stream.empty() : declaration.getImplements().stream())
                        .anyMatch(parent -> TypeUtils.isOfClassType(parent.getType(), DATASTORE_IMPL));
                return extendsImpl
                        ? SearchResult.found(declaration, "DatastoreImpl is internal and can't be extended: wrap a Datastore instead")
                        : declaration;
            }
        });
    }

    /**
     * Marks a call to a {@code DatastoreImpl} method that {@code Datastore} doesn't declare. One declared on a supertype
     * instead, such as {@code AdvancedDatastore}'s default {@code createRef(..)}, counts only when the receiver is a
     * {@code DatastoreImpl}, so calls on an {@code AdvancedDatastore} or through a Kotlin extension ({@code run { }}) aren't
     * marked. A super(..) call is covered by the mark on its subclass.
     */
    private static <T extends J> T markImplOnly(T tree, @Nullable JavaType receiver, @Nullable JavaType.Method type) {
        if (type == null || type.isConstructor()) {
            return tree;
        }
        JavaType.FullyQualified declaring = type.getDeclaringType();
        JavaType.FullyQualified impl = TypeUtils.isOfClassType(declaring, DATASTORE_IMPL) ? declaring : impl(receiver);
        if (impl == null || TypeUtils.isOfClassType(declaring, "java.lang.Object")
                || !TypeUtils.isAssignableTo(declaring.getFullyQualifiedName(), impl)) {
            return tree;
        }
        // name and arity only: a generic call's parameter types are specialized, so they don't match the declaration's
        JavaType.FullyQualified datastore = findDatastore(impl);
        boolean onDatastore = datastore != null && datastore.getMethods().stream()
                .anyMatch(m -> m.getName().equals(type.getName())
                        && m.getParameterTypes().size() == type.getParameterTypes().size());
        return onDatastore ? tree : SearchResult.found(tree, message(type.getName()));
    }

    /**
     * @return the {@code DatastoreImpl} type of a receiver, looking through a type variable's bounds, or null if it isn't one
     */
    @Nullable
    private static JavaType.FullyQualified impl(@Nullable JavaType type) {
        if (type instanceof JavaType.GenericTypeVariable variable) {
            for (JavaType bound : variable.getBounds()) {
                JavaType.FullyQualified found = impl(bound);
                if (found != null) {
                    return found;
                }
            }
            return null;
        }
        return TypeUtils.isOfClassType(type, DATASTORE_IMPL) ? TypeUtils.asFullyQualified(type) : null;
    }

    private static boolean hasGetter(@Nullable JavaType.FullyQualified datastore, String property) {
        String suffix = Character.toUpperCase(property.charAt(0)) + property.substring(1);
        return datastore != null && datastore.getMethods().stream()
                .anyMatch(m -> m.getParameterTypes().isEmpty()
                        && (m.getName().equals("get" + suffix) || m.getName().equals("is" + suffix)));
    }

    private static String message(String member) {
        return "Datastore has no %s: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead"
                .formatted(member);
    }

    @Nullable
    private static JavaType.FullyQualified findDatastore(@Nullable JavaType.FullyQualified type) {
        if (type == null) {
            return null;
        }
        if (TypeUtils.isOfClassType(type, DATASTORE)) {
            return type;
        }
        for (JavaType.FullyQualified parent : type.getInterfaces()) {
            JavaType.FullyQualified found = findDatastore(parent);
            if (found != null) {
                return found;
            }
        }
        return findDatastore(type.getSupertype());
    }
}
