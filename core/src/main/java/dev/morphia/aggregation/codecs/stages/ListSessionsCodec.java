package dev.morphia.aggregation.codecs.stages;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.ListSessions;

import org.bson.BsonWriter;
import org.bson.Document;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.array;
import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.value;

public class ListSessionsCodec extends StageCodec<ListSessions> {
    public ListSessionsCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<ListSessions> getEncoderClass() {
        return ListSessions.class;
    }

    @Override
    protected void encodeStage(BsonWriter writer, ListSessions value, EncoderContext encoderContext) {
        document(writer, () -> {
            if (!value.users().isEmpty()) {
                array(writer, "users", () -> {
                    for (Document user : value.users()) {
                        document(writer, () -> {
                            value(writer, "user", user.getString("user"));
                            value(writer, "db", user.getString("db"));
                        });
                    }
                });
            }
            if (value.allUsers()) {
                value(writer, "allUsers", true);
            }
        });
    }
}
