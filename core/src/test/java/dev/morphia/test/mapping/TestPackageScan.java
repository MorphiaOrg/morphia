package dev.morphia.test.mapping;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.tools.ToolProvider;

import dev.morphia.Datastore;
import dev.morphia.Morphia;
import dev.morphia.MorphiaDatastore;
import dev.morphia.annotations.Entity;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.MapperType;
import dev.morphia.test.TestBase;
import dev.morphia.test.mapping.scan.base.ScanProbe;
import dev.morphia.test.mapping.scan.sub.ScanChild;
import dev.morphia.test.mapping.scan.sub.ScanTaggedImpl;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

public class TestPackageScan extends TestBase {
    private static final String SUB = "dev.morphia.test.mapping.scan.sub";

    @Test
    public void mapsClassesAnnotatedOutsideThePackage() {
        Mapper mapper = getMapper();
        mapper.mapPackage(SUB);

        Assertions.assertTrue(mapper.isMapped(ScanChild.class), "@Entity is inherited from a superclass in another package");
        Assertions.assertTrue(mapper.isMapped(ScanTaggedImpl.class),
                "@Entity is on an interface two levels up, in another package");
        Assertions.assertFalse(mapper.isMapped(className(SUB + ".NotAnEntity")));
    }

    @Test
    public void doesNotInitializeScannedClasses() {
        getMapper().mapPackage(SUB);

        Assertions.assertTrue(getMapper().isMapped(ScanChild.class));
        Assertions.assertFalse(ScanProbe.entityInitialized, "mapping an entity shouldn't run its static initializer");
        Assertions.assertFalse(ScanProbe.nonEntityInitialized, "the scan shouldn't run static initializers of classes it skips");
    }

    /**
     * In an application server, Morphia can be in a parent of the class loader that has the entities (#4066).
     */
    @ParameterizedTest
    @EnumSource(MapperType.class)
    public void mapsClassesOnlyTheContextClassLoaderSees(MapperType mapperType, @TempDir Path dir) throws Exception {
        compileDeployedEntity(dir);
        Thread thread = Thread.currentThread();
        ClassLoader original = thread.getContextClassLoader();
        try (URLClassLoader application = new URLClassLoader(new URL[] { dir.toUri().toURL() }, Morphia.class.getClassLoader())) {
            Assertions.assertThrows(ClassNotFoundException.class, () -> Class.forName("deployed.DeployedEntity"));

            thread.setContextClassLoader(application);
            Datastore datastore = Morphia.createDatastore(getMongoClient(),
                    buildConfig().mapper(mapperType).packages(List.of("deployed")));
            // later calls can come from threads with another context class loader
            thread.setContextClassLoader(original);

            Class<?> type = application.loadClass("deployed.DeployedEntity");
            Assertions.assertTrue(((MorphiaDatastore) datastore).getMapper().isMapped(type));
            datastore.save(type.getConstructor().newInstance());
            Assertions.assertSame(type, datastore.find(type).first().getClass());
        } finally {
            thread.setContextClassLoader(original);
        }
    }

    private static void compileDeployedEntity(Path dir) throws Exception {
        Path source = dir.resolve("DeployedEntity.java");
        Files.writeString(source, """
                package deployed;

                @dev.morphia.annotations.Entity
                public class DeployedEntity {
                    @dev.morphia.annotations.Id
                    public org.bson.types.ObjectId id;
                }
                """);
        String classpath = Path.of(Entity.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                + File.pathSeparator + Path.of(ObjectId.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Assertions.assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", dir.toString(), "-cp",
                classpath, source.toString()), "Fixture compilation failed");
    }

    private static Class<?> className(String name) {
        try {
            // without initializing, which would defeat the test above
            return Class.forName(name, false, TestPackageScan.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
