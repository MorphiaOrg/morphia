package dev.morphia.aggregation.codecs.stages;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.ListClusterCatalog;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;

public class ListClusterCatalogCodec extends StageCodec<ListClusterCatalog> {
    public ListClusterCatalogCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<ListClusterCatalog> getEncoderClass() {
        return ListClusterCatalog.class;
    }

    @Override
    protected void encodeStage(BsonWriter writer, ListClusterCatalog value, EncoderContext encoderContext) {
        document(writer, () -> {
            if (value.shards()) {
                writer.writeBoolean("shards", true);
            }
            if (value.balancingConfiguration()) {
                writer.writeBoolean("balancingConfiguration", true);
            }
        });
    }
}
