package dev.morphia.aggregation.codecs.stages;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.QueryStats;

import org.bson.BsonBinary;
import org.bson.BsonBinarySubType;
import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.value;

public class QueryStatsCodec extends StageCodec<QueryStats> {
    public QueryStatsCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<QueryStats> getEncoderClass() {
        return QueryStats.class;
    }

    @Override
    protected void encodeStage(BsonWriter writer, QueryStats value, EncoderContext encoderContext) {
        document(writer, () -> {
            byte[] hmacKey = value.hmacKey();
            if (hmacKey != null) {
                document(writer, "transformIdentifiers", () -> {
                    value(writer, "algorithm", value.algorithm());
                    writer.writeBinaryData("hmacKey", new BsonBinary(BsonBinarySubType.SENSITIVE, hmacKey));
                });
            }
        });
    }
}
