package dev.morphia.mapping.codec;

import java.util.Collection;
import java.util.Map;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.LoadOnly;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.codec.pojo.PropertyModel;

import org.bson.codecs.pojo.PropertySerialization;

/**
 * Determines if a property should be serialized or not
 */
public class MorphiaPropertySerialization implements PropertySerialization<Object> {
    // all fixed once the property is mapped, so worked out here rather than on every value
    private final boolean storeNulls;
    private final boolean storeEmpties;
    private final boolean neverSerialized;
    private final boolean ignoredFinal;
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
    public MorphiaPropertySerialization(MorphiaConfig config, PropertyModel property) {
        storeNulls = config.storeNulls();
        storeEmpties = config.storeEmpties();
        ignoredFinal = config.ignoreFinals() && property.isFinal();
        neverSerialized = property.hasAnnotation(LoadOnly.class) || ignoredFinal;
    }

    /**
     * @return true if the property is a final one that's never stored because the configuration ignores finals
     */
    public boolean isIgnoredFinal() {
        return ignoredFinal;
    }

    @Override
    public boolean shouldSerialize(@Nullable Object value) {
        if (neverSerialized) {
            return false;
        }
        if (value == null) {
            return storeNulls;
        }
        if (storeEmpties) {
            return true;
        }
        Class<?> type = value.getClass();
        if (type == plainClass) {
            return true;
        }
        boolean map = value instanceof Map;
        boolean collection = value instanceof Collection;
        if (!map && !collection) {
            plainClass = type;
            return true;
        }
        return !(map && ((Map<?, ?>) value).isEmpty() || collection && ((Collection<?>) value).isEmpty());
    }
}
