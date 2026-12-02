package dev.morphia.aggregation.codecs.stages;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.ListSampledQueries;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.value;

public class ListSampledQueriesCodec extends StageCodec<ListSampledQueries> {
    public ListSampledQueriesCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<ListSampledQueries> getEncoderClass() {
        return ListSampledQueries.class;
    }

    @Override
    protected void encodeStage(BsonWriter writer, ListSampledQueries value, EncoderContext encoderContext) {
        document(writer, () -> value(writer, "namespace", value.namespace()));
    }
}
