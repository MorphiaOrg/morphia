package dev.morphia.aggregation.codecs.stages;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.Score;
import dev.morphia.aggregation.stages.ScoreNormalization;
import dev.morphia.annotations.internal.MorphiaInternal;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.encodeIfNotNull;
import static dev.morphia.mapping.codec.CodecHelper.value;

/**
 * Encodes a $score stage
 *
 * @hidden
 * @morphia.internal
 * @since 3.0
 */
@MorphiaInternal
public class ScoreCodec extends StageCodec<Score> {
    public ScoreCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<Score> getEncoderClass() {
        return Score.class;
    }

    @Override
    protected void encodeStage(BsonWriter writer, Score value, EncoderContext encoderContext) {
        document(writer, () -> {
            encodeIfNotNull(getCodecRegistry(), writer, "score", value.score(), encoderContext);
            value(writer, "scoreDetails", value.scoreDetails());
            ScoreNormalization normalization = value.normalization();
            if (normalization != null) {
                value(writer, "normalization", normalization.value());
            }
            value(writer, "weight", value.weight());
        });
    }
}
