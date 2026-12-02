package dev.morphia.mapping.codec.expressions;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.expressions.impls.SimilarityExpression;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecRegistry;

import static dev.morphia.mapping.codec.CodecHelper.array;
import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.encodeIfNotNull;
import static dev.morphia.mapping.codec.CodecHelper.value;

/**
 * Encodes the vector similarity expressions: the concise {@code [ <vector1>, <vector2> ]} form when no score option is
 * set, and the {@code { vectors: [ <vector1>, <vector2> ], score: <boolean> }} form when it is.
 */
public class SimilarityExpressionCodec extends BaseExpressionCodec<SimilarityExpression> {
    public SimilarityExpressionCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public void encode(BsonWriter writer, SimilarityExpression similarity, EncoderContext encoderContext) {
        CodecRegistry registry = datastore.getCodecRegistry();
        Runnable vectors = () -> {
            encodeIfNotNull(registry, writer, similarity.first(), encoderContext);
            encodeIfNotNull(registry, writer, similarity.second(), encoderContext);
        };
        Boolean score = similarity.score();
        if (score == null) {
            array(writer, similarity.operation(), vectors);
        } else {
            document(writer, similarity.operation(), () -> {
                array(writer, "vectors", vectors);
                value(writer, "score", score);
            });
        }
    }

    @Override
    public Class<SimilarityExpression> getEncoderClass() {
        return SimilarityExpression.class;
    }
}
