package dev.morphia.aggregation.codecs.stages;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.ShardedDataDistribution;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;

public class ShardedDataDistributionCodec extends StageCodec<ShardedDataDistribution> {
    public ShardedDataDistributionCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<ShardedDataDistribution> getEncoderClass() {
        return ShardedDataDistribution.class;
    }

    @Override
    protected void encodeStage(BsonWriter writer, ShardedDataDistribution value, EncoderContext encoderContext) {
        document(writer, () -> {
        });
    }
}
