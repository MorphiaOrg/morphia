package dev.morphia.rewrite.recipes.test;

import dev.morphia.rewrite.recipes.config.CodecProviderMigration;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;

import static org.openrewrite.java.Assertions.java;

public class CodecProviderMigrationTest extends MorphiaRewriteTest {
    @Override
    protected @NotNull Recipe getRecipe() {
        return new CodecProviderMigration();
    }

    @Test
    void wrapsTheProviderInAList() {
        rewriteRun(
                //language=java
                java(
                        """
                                import dev.morphia.config.MorphiaConfig;
                                import org.bson.codecs.configuration.CodecProvider;

                                public class Configure {
                                    public MorphiaConfig configure(MorphiaConfig config, CodecProvider provider) {
                                        return config
                                                .database("test")
                                                .codecProvider(provider);
                                    }
                                }
                                """,
                        """
                                import dev.morphia.config.MorphiaConfig;
                                import org.bson.codecs.configuration.CodecProvider;

                                import java.util.List;

                                public class Configure {
                                    public MorphiaConfig configure(MorphiaConfig config, CodecProvider provider) {
                                        return config
                                                .database("test")
                                                .codecProviders(List.of(provider));
                                    }
                                }
                                """));
    }

    @Test
    void readsAreUnchanged() {
        rewriteRun(
                //language=java
                java(
                        """
                                import dev.morphia.config.MorphiaConfig;

                                public class Configure {
                                    public boolean configured(MorphiaConfig config) {
                                        return config.codecProvider().isPresent();
                                    }
                                }
                                """));
    }
}
