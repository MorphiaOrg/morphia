package dev.morphia.mapping.codec;

import java.util.List;
import java.util.Optional;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;

import dev.morphia.MorphiaDatastore;
import dev.morphia.config.ManualMorphiaConfig;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.config.converters.CodecProviderConverter;
import dev.morphia.config.converters.CodecProviderListConverter;
import dev.morphia.mapping.MapperType;
import dev.morphia.mapping.MappingException;

import org.bson.BsonReader;
import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecProvider;
import org.bson.codecs.configuration.CodecRegistry;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The providers listed in {@link MorphiaConfig#codecProviders()} are loaded in order and consulted ahead of Morphia's own.
 */
// rejectsTheOldKeyAsASystemProperty sets the renamed key JVM-wide, which fails every MorphiaConfig load in test classes run concurrently
@Isolated
public class TestConfiguredCodecProviders {
    @Test
    void loadsTheProvidersFromTheConfigFile() {
        MorphiaConfig config = MorphiaConfig.load("META-INF/morphia-config-codec-providers.properties");

        // the file spaces the names out
        Assertions.assertEquals(List.of(First.class, Second.class),
                config.codecProviders().orElseThrow().stream().map(Object::getClass).toList());
    }

    @Test
    void rejectsTheOldKey() {
        MappingException e = Assertions.assertThrows(MappingException.class,
                () -> MorphiaConfig.load("META-INF/morphia-config-codec-provider.properties"));
        Assertions.assertTrue(e.getMessage().contains("morphia.codec-providers"), e.getMessage());
    }

    // smallrye doesn't reject unknown keys from system properties or the environment, so this would otherwise be ignored
    @Test
    void rejectsTheOldKeyAsASystemProperty() {
        System.setProperty("morphia.codec-provider", First.class.getName());
        try {
            MappingException e = Assertions.assertThrows(MappingException.class,
                    () -> MorphiaConfig.load("META-INF/morphia-config-codec-providers.properties"));
            Assertions.assertTrue(e.getMessage().contains("morphia.codec-providers"), e.getMessage());
            // with no config file too
            Assertions.assertThrows(MappingException.class, () -> MorphiaConfig.load("META-INF/no-such-config.properties"));
        } finally {
            System.clearProperty("morphia.codec-provider");
        }
    }

    @Test
    void setsTheProvidersInCode() {
        First first = new First();
        MorphiaConfig config = ManualMorphiaConfig.configure().codecProviders(List.of(first));

        Assertions.assertEquals(Optional.of(List.of(first)), config.codecProviders());
        Assertions.assertEquals(Optional.empty(), ManualMorphiaConfig.configure().codecProviders());
        Assertions.assertEquals(Optional.empty(), ManualMorphiaConfig.configure().codecProviders(List.of()).codecProviders());
        Assertions.assertEquals(config.codecProviders(), ManualMorphiaConfig.configure(config).codecProviders(), "copies keep them");
    }

    @ParameterizedTest
    @EnumSource(MapperType.class)
    void anEarlierProviderWins(MapperType mapperType) {
        try (MongoClient client = MongoClients.create("mongodb://localhost:1")) {
            MorphiaConfig config = ManualMorphiaConfig.configure()
                    .database("codec_providers")
                    .mapper(mapperType)
                    .packages(List.of())
                    .codecProviders(List.of(new Second(), new First()));
            CodecRegistry registry = new MorphiaDatastore(client, config).getCodecRegistry();

            Assertions.assertEquals("second", ((NamedCodec) registry.get(Money.class)).name);
            // Morphia's own providers come after the configured ones, so a configured provider overrides a built-in codec
            Assertions.assertEquals("first", ((NamedStringCodec) registry.get(String.class)).name);
        }
    }

    @Test
    void theListConverterSplitsTheNames() {
        CodecProviderListConverter converter = new CodecProviderListConverter();
        List<CodecProvider> providers = converter.convert(First.class.getName() + ", ," + Second.class.getName() + ",");

        Assertions.assertEquals(List.of(First.class, Second.class), providers.stream().map(Object::getClass).toList());
        Assertions.assertNull(converter.convert(" , "));
    }

    @Test
    void theConverterRejectsBadClasses() {
        CodecProviderConverter converter = new CodecProviderConverter();
        Assertions.assertInstanceOf(First.class, converter.convert("  " + First.class.getName() + " "));
        Assertions.assertNull(converter.convert("  "));

        for (String name : List.of("dev.morphia.NoSuchProvider", NotAProvider.class.getName(), NeedsArguments.class.getName(),
                Failing.class.getName())) {
            MappingException e = Assertions.assertThrows(MappingException.class, () -> converter.convert(name));
            Assertions.assertTrue(e.getMessage().contains(name), e.getMessage());
        }

        MappingException e = Assertions.assertThrows(MappingException.class, () -> converter.convert(Failing.class.getName()));
        Assertions.assertTrue(e.getMessage().contains("no configuration"), e.getMessage());
        Assertions.assertInstanceOf(IllegalStateException.class, e.getCause());
    }

    public static class Money {
    }

    public static class First implements CodecProvider {
        @Override
        @SuppressWarnings("unchecked")
        public <T> Codec<T> get(Class<T> clazz, CodecRegistry registry) {
            if (clazz == Money.class) {
                return (Codec<T>) new NamedCodec("first");
            }
            if (clazz == String.class) {
                return (Codec<T>) new NamedStringCodec("first");
            }
            return null;
        }
    }

    public static class Second implements CodecProvider {
        @Override
        @SuppressWarnings("unchecked")
        public <T> Codec<T> get(Class<T> clazz, CodecRegistry registry) {
            return clazz == Money.class ? (Codec<T>) new NamedCodec("second") : null;
        }
    }

    public static class NotAProvider {
    }

    public static class NeedsArguments implements CodecProvider {
        public NeedsArguments(String ignored) {
        }

        @Override
        public <T> Codec<T> get(Class<T> clazz, CodecRegistry registry) {
            return null;
        }
    }

    public static class Failing implements CodecProvider {
        public Failing() {
            throw new IllegalStateException("no configuration");
        }

        @Override
        public <T> Codec<T> get(Class<T> clazz, CodecRegistry registry) {
            return null;
        }
    }

    private static class NamedCodec implements Codec<Money> {
        private final String name;

        NamedCodec(String name) {
            this.name = name;
        }

        @Override
        public Money decode(BsonReader reader, DecoderContext decoderContext) {
            reader.skipValue();
            return new Money();
        }

        @Override
        public void encode(BsonWriter writer, Money value, EncoderContext encoderContext) {
            writer.writeString(name);
        }

        @Override
        public Class<Money> getEncoderClass() {
            return Money.class;
        }
    }

    private static class NamedStringCodec implements Codec<String> {
        private final String name;

        NamedStringCodec(String name) {
            this.name = name;
        }

        @Override
        public String decode(BsonReader reader, DecoderContext decoderContext) {
            return reader.readString();
        }

        @Override
        public void encode(BsonWriter writer, String value, EncoderContext encoderContext) {
            writer.writeString(value);
        }

        @Override
        public Class<String> getEncoderClass() {
            return String.class;
        }
    }
}
