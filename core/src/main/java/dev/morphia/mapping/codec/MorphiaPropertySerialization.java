package dev.morphia.mapping.codec;

import java.lang.annotation.Annotation;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.LoadOnly;
import dev.morphia.annotations.NotSaved;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.codec.pojo.PropertyModelBuilder;

import org.bson.codecs.pojo.PropertySerialization;

/**
 * Determines if a property should be serialized or not
 */
@SuppressWarnings("removal")
public class MorphiaPropertySerialization implements PropertySerialization {
    private final List<Annotation> annotations;
    private final MorphiaConfig config;
    private final int modifiers;
    /**
     * The class of a value last seen to be neither a {@link Map} nor a {@link Collection}, which always holds for that
     * class. Checking it first skips the interface checks, which are slow here: this one method sees every property's
     * values, so the JIT can't specialize them. A racy cache of an immutable value: a stale read only costs the checks.
     */
    @Nullable
    private Class<?> plainClass;

    /**
     * @param config   the configuration to use
     * @param property the property in question
     */
    public MorphiaPropertySerialization(MorphiaConfig config, PropertyModelBuilder property) {
        this.config = config;
        annotations = property.annotations();
        modifiers = property.modifiers();
    }

    @Override
    public boolean shouldSerialize(@Nullable Object value) {
        if (!config.storeNulls() && value == null) {
            return false;
        }
        if (config.ignoreFinals() && Modifier.isFinal(modifiers)) {
            return false;
        }
        if (!config.storeEmpties() && value != null && value.getClass() != plainClass && isEmptyContainer(value)) {
            return false;
        }
        return doesNotHaveAnnotation(LoadOnly.class) && doesNotHaveAnnotation(NotSaved.class);
    }

    /**
     * @return true if the value is an empty Map or Collection. Remembers the class of a value that is neither.
     */
    private boolean isEmptyContainer(Object value) {
        boolean map = value instanceof Map;
        boolean collection = value instanceof Collection;
        if (!map && !collection) {
            plainClass = value.getClass();
            return false;
        }
        return map && ((Map<?, ?>) value).isEmpty() || collection && ((Collection<?>) value).isEmpty();
    }

    private boolean doesNotHaveAnnotation(Class<? extends Annotation> annotationClass) {
        return annotations.stream().noneMatch(a -> a.annotationType().equals(annotationClass));
    }
}
