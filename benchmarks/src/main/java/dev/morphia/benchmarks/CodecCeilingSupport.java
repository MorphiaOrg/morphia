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
     * Opens Morphia's registry for {@code variant}: reflection for {@code handwritten}, and critter with
     * the matching {@code Designed*Encoders} installed (and checked against critter's own encoders) for the
     * {@code designed} variants.
     */
    static CodecRegistry morphiaRegistry(String variant, MongoClient client) {
        MapperVariant mapperVariant = MapperVariant.of(switch (variant) {
            case "handwritten" -> "reflection";
            case "designed", "designed-direct", "designed-prim", "designed-plain", "designed-all", "designed-dispatch" -> "critter";
            default -> variant;
        });
        MorphiaConfig config = Fixtures.config(mapperVariant);
        CodecRegistry registry = Fixtures.codecRegistry(client, config, Fixtures.mappedMapper(mapperVariant, config));
        if (variant.startsWith("designed")) {
            switch (variant) {
                case "designed" -> DesignedEncoders.install(registry);
                case "designed-direct" -> DesignedDirectEncoders.install(registry);
                case "designed-prim" -> DesignedPrimEncoders.install(registry);
                case "designed-plain" -> DesignedPlainEncoders.install(registry);
                case "designed-all" -> DesignedAllEncoders.install(registry);
                case "designed-dispatch" -> DesignedDispatchEncoders.install(registry);
                default -> throw new IllegalArgumentException(variant);
            }
            CodecRegistry shared = morphiaRegistry("critter", client);
            for (Models model : DesignedEncoders.MODELS) {
                verifyEncode(codec(variant, registry, model), codec("critter", shared, model), model);
            }
        }
        return registry;
    }

    /**
     * Encodes the same entity with the designed and the shared encoder; the bytes must match.
     */
    private static void verifyEncode(Codec<Object> designed, Codec<Object> shared, Models model) {
        Object entity = model.sample();
        if (!Arrays.equals(encode(designed, entity), encode(shared, entity))) {
            throw new IllegalStateException("Designed encoder for %s disagrees with Morphia".formatted(model));
        }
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
