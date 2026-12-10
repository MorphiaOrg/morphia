package dev.morphia.rewrite.recipes.test.kotlin;

import dev.morphia.rewrite.recipes.test.KotlinRewriteTest;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;
import org.openrewrite.config.Environment;

import static org.openrewrite.kotlin.Assertions.kotlin;
import static org.openrewrite.properties.Assertions.properties;

/**
 * Runs the declarative {@code dev.morphia.UpgradeToMorphia30} recipe from rewrite.yml.
 */
public class KotlinUpgradeToMorphia30Test extends KotlinRewriteTest {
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
                //language=kotlin
                kotlin(
                        """
                                import dev.morphia.Datastore

                                class CapsTest {
                                    fun update(datastore: Datastore) {
                                        datastore.ensureCaps()
                                        datastore.ensureIndexes()
                                    }
                                }
                                """,
                        """
                                import dev.morphia.Datastore

                                class CapsTest {
                                    fun update(datastore: Datastore) {
                                    }
                                }
                                """));
    }

    // #4757: a removed setting in the middle of a MorphiaConfig chain passed as an argument, as a real project wrote it.
    // This guards the recipe. The #4757 failure itself came from rewrite-maven-plugin typing Kotlin sources that
    // build-helper-maven-plugin adds, which a recipe test cannot reach.
    @Test
    void removeAutoImportModelsInChain() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import com.mongodb.client.MongoClient
                                import dev.morphia.Datastore
                                import dev.morphia.Morphia
                                import dev.morphia.config.MorphiaConfig

                                open class Setup(private val mongoClient: MongoClient) {
                                    open fun client(): MongoClient {
                                        return mongoClient
                                    }

                                    fun datastore(): Datastore {
                                        val databaseName: String = "bot"
                                        val datastore =
                                            Morphia.createDatastore(
                                                client(),
                                                MorphiaConfig.load()
                                                    .database(databaseName)
                                                    .enablePolymorphicQueries(true)
                                                    .autoImportModels(true)
                                                    .packages(
                                                        listOf(
                                                            Setup::class.java.packageName,
                                                            String::class.java.packageName,
                                                        )
                                                    ),
                                            )

                                        return datastore
                                    }
                                }
                                """,
                        """
                                import com.mongodb.client.MongoClient
                                import dev.morphia.Datastore
                                import dev.morphia.Morphia
                                import dev.morphia.config.MorphiaConfig

                                open class Setup(private val mongoClient: MongoClient) {
                                    open fun client(): MongoClient {
                                        return mongoClient
                                    }

                                    fun datastore(): Datastore {
                                        val databaseName: String = "bot"
                                        val datastore =
                                            Morphia.createDatastore(
                                                client(),
                                                MorphiaConfig.load()
                                                    .database(databaseName)
                                                    .enablePolymorphicQueries(true)
                                                    .packages(
                                                        listOf(
                                                            Setup::class.java.packageName,
                                                            String::class.java.packageName,
                                                        )
                                                    ),
                                            )

                                        return datastore
                                    }
                                }
                                """));
    }

    // MorphiaDatastore is 3.0-only, so this exercises the MorphiaDatastore pattern after DatastoreImpl is renamed
    @Test
    void removeEnsureCapsOnDatastoreImpl() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import dev.morphia.DatastoreImpl

                                class CapsTest {
                                    fun update(datastore: DatastoreImpl) {
                                        datastore.ensureCaps()
                                    }
                                }
                                """,
                        """
                                import dev.morphia.MorphiaDatastore

                                class CapsTest {
                                    fun update(datastore: MorphiaDatastore) {
                                    }
                                }
                                """));
    }

    // 3.0's Mapper has no getListeners(), so getInterceptors() is marked rather than renamed
    @Test
    void marksGetInterceptors() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import dev.morphia.EntityListener
                                import dev.morphia.mapping.Mapper

                                class Listeners {
                                    fun listeners(mapper: Mapper): List<EntityListener<*>> {
                                        return mapper.getInterceptors()
                                    }
                                }
                                """,
                        """
                                import dev.morphia.EntityListener
                                import dev.morphia.mapping.Mapper

                                class Listeners {
                                    fun listeners(mapper: Mapper): List<EntityListener<*>> {
                                        return /*~~(getInterceptors was removed in 3.0: the global listeners are configured in MorphiaConfig.listeners(), or in morphia.listeners in a config file, so read them from there)~~>*/mapper.getInterceptors()
                                    }
                                }
                                """));
    }

    @Test
    void marksHasInterceptors() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import dev.morphia.mapping.Mapper

                                class Listeners {
                                    fun any(mapper: Mapper): Boolean {
                                        return mapper.hasInterceptors()
                                    }
                                }
                                """,
                        """
                                import dev.morphia.mapping.Mapper

                                class Listeners {
                                    fun any(mapper: Mapper): Boolean {
                                        return /*~~(hasInterceptors was removed in 3.0: the global listeners are configured in MorphiaConfig.listeners(), or in morphia.listeners in a config file, so read them from there)~~>*/mapper.hasInterceptors()
                                    }
                                }
                                """));
    }

    @Test
    void embeddedBecomesEntity() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import dev.morphia.annotations.Embedded

                                @Embedded(useDiscriminator = false)
                                class Address
                                """,
                        """
                                import dev.morphia.annotations.Entity

                                @Entity(useDiscriminator = false)
                                class Address
                                """));
    }

    // the property file is the same for a Kotlin project; kept here so each Java test has a Kotlin counterpart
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
                //language=kotlin
                kotlin(
                        """
                                import dev.morphia.mapping.MapperOptions
                                import org.bson.codecs.configuration.CodecProvider

                                class Configure {
                                    fun configure(provider: CodecProvider) {
                                        val options: MapperOptions = MapperOptions.builder()
                                            .codecProvider(provider)
                                            .build()
                                    }
                                }
                                """,
                        """
                                import dev.morphia.config.MorphiaConfig
                                import org.bson.codecs.configuration.CodecProvider

                                class Configure {
                                    fun configure(provider: CodecProvider) {
                                        val options: MorphiaConfig = MorphiaConfig.load()
                                            .codecProviders(listOf(provider))
                                    }
                                }
                                """));
    }
}
