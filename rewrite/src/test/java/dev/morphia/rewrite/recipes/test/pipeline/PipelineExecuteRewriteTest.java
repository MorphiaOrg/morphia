package dev.morphia.rewrite.recipes.test.pipeline;

import dev.morphia.rewrite.recipes.pipeline.PipelineExecuteRewrite;
import dev.morphia.rewrite.recipes.test.MorphiaRewriteTest;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;

import static org.openrewrite.java.Assertions.java;

public class PipelineExecuteRewriteTest extends MorphiaRewriteTest {

    @Override
    @NotNull
    protected Recipe getRecipe() {
        return new PipelineExecuteRewrite();
    }

    @Test
    public void removeExecuteWithNamedCollection() {
        rewriteRun(java(
                """
                        import dev.morphia.Datastore;
                        import org.bson.Document;

                        import static dev.morphia.aggregation.expressions.Expressions.literal;
                        import static dev.morphia.aggregation.stages.AddFields.addFields;
                        import static dev.morphia.aggregation.stages.Set.set;
                        import static dev.morphia.aggregation.stages.Sort.sort;
                        import static dev.morphia.aggregation.stages.UnionWith;

                        public class RewriteExecute {
                            public void test(Datastore ds) {
                                ds.aggregate("sales2019q1")
                                  .set(set().field("_id", literal("2019Q1")))
                                  .execute(Document.class)
                                  .toList();
                            }
                        }
                        """,
                """
                        import dev.morphia.Datastore;
                        import org.bson.Document;

                        import static dev.morphia.aggregation.expressions.Expressions.literal;
                        import static dev.morphia.aggregation.stages.AddFields.addFields;
                        import static dev.morphia.aggregation.stages.Set.set;
                        import static dev.morphia.aggregation.stages.Sort.sort;
                        import static dev.morphia.aggregation.stages.UnionWith;

                        public class RewriteExecute {
                            public void test(Datastore ds) {
                                ds.aggregate("sales2019q1",Document.class)
                                  .set(set().field("_id", literal("2019Q1")))
                                  .iterator()
                                  .toList();
                            }
                        }
                        """));
    }

    @Test
    public void removeExecuteWithClassDefinedSource() {
        rewriteRun(java(
                """
                        import dev.morphia.Datastore;
                        import org.bson.Document;

                        import static dev.morphia.aggregation.expressions.Expressions.literal;
                        import static dev.morphia.aggregation.stages.AddFields.addFields;
                        import static dev.morphia.aggregation.stages.Set.set;
                        import static dev.morphia.aggregation.stages.Sort.sort;
                        import static dev.morphia.aggregation.stages.UnionWith;

                        public class RewriteExecute {
                            public void test(Datastore ds) {
                                ds.aggregate(String.class)
                                  .set(set().field("_id", literal("2019Q1")))
                                  .execute(Document.class)
                                  .toList();
                            }
                        }
                        """,
                """
                        import dev.morphia.Datastore;
                        import org.bson.Document;

                        import static dev.morphia.aggregation.expressions.Expressions.literal;
                        import static dev.morphia.aggregation.stages.AddFields.addFields;
                        import static dev.morphia.aggregation.stages.Set.set;
                        import static dev.morphia.aggregation.stages.Sort.sort;
                        import static dev.morphia.aggregation.stages.UnionWith;

                        public class RewriteExecute {
                            public void test(Datastore ds) {
                                ds.aggregate(String.class,Document.class)
                                  .set(set().field("_id", literal("2019Q1")))
                                  .iterator()
                                  .toList();
                            }
                        }
                        """));
    }

    @Test
    public void marksExecuteOnAVariable() {
        rewriteRun(java(
                """
                                                import dev.morphia.Datastore;
                                                import dev.morphia.aggregation.Aggregation;
                        import dev.morphia.aggregation.AggregationOptions;
                                                import org.bson.Document;

                                                public class RewriteExecute {
                                                    public void test(Datastore ds, AggregationOptions options) {
                                                        Aggregation<String> pipeline = ds.aggregate(String.class);
                                                        pipeline.execute(Document.class).toList();
                                                        pipeline.execute(String.class).toList();
                                                        ds.aggregate(String.class).execute(Document.class, options).toList();
                                                    }
                                                }
                                                """,
                """
                                                import dev.morphia.Datastore;
                                                import dev.morphia.aggregation.Aggregation;
                        import dev.morphia.aggregation.AggregationOptions;
                                                import org.bson.Document;

                                                public class RewriteExecute {
                                                    public void test(Datastore ds, AggregationOptions options) {
                                                        Aggregation<String> pipeline = ds.aggregate(String.class);
                                                        /*~~(execute(..) was removed in 3.0: pass its arguments to datastore.aggregate(source, target, options) where this aggregation is created, and give the variable that type)~~>*/pipeline.iterator().toList();
                                                        pipeline.iterator().toList();
                                                        /*~~(execute(..) was removed in 3.0: pass its arguments to datastore.aggregate(source, target, options) where this aggregation is created)~~>*/ds.aggregate(String.class).execute(Document.class, options).toList();
                                                    }
                                                }
                                                """));
    }
}
