package dev.morphia.test.config;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;

import dev.morphia.Datastore;
import dev.morphia.Morphia;
import dev.morphia.MorphiaDatastore;
import dev.morphia.config.ManualMorphiaConfig;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.config.MorphiaConfigHelper;
import dev.morphia.mapping.MappingException;
import dev.morphia.test.TestBase;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

public class TestConfig extends TestBase {
    private static final String PROFILE = "smallrye.config.profile";

    @Test
    public void testConfig() {
        Datastore datastore = Morphia.createDatastore(getMongoClient());
    }

    @Test
    public void loadSpecificConfigFiles() {
        var config = MorphiaConfig.load("META-INF/morphia-config-packageless.properties");

        Assertions.assertEquals("morphia", config.database());
        Assertions.assertEquals(List.of(".*"), config.packages());

        // this will fail because some of the test entities are intentionally invalid to test validations.  But that it fails at all
        // means that the mapper is scanning *all* the classes as expected when no packages are specified.
        Assertions.assertThrows(MappingException.class, () -> {
            MorphiaDatastore datastore = (MorphiaDatastore) Morphia.createDatastore(getMongoClient(), config);
            Assertions.assertFalse(datastore.getMapper().getMappedEntities().isEmpty(), "Should find packages to map by default");
        });
    }

    @Test
    @ResourceLock(Resources.SYSTEM_PROPERTIES)
    public void loadProfileSpecificConfig() {
        var location = "META-INF/morphia-config-profiles.properties";
        var previous = System.clearProperty(PROFILE);
        try {
            var base = MorphiaConfig.load(location);
            Assertions.assertEquals("base_db", base.database(), "no profile should use the base file");
            Assertions.assertEquals("base_key", base.discriminatorKey());
            Assertions.assertFalse(base.applyIndexes(), "%envtest keys should be ignored without the profile");

            System.setProperty(PROFILE, "other");
            var other = MorphiaConfig.load(location);
            Assertions.assertEquals("base_db", other.database(), "an unrelated profile should use the base file");
            Assertions.assertFalse(other.applyIndexes(), "%envtest keys should be ignored under another profile");

            System.setProperty(PROFILE, "envtest");
            var envtest = MorphiaConfig.load(location);
            Assertions.assertEquals("envtest_db", envtest.database(), "the profile file should override the base file");
            Assertions.assertEquals("base_key", envtest.discriminatorKey(), "values missing from the profile file come from the base file");
            Assertions.assertTrue(envtest.applyIndexes(), "%envtest keys should apply under the profile");
        } finally {
            if (previous == null) {
                System.clearProperty(PROFILE);
            } else {
                System.setProperty(PROFILE, previous);
            }
        }
    }

    @Test
    public void generateExampleConfigFiles() throws IOException {
        var root = findProjectRoot();

        var docsTarget = new File(root, "docs/modules/ROOT/examples");

        try (var writer = new FileWriter(new File(docsTarget, "complete-morphia-config.properties"))) {
            var configContents = MorphiaConfigHelper.dumpConfigurationFile(new ManualMorphiaConfig(), true);
            writer.write(configContents);
            writer.flush();
        }

        try (var writer = new FileWriter(new File(docsTarget, "minimal-morphia-config.properties"))) {
            var configContents = MorphiaConfigHelper.dumpConfigurationFile(new ManualMorphiaConfig(), false);
            writer.write(configContents);
            writer.flush();
        }

        try (var writer = new FileWriter(new File(docsTarget, "legacy-morphia-config.properties"))) {
            var configContents = MorphiaConfigHelper.dumpConfigurationFile(new ManualMorphiaConfig()
                    .legacy(), false);
            writer.write(configContents);
            writer.flush();
        }
    }

    private File findProjectRoot() {
        var root = new File(".").getAbsoluteFile();
        while (root != null && !new File(root, ".git").exists()) {
            root = root.getParentFile();
        }

        if (root == null) {
            throw new IllegalStateException("Could not find .git directory");
        }
        return root;
    }
}
