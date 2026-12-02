package dev.morphia.aggregation.codecs.stages;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.QuerySettings;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.value;

public class QuerySettingsCodec extends StageCodec<QuerySettings> {
    public QuerySettingsCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<QuerySettings> getEncoderClass() {
        return QuerySettings.class;
    }

    @Override
    protected void encodeStage(BsonWriter writer, QuerySettings value, EncoderContext encoderContext) {
        document(writer, () -> {
            if (value.showDebugQueryShape()) {
                value(writer, "showDebugQueryShape", true);
            }
        });
    }
}
