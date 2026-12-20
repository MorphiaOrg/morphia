package dev.morphia.test.config;

import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.DiscriminatorFunction;
import dev.morphia.mapping.codec.pojo.EntityModelBuilder;
import dev.morphia.mapping.strategy.KebabCase;
import dev.morphia.mapping.strategy.SnakeCase;
import dev.morphia.query.DefaultQueryFactory;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Some threads have no context class loader (#4864). Morphia then loads classes through its own.
 */
public class TestNullContextClassLoader {
    @Test
    public void loadsConfig() {
        Thread thread = Thread.currentThread();
        ClassLoader original = thread.getContextClassLoader();
        thread.setContextClassLoader(null);
        try {
            MorphiaConfig config = MorphiaConfig.load("META-INF/morphia-config-class-names.properties");

            // without the file, load() returns defaults
            assertEquals("class_names", config.database());
            assertEquals(SnakeCase.class, config.collectionNaming().getClass());
            assertEquals(KebabCase.class, config.propertyNaming().getClass());
            assertEquals(CustomDiscriminator.class, config.discriminator().getClass());
            assertEquals(DefaultQueryFactory.class, config.queryFactory().getClass());
        } finally {
            thread.setContextClassLoader(original);
        }
    }

    @Test
    public void loadsConfigWithANullLoaderAndAProfile() {
        // with a profile active, smallrye checks the profile's file through the loader it was given
        String profile = System.setProperty("smallrye.config.profile", "nullloader");
        Thread thread = Thread.currentThread();
        ClassLoader original = thread.getContextClassLoader();
        thread.setContextClassLoader(null);
        try {
            assertEquals("class_names", MorphiaConfig.load("META-INF/morphia-config-class-names.properties", null).database());
        } finally {
            thread.setContextClassLoader(original);
            if (profile == null) {
                System.clearProperty("smallrye.config.profile");
            } else {
                System.setProperty("smallrye.config.profile", profile);
            }
        }
    }

    public static class CustomDiscriminator extends DiscriminatorFunction {
        @Override
        public String compute(EntityModelBuilder builder) {
            return "custom";
        }
    }
}
