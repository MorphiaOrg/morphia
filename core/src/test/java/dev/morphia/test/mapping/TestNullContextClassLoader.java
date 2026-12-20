package dev.morphia.test.mapping;

import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.codec.Conversions;

import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;

/**
 * Some threads have no context class loader (#4864). Morphia then loads classes through its own.
 */
public class TestNullContextClassLoader {
    @Test
    public void convertsAClassName() {
        Thread thread = Thread.currentThread();
        ClassLoader original = thread.getContextClassLoader();
        thread.setContextClassLoader(null);
        try {
            assertEquals(Conversions.convert(Conversions.class.getName(), Class.class), Conversions.class);
        } finally {
            thread.setContextClassLoader(original);
        }
    }

    @Test
    public void loadsConfigWithAProfile() {
        // an active profile makes SmallRye check the class loader itself, which threw an NPE on a null loader
        Thread thread = Thread.currentThread();
        ClassLoader original = thread.getContextClassLoader();
        String profile = System.setProperty("smallrye.config.profile", "nullloader");
        thread.setContextClassLoader(null);
        try {
            assertEquals(MorphiaConfig.load("META-INF/morphia-config.properties").database(), "morphia_test");
        } finally {
            thread.setContextClassLoader(original);
            if (profile == null) {
                System.clearProperty("smallrye.config.profile");
            } else {
                System.setProperty("smallrye.config.profile", profile);
            }
        }
    }
}
