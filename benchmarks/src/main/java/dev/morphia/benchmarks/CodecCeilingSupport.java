package dev.morphia.benchmarks;

import java.nio.ByteBuffer;
import java.util.Arrays;

import com.mongodb.client.MongoClient;

import dev.morphia.config.MorphiaConfig;

import org.bson.BsonBinaryReader;
import org.bson.BsonBinaryWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.io.BasicOutputBuffer;

/**
 * Shared setup for the codec-ceiling benchmarks: picks Morphia's codec for a mapper variant or the hand-written one,
 * and checks that the hand-written codecs agree with Morphia byte for byte.
 */
final class CodecCeilingSupport {
    static final EncoderContext ENCODER_CONTEXT = EncoderContext.builder().isEncodingCollectibleDocument(true).build();
    static final DecoderContext DECODER_CONTEXT = DecoderContext.builder().build();

    private CodecCeilingSupport() {
    }

    /**
     * Opens Morphia's registry for {@code variant}, or for reflection when {@code variant} is {@code handwritten}.
     */
    static CodecRegistry morphiaRegistry(String variant, MongoClient client) {
        MapperVariant mapperVariant = MapperVariant.of(variant.equals("handwritten") ? "reflection" : variant);
        MorphiaConfig config = Fixtures.config(mapperVariant);
        return Fixtures.codecRegistry(client, config, Fixtures.mappedMapper(mapperVariant, config));
    }

    @SuppressWarnings("unchecked")
    static Codec<Object> codec(String variant, CodecRegistry morphia, Models model) {
        Codec<?> codec = variant.equals("handwritten") ? HandwrittenCodecs.forModel(model) : morphia.get(model.type());
        if (variant.equals("handwritten")) {
            verify((Codec<Object>) codec, (Codec<Object>) morphia.get(model.type()), model);
        }
        return (Codec<Object>) codec;
    }

    /**
     * Decodes the same Morphia-written document with each codec and re-encodes, so both directions are checked against
     * Morphia's own output. Lifecycle callbacks run the same number of times on both sides.
     */
    private static void verify(Codec<Object> handwritten, Codec<Object> morphia, Models model) {
        byte[] stored = encode(morphia, model.sample());
        byte[] viaMorphia = encode(morphia, decode(morphia, stored));
        byte[] decodedByHand = encode(morphia, decode(handwritten, stored));
        byte[] encodedByHand = encode(handwritten, decode(morphia, stored));
        if (!Arrays.equals(viaMorphia, decodedByHand) || !Arrays.equals(viaMorphia, encodedByHand)) {
            throw new IllegalStateException("Hand-written codec for %s disagrees with Morphia".formatted(model));
        }
    }

    static byte[] encode(Codec<Object> codec, Object value) {
        BasicOutputBuffer buffer = new BasicOutputBuffer(512);
        try (BsonBinaryWriter writer = new BsonBinaryWriter(buffer)) {
            codec.encode(writer, value, ENCODER_CONTEXT);
        }
        return buffer.toByteArray();
    }

    static Object decode(Codec<Object> codec, byte[] bytes) {
        try (BsonBinaryReader reader = new BsonBinaryReader(ByteBuffer.wrap(bytes))) {
            return codec.decode(reader, DECODER_CONTEXT);
        }
    }
}
