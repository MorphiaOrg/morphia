package dev.morphia.aggregation.codecs.stages;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.ChangeStreamSplitLargeEvent;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;

public class ChangeStreamSplitLargeEventCodec extends StageCodec<ChangeStreamSplitLargeEvent> {
    public ChangeStreamSplitLargeEventCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<ChangeStreamSplitLargeEvent> getEncoderClass() {
        return ChangeStreamSplitLargeEvent.class;
    }

    @Override
    protected void encodeStage(BsonWriter writer, ChangeStreamSplitLargeEvent value, EncoderContext encoderContext) {
        document(writer, () -> {
        });
    }
}
