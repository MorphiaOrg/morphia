package dev.morphia.rewrite.recipes.test.kotlin;

import dev.morphia.rewrite.recipes.test.KotlinRewriteTest;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;
import org.openrewrite.config.Environment;
import org.openrewrite.test.TypeValidation;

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

    // the driver dropped oplogReplay and 2.5 never sent it, so removing the call changes nothing at runtime
    @Test
    void removesOplogReplay() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import dev.morphia.query.FindOptions

                                class Replay {
                                    fun options(replay: Boolean): FindOptions {
                                        val options = FindOptions().oplogReplay(true).batchSize(10)
                                        options.oplogReplay(replay)
                                        return options
                                    }
                                }
                                """,
                        """
                                import dev.morphia.query.FindOptions

                                class Replay {
                                    fun options(replay: Boolean): FindOptions {
                                        val options = FindOptions().batchSize(10)
                                        return options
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

    // #4755: DatastoreImpl is internal, so references move to Datastore, not to the internal MorphiaDatastore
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
                                import dev.morphia.Datastore

                                class CapsTest {
                                    fun update(datastore: Datastore) {
                                    }
                                }
                                """));
    }

    // a Kotlin cast also asserts non-null, so it stays
    @Test
    void datastoreImplCastBecomesDatastore() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import dev.morphia.Datastore
                                import dev.morphia.DatastoreImpl

                                class Setup {
                                    fun first(ds: Datastore?): Any? {
                                        val datastore: DatastoreImpl = ds as DatastoreImpl
                                        return datastore.find(String::class.java).first()
                                    }
                                }
                                """,
                        """
                                import dev.morphia.Datastore

                                class Setup {
                                    fun first(ds: Datastore?): Any? {
                                        val datastore: Datastore = ds as Datastore
                                        return datastore.find(String::class.java).first()
                                    }
                                }
                                """));
    }

    @Test
    void marksDatastoreImplOnlyApi() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import com.mongodb.client.MongoClient
                                import dev.morphia.DatastoreImpl
                                import dev.morphia.config.MorphiaConfig

                                class Setup {
                                    fun validate(datastore: DatastoreImpl) {
                                        datastore.save("entity")
                                        val name = datastore.database.name
                                        val loader = datastore.classLoader
                                        datastore.applyDocumentValidations()
                                        datastore.run { }
                                    }
                                }

                                fun DatastoreImpl.validateAll() {
                                    applyDocumentValidations()
                                }

                                class CustomDatastore(client: MongoClient) : DatastoreImpl(client, MorphiaConfig.load())
                                """,
                        """
                                import com.mongodb.client.MongoClient
                                import dev.morphia.Datastore
                                import dev.morphia.config.MorphiaConfig

                                class Setup {
                                    fun validate(datastore: Datastore) {
                                        datastore.save("entity")
                                        val name = datastore.database.name
                                        val loader = /*~~(Datastore has no classLoader: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead)~~>*/datastore.classLoader
                                        /*~~(Datastore has no applyDocumentValidations: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead)~~>*/datastore.applyDocumentValidations()
                                        datastore.run { }
                                    }
                                }

                                fun Datastore.validateAll() {
                                    /*~~(Datastore has no applyDocumentValidations: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead)~~>*/applyDocumentValidations()
                                }

                                /*~~(DatastoreImpl is internal and can't be extended: wrap a Datastore instead)~~>*/class CustomDatastore(client: MongoClient) : Datastore(client, MorphiaConfig.load())
                                """));
    }

    // 3.0's Mapper has no getListeners(), so getInterceptors() is marked rather than renamed
    // EntityInterceptor is renamed to EntityListener in the same run: its implementations must still migrate
    @Test
    void migratesAnEntityInterceptor() {
        rewriteRun(spec -> spec.afterTypeValidationOptions(TypeValidation.none()),
                //language=kotlin
                kotlin(
                        """
                                import dev.morphia.Datastore
                                import dev.morphia.EntityInterceptor
                                import dev.morphia.annotations.PrePersist
                                import org.bson.Document

                                class Validation : EntityInterceptor {
                                    override fun hasAnnotation(type: Class<out Annotation>): Boolean {
                                        return type == PrePersist::class.java
                                    }

                                    override fun prePersist(entity: Any, document: Document, datastore: Datastore) {
                                        println(entity)
                                    }
                                }
                                """,
                        // Kotlin keeps the imports the migration no longer uses: both still exist in 3.0
                        """
                                import dev.morphia.Datastore
                                import dev.morphia.PrePersistListener
                                import dev.morphia.annotations.PrePersist
                                import org.bson.Document

                                class Validation : PrePersistListener<Any> {
                                    override fun prePersist(entity: Any, datastore: Datastore) {
                                        println(entity)
                                    }
                                }
                                """));
    }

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
