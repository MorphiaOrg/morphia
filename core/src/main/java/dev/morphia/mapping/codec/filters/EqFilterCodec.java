package dev.morphia.mapping.codec.filters;

import dev.morphia.MorphiaDatastore;
import dev.morphia.mapping.codec.CodecHelper;
import dev.morphia.mapping.codec.filters.ArrayFilterCodec.ArrayFilterWriter;
import dev.morphia.query.filters.EqFilter;
import dev.morphia.query.filters.Filter;

import org.bson.BsonDocument;
import org.bson.BsonDocumentWriter;
import org.bson.BsonValue;
import org.bson.BsonWriter;
import org.bson.codecs.BsonValueCodec;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;

public class EqFilterCodec extends BaseFilterCodec<EqFilter> {
    private static final BsonValueCodec BSON_VALUES = new BsonValueCodec();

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
        // encoded once, then written as BSON, so the registry's codecs don't apply twice
        BsonDocument encoded = new BsonDocument();
        BsonDocumentWriter values = new BsonDocumentWriter(encoded);
        document(values, () -> CodecHelper.namedValue(values, datastore, "value", raw, encoderContext));
        BsonValue value = encoded.get("value");
        // the server runs any operators in a bare document, so only $eq compares with one. A bare regex matches strings, which a
        // query's eq keeps doing (#4881) but an array filter's eq never did.
        if (value.isDocument() || value.isRegularExpression() && writer instanceof ArrayFilterWriter) {
            document(writer, path, () -> {
                writer.writeName(filter.getName());
                BSON_VALUES.encode(writer, value, encoderContext);
            });
        } else {
            writer.writeName(path);
            BSON_VALUES.encode(writer, value, encoderContext);
        }
    }

    @Override
    public Class<EqFilter> getEncoderClass() {
        return EqFilter.class;
    }
}
