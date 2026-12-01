package dev.morphia.rewrite.recipes.test.kotlin;

import dev.morphia.rewrite.recipes.config.CodecProviderMigration;
import dev.morphia.rewrite.recipes.test.KotlinRewriteTest;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;

import static org.openrewrite.kotlin.Assertions.kotlin;

public class KotlinCodecProviderMigrationTest extends KotlinRewriteTest {
    @Override
    protected @NotNull Recipe getRecipe() {
        return new CodecProviderMigration();
    }

    @Test
    void wrapsTheProviderInAList() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.config.MorphiaConfig
                        import org.bson.codecs.configuration.CodecProvider

                        class Configure {
                            fun configure(config: MorphiaConfig, provider: CodecProvider): MorphiaConfig {
                                return config.codecProvider(provider)
                            }
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.config.MorphiaConfig
                        import org.bson.codecs.configuration.CodecProvider

                        class Configure {
                            fun configure(config: MorphiaConfig, provider: CodecProvider): MorphiaConfig {
                                return config.codecProviders(listOf(provider))
                            }
                        }
                        """));
    }

    @Test
    void readsAreUnchanged() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.config.MorphiaConfig

                        class Configure {
                            fun configured(config: MorphiaConfig): Boolean {
                                return config.codecProvider().isPresent
                            }
                        }
                        """));
    }
}
