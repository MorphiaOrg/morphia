package dev.morphia.rewrite.recipes.test.mapping;

import dev.morphia.rewrite.recipes.mapping.DiscriminatorFunctionMigration;
import dev.morphia.rewrite.recipes.test.MorphiaRewriteTest;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;

import static org.openrewrite.java.Assertions.java;

public class DiscriminatorFunctionMigrationTest extends MorphiaRewriteTest {
    @Override
    protected @NotNull Recipe getRecipe() {
        return new DiscriminatorFunctionMigration();
    }

    @Test
    public void usesOnlyTheType() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class PackageDiscriminator extends DiscriminatorFunction {
                            @Override
                            protected String compute(EntityModelBuilder builder) {
                                return builder.type().getPackageName() + "." + builder.type().getSimpleName();
                            }
                        }
                        """,
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;

                        public class PackageDiscriminator extends DiscriminatorFunction {
                            @Override
                            public String compute(Class<?> type) {
                                return type.getPackageName() + "." + type.getSimpleName();
                            }
                        }
                        """));
    }

    @Test
    public void anonymous() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class Functions {
                            DiscriminatorFunction upper = new DiscriminatorFunction() {
                                @Override
                                protected String compute(EntityModelBuilder b) {
                                    return b.type().getSimpleName().toUpperCase();
                                }
                            };
                        }
                        """,
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;

                        public class Functions {
                            DiscriminatorFunction upper = new DiscriminatorFunction() {
                                @Override
                                public String compute(Class<?> type) {
                                    return type.getSimpleName().toUpperCase();
                                }
                            };
                        }
                        """));
    }

    @Test
    public void usesMoreOfTheBuilder() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class TaggedDiscriminator extends DiscriminatorFunction {
                            @Override
                            protected String compute(EntityModelBuilder builder) {
                                return builder.discriminatorKey();
                            }
                        }
                        """,
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class TaggedDiscriminator extends DiscriminatorFunction {
                            /*~~(3.0's compute(Class<?> type) only receives the entity's class: migrate by hand)~~>*/@Override
                            protected String compute(EntityModelBuilder builder) {
                                return builder.discriminatorKey();
                            }
                        }
                        """));
    }

    @Test
    public void abstractRedeclaration() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public abstract class BaseDiscriminator extends DiscriminatorFunction {
                            @Override
                            protected abstract String compute(EntityModelBuilder builder);
                        }
                        """,
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;

                        public abstract class BaseDiscriminator extends DiscriminatorFunction {
                            @Override
                            public abstract String compute(Class<?> type);
                        }
                        """));
    }

    @Test
    public void shadowsAField() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class PrefixDiscriminator extends DiscriminatorFunction {
                            private String type = "prefix:";

                            @Override
                            protected String compute(EntityModelBuilder builder) {
                                return type + builder.type().getSimpleName();
                            }
                        }
                        """,
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class PrefixDiscriminator extends DiscriminatorFunction {
                            private String type = "prefix:";

                            /*~~(3.0's compute(Class<?> type) only receives the entity's class: migrate by hand)~~>*/@Override
                            protected String compute(EntityModelBuilder builder) {
                                return type + builder.type().getSimpleName();
                            }
                        }
                        """));
    }

    @Test
    public void bareTypeStatement() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class ConstantDiscriminator extends DiscriminatorFunction {
                            @Override
                            protected String compute(EntityModelBuilder builder) {
                                builder.type();
                                return "constant";
                            }
                        }
                        """,
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class ConstantDiscriminator extends DiscriminatorFunction {
                            /*~~(3.0's compute(Class<?> type) only receives the entity's class: migrate by hand)~~>*/@Override
                            protected String compute(EntityModelBuilder builder) {
                                builder.type();
                                return "constant";
                            }
                        }
                        """));
    }

    @Test
    public void forLoopControl() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class LoopDiscriminator extends DiscriminatorFunction {
                            @Override
                            protected String compute(EntityModelBuilder builder) {
                                for (builder.type(); false; builder.type()) {
                                }
                                return "constant";
                            }
                        }
                        """,
                //language=java
                """
                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class LoopDiscriminator extends DiscriminatorFunction {
                            /*~~(3.0's compute(Class<?> type) only receives the entity's class: migrate by hand)~~>*/@Override
                            protected String compute(EntityModelBuilder builder) {
                                for (builder.type(); false; builder.type()) {
                                }
                                return "constant";
                            }
                        }
                        """));
    }

    @Test
    public void otherBuilderInALambda() {
        rewriteRun(java(
                //language=java
                """
                        import java.util.List;
                        import java.util.stream.Collectors;

                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class JoinedDiscriminator extends DiscriminatorFunction {
                            private List<EntityModelBuilder> others = List.of();

                            @Override
                            protected String compute(EntityModelBuilder builder) {
                                return others.stream().map(other -> other.type().getSimpleName()).collect(Collectors.joining());
                            }
                        }
                        """,
                //language=java
                """
                        import java.util.List;
                        import java.util.stream.Collectors;

                        import dev.morphia.mapping.DiscriminatorFunction;
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder;

                        public class JoinedDiscriminator extends DiscriminatorFunction {
                            private List<EntityModelBuilder> others = List.of();

                            @Override
                            public String compute(Class<?> type) {
                                return others.stream().map(other -> other.type().getSimpleName()).collect(Collectors.joining());
                            }
                        }
                        """));
    }
}
