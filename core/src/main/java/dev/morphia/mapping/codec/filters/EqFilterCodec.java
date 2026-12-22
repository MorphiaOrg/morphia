package dev.morphia.mapping.codec.filters;

import dev.morphia.MorphiaDatastore;
import dev.morphia.mapping.codec.CodecHelper;
import dev.morphia.mapping.codec.filters.ArrayFilterCodec.ArrayFilterWriter;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.filters.EqFilter;
import dev.morphia.query.filters.Filter;

import org.bson.BsonRegularExpression;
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
        if (filter.isNot() || path.isEmpty()) {
            datastore.getCodecRegistry().get(Filter.class).encode(writer, filter, encoderContext);
            return;
        }
        Object raw = filter.getValue(datastore);
        if (raw instanceof Filter) {
            // the operator meant, written in this writer's context
            CodecHelper.namedValue(writer, datastore, path, raw, encoderContext);
            return;
        }
        // a query's writer, so dates keep their instant
        DocumentWriter encoded = new DocumentWriter(datastore.getMapper().getConfig(), null, true);
        document(encoded, () -> CodecHelper.namedValue(encoded, datastore, "value", raw, encoderContext));
        Object value = encoded.getDocument().get("value");
        // the server runs any operators in a bare document, so only $eq compares with one. A bare regex matches strings, which a
        // query's eq keeps doing (#4881) but an array filter's eq never did.
        if (value instanceof Document || value instanceof BsonRegularExpression && writer instanceof ArrayFilterWriter) {
            document(writer, path, () -> CodecHelper.namedValue(writer, datastore, filter.getName(), value, encoderContext));
        } else {
            CodecHelper.namedValue(writer, datastore, path, value, encoderContext);
        }
    }

    @Override
    public Class<EqFilter> getEncoderClass() {
        return EqFilter.class;
    }
}
