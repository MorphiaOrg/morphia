package dev.morphia.rewrite.recipes.test.datastore;

import dev.morphia.rewrite.recipes.datastore.DatastoreInternalsMigration;
import dev.morphia.rewrite.recipes.test.MorphiaRewriteTest;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.TypeValidation;

import static org.openrewrite.java.Assertions.java;

class DatastoreInternalsMigrationTest extends MorphiaRewriteTest {
    @NotNull
    @Override
    protected Recipe getRecipe() {
        return new DatastoreInternalsMigration();
    }

    @Override
    public void defaults(RecipeSpec spec) {
        super.defaults(spec);
        spec.afterTypeValidationOptions(TypeValidation.none());
    }

    @Test
    void marksTheCodecRegistry() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.Datastore;
                        import org.bson.Document;
                        import org.bson.codecs.Codec;

                        public class Codecs {
                            public Codec<Document> codec(Datastore datastore) {
                                return datastore.getCodecRegistry().get(Document.class);
                            }
                        }
                        """,
                //language=java
                """
                        import dev.morphia.Datastore;
                        import org.bson.Document;
                        import org.bson.codecs.Codec;

                        public class Codecs {
                            public Codec<Document> codec(Datastore datastore) {
                                return /*~~(getCodecRegistry() was internal, and 3.0's Datastore has no public codec registry: do what the code used it for with public API, such as saving or loading the entity, or report it)~~>*/datastore.getCodecRegistry().get(Document.class);
                            }
                        }
                        """));
    }

    @Test
    void marksGetMapperAndToDocument() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.Datastore;
                        import dev.morphia.mapping.Mapper;
                        import dev.morphia.query.Query;
                        import org.bson.Document;

                        public class Internals {
                            public Mapper mapper(Datastore datastore) {
                                return datastore.getMapper();
                            }

                            public Document filter(Query<?> query) {
                                return query.toDocument();
                            }
                        }
                        """,
                //language=java
                """
                        import dev.morphia.Datastore;
                        import dev.morphia.mapping.Mapper;
                        import dev.morphia.query.Query;
                        import org.bson.Document;

                        public class Internals {
                            public Mapper mapper(Datastore datastore) {
                                return /*~~(getMapper() was internal, and 3.0's Datastore has no Mapper: do what it was used for with public API, such as the morphia.apply-indexes setting in place of a loop over the mapped entities, or report it)~~>*/datastore.getMapper();
                            }

                            public Document filter(Query<?> query) {
                                return /*~~(toDocument() was internal and is gone from Query in 3.0: use explain(), or run the query with FindOptions.logQuery() and read getLoggedQuery(), to see what Morphia sends)~~>*/query.toDocument();
                            }
                        }
                        """));
    }
}
