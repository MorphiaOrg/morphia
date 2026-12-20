package dev.morphia.config.converters;

import java.lang.reflect.InvocationTargetException;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.internal.MorphiaInternals;
import dev.morphia.mapping.MappingException;
import dev.morphia.sofia.Sofia;

import org.bson.codecs.configuration.CodecProvider;
import org.eclipse.microprofile.config.spi.Converter;

/**
 * @hidden
 * @morphia.internal
 */
@MorphiaInternal
public class CodecProviderConverter implements Converter<CodecProvider> {
    private final ClassLoader classLoader;

    /**
     * Loads provider classes through the thread's context class loader.
     */
    public CodecProviderConverter() {
        this(MorphiaInternals.contextClassLoader());
    }

    /**
     * @param classLoader the class loader to load provider classes through
     */
    public CodecProviderConverter(ClassLoader classLoader) {
        this.classLoader = classLoader;
    }

    @Override
    @Nullable
    public CodecProvider convert(String value) {
        String name = value.trim();
        if (name.isEmpty()) {
            return null;
        }
        Class<?> type;
        try {
            type = Class.forName(name, true, classLoader);
        } catch (ClassNotFoundException e) {
            throw new MappingException(Sofia.codecProviderClassNotFound(name), e);
        } catch (LinkageError e) {
            // loading initializes the class, so a failing static initializer surfaces here
            Throwable failure = e instanceof ExceptionInInitializerError initializer && initializer.getCause() != null
                    ? initializer.getCause()
                    : e;
            throw new MappingException(Sofia.codecProviderNotCreated(name, failure), e);
        }
        if (!CodecProvider.class.isAssignableFrom(type)) {
            throw new MappingException(Sofia.notACodecProvider(name));
        }
        try {
            return (CodecProvider) type.getConstructor().newInstance();
        } catch (NoSuchMethodException e) {
            throw new MappingException(Sofia.noargConstructorNotFound(type), e);
        } catch (ReflectiveOperationException e) {
            // a constructor's own exception arrives wrapped in an InvocationTargetException, which has no message
            Throwable failure = e instanceof InvocationTargetException invocation && invocation.getCause() != null
                    ? invocation.getCause()
                    : e;
            throw new MappingException(Sofia.codecProviderNotCreated(name, failure), failure);
        }
    }
}
