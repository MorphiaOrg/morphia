package dev.morphia.mapping.codec.expressions;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.expressions.impls.HashExpression;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.encodeIfNotNull;

public class HashExpressionCodec extends BaseExpressionCodec<HashExpression> {
    public HashExpressionCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public void encode(BsonWriter writer, HashExpression hash, EncoderContext encoderContext) {
        document(writer, hash.operation(), () -> {
            encodeIfNotNull(datastore.getCodecRegistry(), writer, "input", hash.input(), encoderContext);
            writer.writeString("algorithm", hash.algorithm().algorithmName());
        });
    }

    @Override
    public Class<HashExpression> getEncoderClass() {
        return HashExpression.class;
    }
}
