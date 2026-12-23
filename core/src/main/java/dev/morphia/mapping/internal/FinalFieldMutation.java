package dev.morphia.mapping.internal;

import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodHandles.Lookup;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.InaccessibleObjectException;

import dev.morphia.annotations.internal.MorphiaInternal;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import io.smallrye.classfile.ClassFile;

/**
 * Reports whether this JVM lets code set final fields reflectively. JEP 500 makes JDK 26 warn the first time it happens
 * and lets {@code --illegal-final-field-mutation=deny} refuse it, which a future JDK will do by default. Rather than read
 * the launcher options, which differ by JDK, Morphia asks the JVM by setting a final field from the module that would set one.
 * <p>
 * The JVM decides per calling module: {@code --enable-final-field-mutation} can enable some modules and not others.
 * Morphia's reflective accessors call from Morphia's module, while critter's generated writers call from the entity's, so
 * each is probed from its own module (#4507).
 *
 * @morphia.internal
 * @hidden
 */
@MorphiaInternal
public final class FinalFieldMutation {
    private static final String PROBE_NAME = "__MorphiaFinalFieldProbe";
    // a ClassValue, unlike a map keyed by Module, doesn't keep a discarded application's class loader alive
    private static final ClassValue<Boolean> CALLERS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> caller) {
            return probe(caller);
        }
    };

    @SuppressFBWarnings(value = "URF_UNREAD_FIELD", justification = "only written, to probe the JVM")
    private final Object probe = new Object();

    private FinalFieldMutation() {
    }

    /**
     * Probes the JVM from Morphia's module on first use. On JDK 26 in its default {@code warn} mode, that first use
     * triggers the JVM's one-time warning, so call this only when an entity would set a final field reflectively anyway.
     *
     * @return true if Morphia's own code can't set a final field reflectively on this JVM
     */
    public static boolean denied() {
        return Probe.DENIED;
    }

    /**
     * Probes the JVM from {@code caller}'s module on first use, by defining a small class in {@code caller}'s package that
     * sets a final field of its own. Like {@link #denied()}, call this only when a final field would be set anyway.
     *
     * @param caller the class whose code sets final fields reflectively
     * @return true if code in {@code caller}'s module can't set a final field reflectively on this JVM
     */
    public static boolean denied(Class<?> caller) {
        return caller.getModule() == FinalFieldMutation.class.getModule() ? denied() : CALLERS.get(caller);
    }

    private static boolean probe(Class<?> caller) {
        Lookup lookup;
        try {
            lookup = MethodHandles.privateLookupIn(caller, MethodHandles.lookup());
        } catch (IllegalAccessException e) {
            // caller's package isn't open to Morphia, so Morphia can't run code there; answer for Morphia's module instead
            return denied();
        }
        MethodHandle probe;
        try {
            probe = lookup.findStatic(probeClass(lookup), "probe", MethodType.methodType(void.class));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not probe final field mutation from " + caller.getModule(), e);
        }
        try {
            probe.invokeExact();
            return false;
        } catch (IllegalAccessException | InaccessibleObjectException e) {
            return true;
        } catch (Throwable e) {
            throw new IllegalStateException("Could not probe final field mutation from " + caller.getModule(), e);
        }
    }

    private static Class<?> probeClass(Lookup lookup) throws IllegalAccessException {
        String pkg = lookup.lookupClass().getPackageName();
        String name = pkg.isEmpty() ? PROBE_NAME : pkg + "." + PROBE_NAME;
        try {
            return lookup.defineClass(probeBytes(ClassDesc.of(name)));
        } catch (LinkageError e) {
            // already defined in this package, for another caller or by another copy of Morphia
            try {
                return lookup.findClass(name);
            } catch (ClassNotFoundException notFound) {
                throw e;
            }
        }
    }

    /**
     * The probe class: {@code public static void probe()} sets its own private final field {@code f} through
     * {@code Field.set}, the way critter's generated writers set an entity's.
     */
    private static byte[] probeBytes(ClassDesc probe) {
        ClassDesc field = ClassDesc.of(Field.class.getName());
        MethodTypeDesc init = MethodTypeDesc.of(ConstantDescs.CD_void);
        return ClassFile.of().build(probe, cb -> {
            cb.withVersion(ClassFile.JAVA_17_VERSION, 0);
            cb.withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_FINAL | ClassFile.ACC_SYNTHETIC);
            cb.withField("f", ConstantDescs.CD_Object, ClassFile.ACC_PRIVATE | ClassFile.ACC_FINAL);
            cb.withMethodBody("<init>", init, ClassFile.ACC_PRIVATE, cod -> cod
                    .aload(0)
                    .invokespecial(ConstantDescs.CD_Object, "<init>", init)
                    .return_());
            cb.withMethodBody("probe", init, ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, cod -> cod
                    .ldc(probe)
                    .ldc("f")
                    .invokevirtual(ConstantDescs.CD_Class, "getDeclaredField", MethodTypeDesc.of(field, ConstantDescs.CD_String))
                    .dup()
                    .iconst_1()
                    .invokevirtual(field, "setAccessible", MethodTypeDesc.of(ConstantDescs.CD_void, ConstantDescs.CD_boolean))
                    .new_(probe)
                    .dup()
                    .invokespecial(probe, "<init>", init)
                    .new_(ConstantDescs.CD_Object)
                    .dup()
                    .invokespecial(ConstantDescs.CD_Object, "<init>", init)
                    .invokevirtual(field, "set", MethodTypeDesc.of(ConstantDescs.CD_void, ConstantDescs.CD_Object,
                            ConstantDescs.CD_Object))
                    .return_());
        });
    }

    private static final class Probe {
        private static final boolean DENIED = probe();

        private static boolean probe() {
            try {
                Field field = FinalFieldMutation.class.getDeclaredField("probe");
                field.setAccessible(true);
                field.set(new FinalFieldMutation(), new Object());
                return false;
            } catch (IllegalAccessException | InaccessibleObjectException e) {
                return true;
            } catch (NoSuchFieldException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
