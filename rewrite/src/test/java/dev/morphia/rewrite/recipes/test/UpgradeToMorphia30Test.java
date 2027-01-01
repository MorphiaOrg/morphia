package dev.morphia.rewrite.recipes.test;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;
import org.openrewrite.config.Environment;
import org.openrewrite.test.TypeValidation;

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

    // the driver dropped oplogReplay and 2.5 never sent it, so removing the call changes nothing at runtime
    @Test
    void removesOplogReplay() {
        rewriteRun(
                //language=java
                java(
                        """
                                import dev.morphia.query.FindOptions;

                                public class Replay {
                                    public FindOptions options(boolean replay) {
                                        FindOptions options = new FindOptions().oplogReplay(true).batchSize(10);
                                        options.oplogReplay(replay);
                                        return options;
                                    }
                                }
                                """,
                        """
                                import dev.morphia.query.FindOptions;

                                public class Replay {
                                    public FindOptions options(boolean replay) {
                                        FindOptions options = new FindOptions().batchSize(10);
                                        return options;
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

    // #4755: DatastoreImpl is internal, so references move to Datastore, not to the internal MorphiaDatastore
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
                                import dev.morphia.Datastore;

                                public class CapsTest {
                                    public void update(Datastore datastore) {
                                    }
                                }
                                """));
    }

    @Test
    void datastoreImplCastBecomesDatastore() {
        rewriteRun(
                //language=java
                java(
                        """
                                import dev.morphia.Datastore;
                                import dev.morphia.DatastoreImpl;

                                public class Setup {
                                    public Object first(Datastore ds) {
                                        DatastoreImpl datastore = (DatastoreImpl) ds;
                                        return datastore.find(String.class).first();
                                    }

                                    public long count(Datastore ds) {
                                        return ((DatastoreImpl) ds).find(String.class).count();
                                    }
                                }
                                """,
                        """
                                import dev.morphia.Datastore;

                                public class Setup {
                                    public Object first(Datastore ds) {
                                        Datastore datastore = ds;
                                        return datastore.find(String.class).first();
                                    }

                                    public long count(Datastore ds) {
                                        return ds.find(String.class).count();
                                    }
                                }
                                """));
    }

    @Test
    void marksDatastoreImplOnlyApi() {
        rewriteRun(
                //language=java
                java(
                        """
                                import com.mongodb.client.MongoClient;
                                import dev.morphia.DatastoreImpl;
                                import dev.morphia.config.MorphiaConfig;

                                public class Setup {
                                    public void refs(dev.morphia.Datastore ds, dev.morphia.AdvancedDatastore advanced, DatastoreImpl datastore) {
                                        Object ref = datastore.createRef(String.class, "id");
                                        Object cast = ((DatastoreImpl) ds).createRef(String.class, "id");
                                        java.util.function.Function<Object, Object> refs = datastore::createRef;
                                        Object fine = advanced.createRef(String.class, "id");
                                        int hash = datastore.hashCode();
                                    }

                                    public <T extends DatastoreImpl> void bounded(T datastore) {
                                        datastore.applyDocumentValidations();
                                        Object ref = datastore.createRef(String.class, "id");
                                    }

                                    public void validate(MongoClient client) {
                                        DatastoreImpl datastore = new DatastoreImpl(client, MorphiaConfig.load());
                                        datastore.save("entity");
                                        datastore.merge("entity");
                                        datastore.applyDocumentValidations();
                                        Runnable indexes = datastore::applyIndexes;
                                        int count = datastore.morphiaCodecProviders.size();
                                        java.util.function.BiFunction<MongoClient, MorphiaConfig, DatastoreImpl> factory = DatastoreImpl::new;
                                        Object anonymous = new DatastoreImpl(client, MorphiaConfig.load()) {};
                                    }
                                }

                                class CustomDatastore extends DatastoreImpl {
                                    CustomDatastore(MongoClient client) {
                                        super(client, MorphiaConfig.load());
                                    }
                                }
                                """,
                        """
                                import com.mongodb.client.MongoClient;
                                import dev.morphia.Datastore;
                                import dev.morphia.config.MorphiaConfig;

                                public class Setup {
                                    public void refs(Datastore ds, dev.morphia.AdvancedDatastore advanced, Datastore datastore) {
                                        Object ref = /*~~(Datastore has no createRef: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead)~~>*/datastore.createRef(String.class, "id");
                                        Object cast = /*~~(Datastore has no createRef: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead)~~>*/ds.createRef(String.class, "id");
                                        java.util.function.Function<Object, Object> refs = /*~~(Datastore has no createRef: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead)~~>*/datastore::createRef;
                                        Object fine = advanced.createRef(String.class, "id");
                                        int hash = datastore.hashCode();
                                    }

                                    public <T extends Datastore> void bounded(T datastore) {
                                        /*~~(Datastore has no applyDocumentValidations: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead)~~>*/datastore.applyDocumentValidations();
                                        Object ref = /*~~(Datastore has no createRef: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead)~~>*/datastore.createRef(String.class, "id");
                                    }

                                    public void validate(MongoClient client) {
                                        Datastore datastore = /*~~(DatastoreImpl is internal and Datastore is an interface: create the datastore with Morphia.createDatastore(client, config))~~>*/new Datastore(client, MorphiaConfig.load());
                                        datastore.save("entity");
                                        datastore.merge("entity");
                                        /*~~(Datastore has no applyDocumentValidations: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead)~~>*/datastore.applyDocumentValidations();
                                        Runnable indexes = /*~~(Datastore has no applyIndexes: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead)~~>*/datastore::applyIndexes;
                                        int count = /*~~(Datastore has no morphiaCodecProviders: DatastoreImpl is internal and gone in 3.0, so use the public Datastore API instead)~~>*/datastore.morphiaCodecProviders.size();
                                        java.util.function.BiFunction<MongoClient, MorphiaConfig, Datastore> factory = /*~~(DatastoreImpl is internal and Datastore is an interface: create the datastore with Morphia.createDatastore(client, config))~~>*/Datastore::new;
                                        Object anonymous = /*~~(DatastoreImpl is internal and Datastore is an interface: create the datastore with Morphia.createDatastore(client, config))~~>*/new Datastore(client, MorphiaConfig.load()) {};
                                    }
                                }

                                /*~~(DatastoreImpl is internal and can't be extended: wrap a Datastore instead)~~>*/class CustomDatastore extends Datastore {
                                    CustomDatastore(MongoClient client) {
                                        super(client, MorphiaConfig.load());
                                    }
                                }
                                """));
    }

    // EntityInterceptor is renamed to EntityListener in the same run: its implementations must still migrate
    @Test
    void migratesAnEntityInterceptor() {
        rewriteRun(spec -> spec.afterTypeValidationOptions(TypeValidation.none()),
                //language=java
                java(
                        """
                                import dev.morphia.Datastore;
                                import dev.morphia.EntityInterceptor;
                                import dev.morphia.annotations.PrePersist;
                                import org.bson.Document;

                                public class Validation implements EntityInterceptor {
                                    @Override
                                    public boolean hasAnnotation(Class type) {
                                        return type.equals(PrePersist.class);
                                    }

                                    @Override
                                    public void prePersist(Object entity, Document document, Datastore datastore) {
                                        System.out.println(entity);
                                    }
                                }
                                """,
                        """
                                import dev.morphia.Datastore;
                                import dev.morphia.PrePersistListener;

                                public class Validation implements PrePersistListener<Object> {
                                    @Override
                                    public void prePersist(Object entity, Datastore datastore) {
                                        System.out.println(entity);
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
