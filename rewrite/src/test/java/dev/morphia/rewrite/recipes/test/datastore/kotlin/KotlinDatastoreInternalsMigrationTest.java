package dev.morphia.rewrite.recipes.test.datastore.kotlin;

import dev.morphia.rewrite.recipes.datastore.DatastoreInternalsMigration;
import dev.morphia.rewrite.recipes.test.KotlinRewriteTest;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.TypeValidation;

import static org.openrewrite.kotlin.Assertions.kotlin;

class KotlinDatastoreInternalsMigrationTest extends KotlinRewriteTest {
    @Override
    protected @NotNull Recipe getRecipe() {
        return new DatastoreInternalsMigration();
    }

    @Override
    public void defaults(RecipeSpec spec) {
        super.defaults(spec);
        spec.afterTypeValidationOptions(TypeValidation.none());
    }

    @Test
    void marksTheCodecRegistry() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.Datastore
                        import org.bson.Document

                        class Codecs {
                            fun codec(datastore: Datastore) = datastore.codecRegistry.get(Document::class.java)

                            fun call(datastore: Datastore) = datastore.getCodecRegistry()
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.Datastore
                        import org.bson.Document

                        class Codecs {
                            fun codec(datastore: Datastore) = /*~~(getCodecRegistry() was internal, and 3.0's Datastore has no public codec registry: do what the code used it for with public API, such as saving or loading the entity, or report it)~~>*/datastore.codecRegistry.get(Document::class.java)

                            fun call(datastore: Datastore) = /*~~(getCodecRegistry() was internal, and 3.0's Datastore has no public codec registry: do what the code used it for with public API, such as saving or loading the entity, or report it)~~>*/datastore.getCodecRegistry()
                        }
                        """));
    }

    @Test
    void marksGetMapperAndToDocument() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.Datastore
                        import dev.morphia.query.Query

                        class Internals {
                            fun entities(datastore: Datastore) = datastore.mapper.mappedEntities

                            fun filter(query: Query<*>) = query.toDocument()
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.Datastore
                        import dev.morphia.query.Query

                        class Internals {
                            fun entities(datastore: Datastore) = /*~~(getMapper() was internal, and 3.0's Datastore has no Mapper: do what it was used for with public API, such as the morphia.apply-indexes setting in place of a loop over the mapped entities, or report it)~~>*/datastore.mapper.mappedEntities

                            fun filter(query: Query<*>) = /*~~(toDocument() was internal and is gone from Query in 3.0: use explain(), or run the query with FindOptions.logQuery() and read getLoggedQuery(), to see what Morphia sends)~~>*/query.toDocument()
                        }
                        """));
    }
}
