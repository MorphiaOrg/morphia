package dev.morphia.rewrite.recipes.test;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;
import org.openrewrite.config.Environment;

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.properties.Assertions.properties;

/**
 * Runs the declarative {@code dev.morphia.UpgradeToMorphia30} recipe from rewrite.yml.
 */
public class UpgradeToMorphia30Test extends MorphiaRewriteTest {
    @Override
    protected @NotNull Recipe getRecipe() {
        return Environment.builder()
                .scanRuntimeClasspath("dev.morphia")
                .build()
                .activateRecipes("dev.morphia.UpgradeToMorphia30");
    }

    @Test
    void removeEnsureCapsOnDatastore() {
        rewriteRun(
                //language=java
                java(
                        """
                                import dev.morphia.Datastore;

                                public class CapsTest {
                                    public void update(Datastore datastore) {
                                        datastore.ensureCaps();
                                        datastore.ensureIndexes();
                                    }
                                }
                                """,
                        """
                                import dev.morphia.Datastore;

                                public class CapsTest {
                                    public void update(Datastore datastore) {
                                    }
                                }
                                """));
    }

    // #4757: a removed setting in the middle of a MorphiaConfig chain passed as an argument. This guards the recipe;
    // the #4757 failure itself came from rewrite-maven-plugin, which a recipe test cannot reach.
    @Test
    void removeAutoImportModelsInChain() {
        rewriteRun(
                //language=java
                java(
                        """
                                import com.mongodb.client.MongoClient;
                                import dev.morphia.Datastore;
                                import dev.morphia.Morphia;
                                import dev.morphia.config.MorphiaConfig;

                                import java.util.List;

                                public class Setup {
                                    public Datastore datastore(MongoClient client) {
                                        return Morphia.createDatastore(
                                            client,
                                            MorphiaConfig.load()
                                                .database("bot")
                                                .enablePolymorphicQueries(true)
                                                .autoImportModels(true)
                                                .packages(List.of("bot.model")));
                                    }
                                }
                                """,
                        """
                                import com.mongodb.client.MongoClient;
                                import dev.morphia.Datastore;
                                import dev.morphia.Morphia;
                                import dev.morphia.config.MorphiaConfig;

                                import java.util.List;

                                public class Setup {
                                    public Datastore datastore(MongoClient client) {
                                        return Morphia.createDatastore(
                                            client,
                                            MorphiaConfig.load()
                                                .database("bot")
                                                .enablePolymorphicQueries(true)
                                                .packages(List.of("bot.model")));
                                    }
                                }
                                """));
    }

    // MorphiaDatastore is 3.0-only, so this exercises the MorphiaDatastore pattern after DatastoreImpl is renamed
    @Test
    void removeEnsureCapsOnDatastoreImpl() {
        rewriteRun(
                //language=java
                java(
                        """
                                import dev.morphia.DatastoreImpl;

                                public class CapsTest {
                                    public void update(DatastoreImpl datastore) {
                                        datastore.ensureCaps();
                                    }
                                }
                                """,
                        """
                                import dev.morphia.MorphiaDatastore;

                                public class CapsTest {
                                    public void update(MorphiaDatastore datastore) {
                                    }
                                }
                                """));
    }

    // 3.0's Mapper has no getListeners(), so getInterceptors() is marked rather than renamed
    @Test
    void marksGetInterceptors() {
        rewriteRun(
                //language=java
                java(
                        """
                                import dev.morphia.EntityListener;
                                import dev.morphia.mapping.Mapper;

                                import java.util.List;

                                public class Listeners {
                                    public List<EntityListener<?>> listeners(Mapper mapper) {
                                        return mapper.getInterceptors();
                                    }
                                }
                                """,
                        """
                                import dev.morphia.EntityListener;
                                import dev.morphia.mapping.Mapper;

                                import java.util.List;

                                public class Listeners {
                                    public List<EntityListener<?>> listeners(Mapper mapper) {
                                        return /*~~(getInterceptors was removed in 3.0: the global listeners are configured in MorphiaConfig.listeners(), or in morphia.listeners in a config file, so read them from there)~~>*/mapper.getInterceptors();
                                    }
                                }
                                """));
    }

    @Test
    void marksHasInterceptors() {
        rewriteRun(
                //language=java
                java(
                        """
                                import dev.morphia.mapping.Mapper;

                                public class Listeners {
                                    public boolean any(Mapper mapper) {
                                        return mapper.hasInterceptors();
                                    }
                                }
                                """,
                        """
                                import dev.morphia.mapping.Mapper;

                                public class Listeners {
                                    public boolean any(Mapper mapper) {
                                        return /*~~(hasInterceptors was removed in 3.0: the global listeners are configured in MorphiaConfig.listeners(), or in morphia.listeners in a config file, so read them from there)~~>*/mapper.hasInterceptors();
                                    }
                                }
                                """));
    }

    @Test
    void embeddedBecomesEntity() {
        rewriteRun(
                //language=java
                java(
                        """
                                import dev.morphia.annotations.Embedded;

                                @Embedded(useDiscriminator = false)
                                public class Address {
                                }
                                """,
                        """
                                import dev.morphia.annotations.Entity;

                                @Entity(useDiscriminator = false)
                                public class Address {
                                }
                                """));
    }

    @Test
    void renamesTheCodecProviderProperty() {
        rewriteRun(
                properties(
                        """
                                morphia.database=test
                                morphia.codec-provider=com.example.MoneyCodecProvider
                                """,
                        """
                                morphia.database=test
                                morphia.codec-providers=com.example.MoneyCodecProvider
                                """,
                        spec -> spec.path("src/main/resources/META-INF/morphia-config.properties")));
    }

    @Test
    void migratesTheBuildersCodecProvider() {
        rewriteRun(
                //language=java
                java(
                        """
                                import dev.morphia.mapping.MapperOptions;
                                import org.bson.codecs.configuration.CodecProvider;

                                public class Configure {
                                    public void configure(CodecProvider provider) {
                                        MapperOptions options = MapperOptions.builder()
                                            .codecProvider(provider)
                                            .build();
                                    }
                                }
                                """,
                        """
                                import dev.morphia.config.MorphiaConfig;
                                import org.bson.codecs.configuration.CodecProvider;

                                import java.util.List;

                                public class Configure {
                                    public void configure(CodecProvider provider) {
                                        MorphiaConfig options = MorphiaConfig.load()
                                                .codecProviders(List.of(provider));
                                    }
                                }
                                """));
    }
}
