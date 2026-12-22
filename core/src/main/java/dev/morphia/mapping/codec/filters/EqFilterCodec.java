package dev.morphia.mapping.codec.filters;

import dev.morphia.MorphiaDatastore;
import dev.morphia.mapping.codec.CodecHelper;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.filters.EqFilter;
import dev.morphia.query.filters.Filter;

import org.bson.BsonWriter;
import org.bson.Document;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;

public class EqFilterCodec extends BaseFilterCodec<EqFilter> {
    public EqFilterCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public void encode(BsonWriter writer, EqFilter filter, EncoderContext encoderContext) {
        String path = filter.path(datastore.getMapper());
        if (filter.isNot()) {
            document(writer, path, () -> {
                document(writer, "$not", () -> {
                    writer.writeName(filter.getName());
                    CodecHelper.unnamedValue(writer, datastore, filter.getValue(datastore), encoderContext);
                });
            });
        } else {
            Object raw = filter.getValue(datastore);
            // a query's writer, so dates keep their instant
            DocumentWriter encoded = new DocumentWriter(datastore.getMapper().getConfig(), null, true);
            document(encoded, () -> CodecHelper.namedValue(encoded, datastore, "value", raw, encoderContext));
            Object value = encoded.getDocument().get("value");
            if (path.isEmpty()) {
                // an operator on an element, as in a fieldless $elemMatch
                CodecHelper.namedValue(writer, datastore, filter.getName(), value, encoderContext);
            } else if (value instanceof Document && !(raw instanceof Filter)) {
                // the server runs any operators in a bare document, so only $eq compares with one. A Filter is the operator meant.
                document(writer, path, () -> CodecHelper.namedValue(writer, datastore, filter.getName(), value, encoderContext));
            } else {
                CodecHelper.namedValue(writer, datastore, path, value, encoderContext);
            }
        }
    }

    @Override
    public Class<EqFilter> getEncoderClass() {
        return EqFilter.class;
    }
}
