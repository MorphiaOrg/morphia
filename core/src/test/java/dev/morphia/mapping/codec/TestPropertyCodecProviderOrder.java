package dev.morphia.mapping.codec;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;

import dev.morphia.MorphiaDatastore;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.config.ManualMorphiaConfig;
import dev.morphia.mapping.MapperType;

import org.bson.BsonDocument;
import org.bson.BsonDocumentReader;
import org.bson.BsonDocumentWriter;
import org.bson.BsonReader;
import org.bson.BsonString;
import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.pojo.PropertyCodecRegistry;
import org.bson.codecs.pojo.TypeWithTypeParameters;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * A {@link MorphiaPropertyCodecProvider} registered through {@link java.util.ServiceLoader} is consulted ahead of Morphia's
 * own, so it can take over a type the defaults would claim, such as a {@code Map}.
 */
public class TestPropertyCodecProviderOrder {
    @ParameterizedTest
    @EnumSource(MapperType.class)
    void registeredProvidersComeBeforeTheDefaults(MapperType mapperType, @TempDir Path services) throws IOException {
        Path file = services.resolve("META-INF/services/" + MorphiaPropertyCodecProvider.class.getName());
        Files.createDirectories(file.getParent());
        Files.writeString(file, TaggedMapProvider.class.getName());

        Thread thread = Thread.currentThread();
        ClassLoader original = thread.getContextClassLoader();
        try (MongoClient client = MongoClients.create("mongodb://localhost:1");
                URLClassLoader loader = new URLClassLoader(new URL[] { services.toUri().toURL() }, original)) {
            thread.setContextClassLoader(loader);
            MorphiaDatastore datastore = new MorphiaDatastore(client, ManualMorphiaConfig.configure()
                    .database("property_codec_provider_order")
                    .mapper(mapperType)
                    .applyIndexes(false)
                    .applyCaps(false)
                    .applyDocumentValidations(false));
            datastore.getMapper().map(Tagged.class);

            Tagged tagged = new Tagged();
            tagged.id = new ObjectId();
            tagged.tags = new TaggedMap();
            tagged.tags.put("color", "red");

            Codec<Tagged> codec = datastore.getCodecRegistry().get(Tagged.class);
            BsonDocument document = new BsonDocument();
            codec.encode(new BsonDocumentWriter(document), tagged, EncoderContext.builder().build());

            Assertions.assertEquals(new BsonString("color=red"), document.get("tags"), document.toJson());
            Tagged decoded = codec.decode(new BsonDocumentReader(document), DecoderContext.builder().build());
            Assertions.assertEquals(tagged.tags, decoded.tags);
        } finally {
            thread.setContextClassLoader(original);
        }
    }

    @Entity("tagged")
    public static class Tagged {
        @Id
        ObjectId id;
        TaggedMap tags;
    }

    public static class TaggedMap extends HashMap<String, String> {
    }

    /**
     * Writes a {@link TaggedMap} as a single {@code key=value} string, which Morphia's own map codec would never do.
     */
    public static class TaggedMapProvider extends MorphiaPropertyCodecProvider {
        @Override
        @SuppressWarnings("unchecked")
        public <T> Codec<T> get(TypeWithTypeParameters<T> type, PropertyCodecRegistry registry) {
            return TaggedMap.class.equals(type.getType()) ? (Codec<T>) new TaggedMapCodec() : null;
        }
    }

    private static class TaggedMapCodec implements Codec<TaggedMap> {
        @Override
        public TaggedMap decode(BsonReader reader, DecoderContext decoderContext) {
            TaggedMap map = new TaggedMap();
            for (String entry : List.of(reader.readString().split(";"))) {
                String[] parts = entry.split("=", 2);
                map.put(parts[0], parts[1]);
            }
            return map;
        }

        @Override
        public void encode(BsonWriter writer, TaggedMap value, EncoderContext encoderContext) {
            StringBuilder builder = new StringBuilder();
            value.forEach((key, entry) -> builder.append(builder.isEmpty() ? "" : ";").append(key).append('=').append(entry));
            writer.writeString(builder.toString());
        }

        @Override
        public Class<TaggedMap> getEncoderClass() {
            return TaggedMap.class;
        }
    }
}
