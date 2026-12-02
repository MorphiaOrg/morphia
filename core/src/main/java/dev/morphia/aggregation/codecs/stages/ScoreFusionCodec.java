package dev.morphia.aggregation.codecs.stages;

import java.util.List;
import java.util.Map.Entry;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.expressions.impls.Expression;
import dev.morphia.aggregation.stages.ScoreFusion;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.annotations.internal.MorphiaInternal;

import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.array;
import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.encodeIfNotNull;
import static dev.morphia.mapping.codec.CodecHelper.value;

/**
 * Encodes a $scoreFusion stage
 *
 * @hidden
 * @morphia.internal
 * @since 3.0
 */
@MorphiaInternal
public class ScoreFusionCodec extends StageCodec<ScoreFusion> {
    public ScoreFusionCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<ScoreFusion> getEncoderClass() {
        return ScoreFusion.class;
    }

    @Override
    @SuppressWarnings({ "unchecked", "rawtypes" })
    protected void encodeStage(BsonWriter writer, ScoreFusion value, EncoderContext encoderContext) {
        document(writer, () -> {
            document(writer, "input", () -> {
                document(writer, "pipelines", () -> {
                    for (Entry<String, List<Stage>> entry : value.pipelines().entrySet()) {
                        array(writer, entry.getKey(), () -> {
                            for (Stage stage : entry.getValue()) {
                                Codec codec = getCodecRegistry().get(stage.getClass());
                                encoderContext.encodeWithChildContext(codec, writer, stage);
                            }
                        });
                    }
                });
                value(writer, "normalization", value.normalization().value());
            });
            Expression expression = value.expression();
            if (!value.weights().isEmpty() || expression != null) {
                document(writer, "combination", () -> {
                    if (!value.weights().isEmpty()) {
                        document(writer, "weights", () -> {
                            value.weights().forEach((name, weight) -> value(writer, name, weight));
                        });
                    }
                    if (expression != null) {
                        value(writer, "method", "expression");
                        encodeIfNotNull(getCodecRegistry(), writer, "expression", expression, encoderContext);
                    }
                });
            }
            value(writer, "scoreDetails", value.scoreDetails());
        });
    }
}
