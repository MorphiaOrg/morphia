package dev.morphia.config.converters;

import java.util.ArrayList;
import java.util.List;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;

import org.bson.codecs.configuration.CodecProvider;
import org.eclipse.microprofile.config.spi.Converter;

/**
 * Converts a comma delimited list of {@code CodecProvider} class names. smallrye maps a list whose element type is an interface
 * with abstract methods, as {@code CodecProvider} is, as a list of nested configuration groups, so the list is converted whole and
 * split here instead.
 *
 * @hidden
 * @since 3.0
 * @morphia.internal
 */
@MorphiaInternal
public class CodecProviderListConverter implements Converter<List<CodecProvider>> {
    private final CodecProviderConverter converter = new CodecProviderConverter();

    @Override
    @Nullable
    public List<CodecProvider> convert(String value) {
        List<CodecProvider> providers = new ArrayList<>();
        for (String name : value.split(",")) {
            CodecProvider provider = converter.convert(name);
            if (provider != null) {
                providers.add(provider);
            }
        }
        return providers.isEmpty() ? null : providers;
    }
}
