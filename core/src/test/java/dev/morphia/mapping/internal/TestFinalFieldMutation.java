package dev.morphia.mapping.internal;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.constant.ClassDesc;
import java.lang.module.Configuration;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReader;
import java.lang.module.ModuleReference;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import io.smallrye.classfile.ClassFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * #4507: the JVM allows final field writes per module, so the probe must answer for the module that writes.
 */
public class TestFinalFieldMutation {
    private static final String MODULE = "probe.target";

    @Test
    public void probesFromTheCallersModule() throws Exception {
        assumeTrue(Runtime.version().feature() >= 26, "JEP 500's launcher options need JDK 26");
        // Morphia and this test are in the unnamed module, which may set finals. A named module may not.
        Process process = new ProcessBuilder(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java",
                "--illegal-final-field-mutation=deny", "--enable-final-field-mutation=ALL-UNNAMED",
                "-cp", System.getProperty("java.class.path"), TestFinalFieldMutation.class.getName())
                .redirectErrorStream(true)
                .start();
        assertTrue(process.waitFor(2, TimeUnit.MINUTES));
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        assertEquals("morphia denied: false, " + MODULE + " denied: true, again: true", output);
    }

    public static void main(String[] args) throws Exception {
        Class<?> target = namedModuleClass();
        boolean denied = FinalFieldMutation.denied(target);
        // a second caller in that package reuses the probe class the first one defined there
        Class<?> probe = Class.forName(MODULE + ".__MorphiaFinalFieldProbe", false, target.getClassLoader());
        System.out.println("morphia denied: " + FinalFieldMutation.denied() + ", " + MODULE + " denied: " + denied
                + ", again: " + FinalFieldMutation.denied(probe));
    }

    /**
     * Defines an open module holding one empty class, in a layer of its own.
     */
    private static Class<?> namedModuleClass() throws ClassNotFoundException {
        String name = MODULE + ".Target";
        byte[] bytes = ClassFile.of().build(ClassDesc.of(name),
                cb -> cb.withVersion(ClassFile.JAVA_17_VERSION, 0).withFlags(ClassFile.ACC_PUBLIC));
        ModuleDescriptor descriptor = ModuleDescriptor.newOpenModule(MODULE).packages(Set.of(MODULE)).build();
        ModuleReference reference = new ModuleReference(descriptor, null) {
            @Override
            public ModuleReader open() {
                return new ModuleReader() {
                    @Override
                    public Optional<URI> find(String resource) {
                        return Optional.empty();
                    }

                    @Override
                    public Optional<InputStream> open(String resource) {
                        return resource.equals(name.replace('.', '/') + ".class")
                                ? Optional.of(new ByteArrayInputStream(bytes))
                                : Optional.empty();
                    }

                    @Override
                    public Stream<String> list() {
                        return Stream.of(name.replace('.', '/') + ".class");
                    }

                    @Override
                    public void close() {
                    }
                };
            }
        };
        ModuleFinder finder = new ModuleFinder() {
            @Override
            public Optional<ModuleReference> find(String module) {
                return module.equals(MODULE) ? Optional.of(reference) : Optional.empty();
            }

            @Override
            public Set<ModuleReference> findAll() {
                return Set.of(reference);
            }
        };
        ModuleLayer boot = ModuleLayer.boot();
        Configuration configuration = boot.configuration().resolve(finder, ModuleFinder.of(), List.of(MODULE));
        ModuleLayer layer = boot.defineModulesWithOneLoader(configuration, TestFinalFieldMutation.class.getClassLoader());
        return layer.findLoader(MODULE).loadClass(name);
    }
}
