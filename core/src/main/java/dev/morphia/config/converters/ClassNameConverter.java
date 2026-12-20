package dev.morphia.config.converters;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.internal.MorphiaInternals;
import dev.morphia.mapping.MappingException;

import org.eclipse.microprofile.config.spi.Converter;

/**
 * @param <T> the target type
 * @hidden
 * @morphia.internal
 */
@MorphiaInternal
@SuppressWarnings("unchecked")
public class ClassNameConverter<T> implements Converter<T> {
    @Override
    @Nullable
    public T convert(String value) throws IllegalArgumentException, NullPointerException {
        return loadClass(value);
    }

    @Nullable
    private T loadClass(@Nullable String value) {
        try {
            if (value == null || value.trim().isEmpty()) {
                return null;
            }
            ClassLoader classLoader = MorphiaInternals.contextClassLoader();
            return ((Class<T>) Class.forName(value, true, classLoader))
                    .getDeclaredConstructor()
                    .newInstance();
        } catch (ReflectiveOperationException e) {
            throw new MappingException(e.getMessage(), e);
        }
    }
}
