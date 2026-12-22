package dev.morphia.mapping.codec.filters;

import dev.morphia.MorphiaDatastore;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.filters.ArrayFilter;

import org.bson.BsonWriter;
import org.bson.Document;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;

public class ArrayFilterCodec extends BaseFilterCodec<ArrayFilter> {
    public ArrayFilterCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public void encode(BsonWriter writer, ArrayFilter arrayFilter, EncoderContext encoderContext) {
        ArrayFilterWriter conditions = new ArrayFilterWriter(datastore.getMapper().getConfig());
        document(conditions, () -> arrayFilter.filters()
                .forEach(filter -> conditions.encode(datastore.getCodecRegistry(), filter, encoderContext)));
        datastore.getCodecRegistry().get(Document.class).encode(writer, conditions.getDocument(), encoderContext);
    }

    @Override
    public Class<ArrayFilter> getEncoderClass() {
        return ArrayFilter.class;
    }

    /**
     * A query's writer, as it combines the conditions on one field. Its type tells an {@code eq}, however deeply nested, that it's in an
     * array filter, where a regex is compared rather than matched.
     */
    static class ArrayFilterWriter extends DocumentWriter {
        ArrayFilterWriter(MorphiaConfig config) {
            super(config, null, true);
        }
    }
}
