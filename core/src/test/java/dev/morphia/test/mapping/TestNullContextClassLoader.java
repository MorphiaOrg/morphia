package dev.morphia.test.mapping;

import java.util.List;
import java.util.concurrent.Callable;

import dev.morphia.Datastore;
import dev.morphia.EntityListener;
import dev.morphia.Morphia;
import dev.morphia.MorphiaDatastore;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.MapperType;
import dev.morphia.mapping.codec.EnumCodecProvider;
import dev.morphia.mapping.discriminator.LowerClassNameDiscriminator;
import dev.morphia.mapping.strategy.KebabCase;
import dev.morphia.mapping.strategy.SnakeCase;
import dev.morphia.query.DefaultQueryFactory;
import dev.morphia.test.TestBase;
import dev.morphia.test.mapping.scan.sub.ScanChild;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Some threads have no context class loader (#4864). Morphia then loads classes through its own.
 */
public class TestNullContextClassLoader extends TestBase {
    private static final String CONFIG = "META-INF/morphia-config-class-names.properties";

    @ParameterizedTest
    @EnumSource(MapperType.class)
    public void createsADatastore(MapperType mapperType) throws Exception {
        MorphiaConfig config = buildConfig().mapper(mapperType).packages(List.of(ScanChild.class.getPackageName()));

        withNullContextClassLoader(() -> {
            assertUsable(Morphia.createDatastore(getMongoClient(), config));
            return null;
        });
    }

    @ParameterizedTest
    @EnumSource(MapperType.class)
    public void createsADatastoreWithANullClassLoader(MapperType mapperType) {
        MorphiaConfig config = buildConfig().mapper(mapperType).packages(List.of(ScanChild.class.getPackageName()));
        Mapper mapper = ((MorphiaDatastore) Morphia.createDatastore(getMongoClient(), config, null)).getMapper();

        Assertions.assertTrue(mapper.isMapped(ScanChild.class));
        Assertions.assertEquals(Holder.class, mapper.getConversions().convert(Holder.class.getName(), Class.class));
    }

    @Test
    public void loadsConfig() throws Exception {
        assertLoaded(withNullContextClassLoader(() -> MorphiaConfig.load(CONFIG)));
        assertLoaded(MorphiaConfig.load(CONFIG, null));
    }

    private static void assertUsable(Datastore datastore) {
        Mapper mapper = ((MorphiaDatastore) datastore).getMapper();
        Assertions.assertTrue(mapper.isMapped(ScanChild.class), "the package scan should find the entity");

        Holder holder = new Holder();
        holder.type = Holder.class;
        datastore.save(holder);
        Holder loaded = datastore.find(Holder.class).first();
        Assertions.assertEquals(holder.id, loaded.id);
        Assertions.assertEquals(Holder.class, loaded.type);
    }

    private static void assertLoaded(MorphiaConfig config) {
        Assertions.assertInstanceOf(SnakeCase.class, config.collectionNaming());
        Assertions.assertInstanceOf(KebabCase.class, config.propertyNaming());
        Assertions.assertInstanceOf(LowerClassNameDiscriminator.class, config.discriminator());
        Assertions.assertInstanceOf(DefaultQueryFactory.class, config.queryFactory());
        Assertions.assertInstanceOf(EnumCodecProvider.class, config.codecProviders().orElseThrow().get(0));
        Assertions.assertInstanceOf(Listener.class, config.listeners().orElseThrow().get(0));
        Assertions.assertFalse(config.propertyAnnotationProviders().isEmpty());
    }

    private static <T> T withNullContextClassLoader(Callable<T> action) throws Exception {
        Thread thread = Thread.currentThread();
        ClassLoader original = thread.getContextClassLoader();
        thread.setContextClassLoader(null);
        try {
            return action.call();
        } finally {
            thread.setContextClassLoader(original);
        }
    }

    @Entity
    public static class Holder {
        @Id
        public ObjectId id;
        public Class<?> type;
    }

    public static class Listener implements EntityListener<Object> {
    }
}
