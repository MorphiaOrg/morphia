package dev.morphia.mapping.validation.classrules;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.codec.ArrayAccessor;
import dev.morphia.mapping.codec.FieldAccessor;
import dev.morphia.mapping.codec.MethodAccessor;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.pojo.PropertyModel;
import dev.morphia.mapping.internal.ConstructorCreator;
import dev.morphia.mapping.internal.FinalFieldMutation;
import dev.morphia.mapping.validation.ClassConstraint;
import dev.morphia.mapping.validation.ConstraintViolation;
import dev.morphia.mapping.validation.ConstraintViolation.Level;
import dev.morphia.sofia.Sofia;

/**
 * Checks that a type's final properties are all passed to the constructor that creates its instances, so that none of them
 * has to be set reflectively (JEP 500). That's an error on a JVM that denies it and a warning anywhere else.
 */
public class FinalFieldsInConstructor implements ClassConstraint {
    private final Predicate<Class<?>> denied;

    /**
     * Creates the rule for this JVM.
     */
    public FinalFieldsInConstructor() {
        this.denied = FinalFieldMutation::denied;
    }

    /**
     * @param denied whether this JVM denies setting final fields reflectively
     */
    public FinalFieldsInConstructor(BooleanSupplier denied) {
        this.denied = writer -> denied.getAsBoolean();
    }

    @Override
    public void check(Mapper mapper, EntityModel model, Set<ConstraintViolation> ve) {
        // reflectiveFinals leaves out finals the configuration ignores, since they're never stored
        if (Modifier.isAbstract(model.getType().getModifiers())) {
            return;
        }
        List<String> reflective = ConstructorCreator.reflectiveFinals(model);
        if (!reflective.isEmpty()) {
            boolean deny = reflective.stream()
                    .anyMatch(name -> denied.test(writer(model, model.getPropertyByName(name))));
            String consequence = deny ? Sofia.finalFieldsDenied() : Sofia.finalFieldsRestricted();
            String type = model.getType().getName();
            String message = ConstructorCreator.hasLifecycleEvents(model)
                    ? Sofia.finalFieldsReflectiveLifecycle(type, reflective, consequence)
                    : Sofia.finalFieldsReflective(type, reflective, consequence);
            ve.add(new ConstraintViolation(deny ? Level.FATAL : Level.WARNING, model, getClass(), message));
        }
    }

    /**
     * The JVM allows or denies a final field write by the module of the class calling {@code Field.set}: Morphia's for
     * its reflective accessors, the declaring class's for critter's runtime nestmates, and the entity's for the writers
     * critter weaves into it.
     */
    private static Class<?> writer(EntityModel model, PropertyModel property) {
        Object accessor = property.getAccessor();
        if (accessor instanceof ArrayAccessor array) {
            accessor = array.delegate();
        }
        if (accessor instanceof FieldAccessor || accessor instanceof MethodAccessor) {
            return FieldAccessor.class;
        }
        Class<?> type = accessor.getClass();
        // shortcut: a woven writer for an inherited field may run in a superclass from another module; probe it there if
        // that case ever shows up
        return type.isHidden() ? type.getNestHost() : model.getType();
    }
}
