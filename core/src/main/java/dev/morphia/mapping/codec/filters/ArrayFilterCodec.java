package dev.morphia.mapping.codec.filters;

import dev.morphia.MorphiaDatastore;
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
        DocumentWriter conditions = new DocumentWriter(datastore.getMapper().getConfig(), null, true);
        document(conditions, () -> arrayFilter.filters()
                .forEach(filter -> conditions.encode(datastore.getCodecRegistry(), filter, encoderContext)));
        datastore.getCodecRegistry().get(Document.class).encode(writer, conditions.getDocument(), encoderContext);
    }

    @Override
    public Class<ArrayFilter> getEncoderClass() {
        return ArrayFilter.class;
    }
}
