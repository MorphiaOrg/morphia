package dev.morphia.rewrite.recipes.test.mapping.kotlin;

import dev.morphia.rewrite.recipes.mapping.DiscriminatorFunctionMigration;
import dev.morphia.rewrite.recipes.test.KotlinRewriteTest;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;

import static org.openrewrite.kotlin.Assertions.kotlin;

public class KotlinDiscriminatorFunctionMigrationTest extends KotlinRewriteTest {
    @Override
    protected @NotNull Recipe getRecipe() {
        return new DiscriminatorFunctionMigration();
    }

    @Test
    public void usesOnlyTheType() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        class PackageDiscriminator : DiscriminatorFunction() {
                            override fun compute(builder: EntityModelBuilder): String {
                                return builder.type().packageName + "." + builder.type().simpleName
                            }
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction

                        class PackageDiscriminator : DiscriminatorFunction() {
                            override fun compute(type: Class<*>): String {
                                return type.packageName + "." + type.simpleName
                            }
                        }
                        """));
    }

    @Test
    public void anonymous() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        val upper = object : DiscriminatorFunction() {
                            protected override fun compute(b: EntityModelBuilder): String = b.type().simpleName.uppercase()
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction

                        val upper = object : DiscriminatorFunction() {
                            public override fun compute(type: Class<*>): String = type.simpleName.uppercase()
                        }
                        """));
    }

    @Test
    public void usesMoreOfTheBuilder() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        class TaggedDiscriminator : DiscriminatorFunction() {
                            override fun compute(builder: EntityModelBuilder): String {
                                return builder.discriminatorKey()
                            }
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        class TaggedDiscriminator : DiscriminatorFunction() {
                            /*~~(3.0's compute(Class<?> type) only receives the entity's class: migrate by hand)~~>*/override fun compute(builder: EntityModelBuilder): String {
                                return builder.discriminatorKey()
                            }
                        }
                        """));
    }

    @Test
    public void abstractRedeclaration() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        abstract class BaseDiscriminator : DiscriminatorFunction() {
                            protected abstract override fun compute(builder: EntityModelBuilder): String
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction

                        abstract class BaseDiscriminator : DiscriminatorFunction() {
                            public abstract override fun compute(type: Class<*>): String
                        }
                        """));
    }

    @Test
    public void shadowsAField() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        class PrefixDiscriminator : DiscriminatorFunction() {
                            private val type = "prefix:"

                            override fun compute(builder: EntityModelBuilder): String {
                                return type + builder.type().simpleName
                            }
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        class PrefixDiscriminator : DiscriminatorFunction() {
                            private val type = "prefix:"

                            /*~~(3.0's compute(Class<?> type) only receives the entity's class: migrate by hand)~~>*/override fun compute(builder: EntityModelBuilder): String {
                                return type + builder.type().simpleName
                            }
                        }
                        """));
    }

    @Test
    public void bareTypeStatement() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        class ConstantDiscriminator : DiscriminatorFunction() {
                            override fun compute(builder: EntityModelBuilder): String {
                                builder.type()
                                return "constant"
                            }
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        class ConstantDiscriminator : DiscriminatorFunction() {
                            /*~~(3.0's compute(Class<?> type) only receives the entity's class: migrate by hand)~~>*/override fun compute(builder: EntityModelBuilder): String {
                                builder.type()
                                return "constant"
                            }
                        }
                        """));
    }

    @Test
    public void forLoopControl() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        class LoopDiscriminator : DiscriminatorFunction() {
                            override fun compute(builder: EntityModelBuilder): String {
                                var name = ""
                                for (i in builder.type().interfaces) {
                                    name += i.simpleName
                                }
                                return name
                            }
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction

                        class LoopDiscriminator : DiscriminatorFunction() {
                            override fun compute(type: Class<*>): String {
                                var name = ""
                                for (i in type.interfaces) {
                                    name += i.simpleName
                                }
                                return name
                            }
                        }
                        """));
    }

    @Test
    public void otherBuilderInALambda() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        class JoinedDiscriminator(private val others: List<EntityModelBuilder>) : DiscriminatorFunction() {
                            override fun compute(it: EntityModelBuilder): String {
                                return others.joinToString { it.type().simpleName }
                            }
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.mapping.DiscriminatorFunction
                        import dev.morphia.mapping.codec.pojo.EntityModelBuilder

                        class JoinedDiscriminator(private val others: List<EntityModelBuilder>) : DiscriminatorFunction() {
                            /*~~(3.0's compute(Class<?> type) only receives the entity's class: migrate by hand)~~>*/override fun compute(it: EntityModelBuilder): String {
                                return others.joinToString { it.type().simpleName }
                            }
                        }
                        """));
    }
}
