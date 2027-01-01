package dev.morphia.rewrite.recipes.datastore;

import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.NlsRewrite.Description;
import org.openrewrite.NlsRewrite.DisplayName;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.marker.SearchResult;

/**
 * Migrates the internal {@code Datastore} and {@code Query} methods that 2.x declared on the public interfaces and 3.0
 * removed:
 * <ul>
 * <li>{@code datastore.getCodecRegistry()}, {@code datastore.getMapper()} and {@code query.toDocument()} are marked,
 * since 3.0 has no public replacement.</li>
 * </ul>
 * Kotlin's property syntax, {@code datastore.codecRegistry} and {@code datastore.mapper}, is marked the same way.
 */
public class DatastoreInternalsMigration extends Recipe {
    private static final String DATASTORE = "dev.morphia.Datastore";

    private static final MethodMatcher GET_CODEC_REGISTRY = new MethodMatcher(DATASTORE + " getCodecRegistry()", true);

    private static final MethodMatcher GET_MAPPER = new MethodMatcher(DATASTORE + " getMapper()", true);

    private static final MethodMatcher TO_DOCUMENT = new MethodMatcher("dev.morphia.query.Query toDocument()", true);

    private static final String MAPPER_MESSAGE = "getMapper() was internal, and 3.0's Datastore has no Mapper: do what it was used for "
            + "with public API, such as the morphia.apply-indexes setting in place of a loop over the mapped entities, or "
            + "report it";

    private static final String CODEC_REGISTRY_MESSAGE = "getCodecRegistry() was internal, and 3.0's Datastore has no public "
            + "codec registry: do what the code used it for with public API, such as saving or loading the entity, or report it";

    private static final String TO_DOCUMENT_MESSAGE = "toDocument() was internal and is gone from Query in 3.0: use explain(), "
            + "or run the query with FindOptions.logQuery() and read getLoggedQuery(), to see what Morphia sends";

    /** Creates a new instance. */
    public DatastoreInternalsMigration() {
    }

    @Override
    public @DisplayName String getDisplayName() {
        return "Mark the removed internal Datastore and Query methods";
    }

    @Override
    public @Description String getDescription() {
        return "Marks calls to the internal getCodecRegistry(), getMapper() and toDocument(), which 3.0 removes with no "
                + "public replacement.";
    }

    @Override
    public @NotNull TreeVisitor<?, ExecutionContext> getVisitor() {
        return new JavaVisitor<>() {
            @Override
            public J visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation visited = (J.MethodInvocation) super.visitMethodInvocation(method, ctx);
                if (GET_CODEC_REGISTRY.matches(method)) {
                    return SearchResult.found(visited, CODEC_REGISTRY_MESSAGE);
                }
                if (GET_MAPPER.matches(method)) {
                    return SearchResult.found(visited, MAPPER_MESSAGE);
                }
                if (TO_DOCUMENT.matches(method)) {
                    return SearchResult.found(visited, TO_DOCUMENT_MESSAGE);
                }
                return visited;
            }

            // Kotlin's datastore.codecRegistry and datastore.mapper
            @Override
            public J visitFieldAccess(J.FieldAccess fieldAccess, ExecutionContext ctx) {
                J.FieldAccess visited = (J.FieldAccess) super.visitFieldAccess(fieldAccess, ctx);
                if (!isDatastore(fieldAccess.getTarget())) {
                    return visited;
                }
                return switch (visited.getSimpleName()) {
                    case "codecRegistry" -> SearchResult.found(visited, CODEC_REGISTRY_MESSAGE);
                    case "mapper" -> SearchResult.found(visited, MAPPER_MESSAGE);
                    default -> visited;
                };
            }

            private boolean isDatastore(@Nullable Expression target) {
                JavaType type = target == null ? null : target.getType();
                return type != null && TypeUtils.isAssignableTo(DATASTORE, type)
                        && getCursor().firstEnclosing(J.CompilationUnit.class) == null;
            }
        };
    }
}
