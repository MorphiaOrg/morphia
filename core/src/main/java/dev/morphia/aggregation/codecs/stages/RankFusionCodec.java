package dev.morphia.aggregation.codecs.stages;

import java.util.List;
import java.util.Map.Entry;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.RankFusion;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.annotations.internal.MorphiaInternal;

import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.array;
import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.value;

/**
 * Encodes a $rankFusion stage
 *
 * @hidden
 * @morphia.internal
 * @since 3.0
 */
@MorphiaInternal
public class RankFusionCodec extends StageCodec<RankFusion> {
    public RankFusionCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<RankFusion> getEncoderClass() {
        return RankFusion.class;
    }

    @Override
    @SuppressWarnings({ "unchecked", "rawtypes" })
    protected void encodeStage(BsonWriter writer, RankFusion value, EncoderContext encoderContext) {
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
            });
            if (!value.weights().isEmpty()) {
                document(writer, "combination", () -> {
                    document(writer, "weights", () -> {
                        value.weights().forEach((name, weight) -> value(writer, name, weight));
                    });
                });
            }
            value(writer, "scoreDetails", value.scoreDetails());
        });
    }
}
