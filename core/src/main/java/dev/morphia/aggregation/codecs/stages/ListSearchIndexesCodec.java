package dev.morphia.aggregation.codecs.stages;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.ListSearchIndexes;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.value;

public class ListSearchIndexesCodec extends StageCodec<ListSearchIndexes> {
    public ListSearchIndexesCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<ListSearchIndexes> getEncoderClass() {
        return ListSearchIndexes.class;
    }

    @Override
    protected void encodeStage(BsonWriter writer, ListSearchIndexes value, EncoderContext encoderContext) {
        document(writer, () -> {
            value(writer, "id", value.id());
            value(writer, "name", value.name());
        });
    }
}
