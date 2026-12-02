package dev.morphia.mapping.codec.expressions;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.expressions.impls.MinMaxScalerExpression;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecRegistry;

import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.encodeIfNotNull;

public class MinMaxScalerExpressionCodec extends BaseExpressionCodec<MinMaxScalerExpression> {
    public MinMaxScalerExpressionCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public void encode(BsonWriter writer, MinMaxScalerExpression scaler, EncoderContext encoderContext) {
        // The server rejects the shorthand { $minMaxScaler: <input> } the manual shows, so the document form is always
        // written.
        document(writer, scaler.operation(), () -> {
            CodecRegistry registry = datastore.getCodecRegistry();
            encodeIfNotNull(registry, writer, "input", scaler.input(), encoderContext);
            encodeIfNotNull(registry, writer, "min", scaler.min(), encoderContext);
            encodeIfNotNull(registry, writer, "max", scaler.max(), encoderContext);
        });
    }

    @Override
    public Class<MinMaxScalerExpression> getEncoderClass() {
        return MinMaxScalerExpression.class;
    }
}
