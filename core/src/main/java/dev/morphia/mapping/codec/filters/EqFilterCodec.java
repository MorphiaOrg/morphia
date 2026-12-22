package dev.morphia.mapping.codec.filters;

import dev.morphia.MorphiaDatastore;
import dev.morphia.mapping.codec.CodecHelper;
import dev.morphia.mapping.codec.filters.ArrayFilterCodec.ArrayFilterWriter;
import dev.morphia.query.filters.EqFilter;
import dev.morphia.query.filters.Filter;

import org.bson.BsonValue;
import org.bson.BsonWriter;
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
        BsonValue value = CodecHelper.encoded(datastore, raw, encoderContext);
        // the server runs any operators in a bare document, so only $eq compares with one. A bare regex matches strings, which a
        // query's eq keeps doing (#4881) but an array filter's eq never did.
        if (value.isDocument() || value.isRegularExpression() && writer instanceof ArrayFilterWriter) {
            document(writer, path, () -> {
                writer.writeName(filter.getName());
                CodecHelper.bsonValue(writer, value, encoderContext);
            });
        } else {
            writer.writeName(path);
            CodecHelper.bsonValue(writer, value, encoderContext);
        }
    }

    @Override
    public Class<EqFilter> getEncoderClass() {
        return EqFilter.class;
    }
}
