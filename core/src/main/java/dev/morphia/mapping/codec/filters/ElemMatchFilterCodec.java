package dev.morphia.mapping.codec.filters;

import java.util.List;

import dev.morphia.MorphiaDatastore;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.filters.ElemMatchFilter;
import dev.morphia.query.filters.Filter;

import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecRegistry;

import static dev.morphia.mapping.codec.CodecHelper.document;

public class ElemMatchFilterCodec extends BaseFilterCodec<ElemMatchFilter> {
    public ElemMatchFilterCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public void encode(BsonWriter writer, ElemMatchFilter elemMatch, EncoderContext encoderContext) {
        if (elemMatch.getField() != null && !elemMatch.getField().equals("")) {
            document(writer, elemMatch.path(datastore.getMapper()), () -> encodeOperator(writer, elemMatch, encoderContext));
        } else if (DocumentWriter.inDocument(writer)) {
            // one operator among others, as in a $pull condition or another $elemMatch
            encodeOperator(writer, elemMatch, encoderContext);
        } else {
            // a value of its own, as in the array $all takes
            document(writer, () -> encodeOperator(writer, elemMatch, encoderContext));
        }
    }

    private void encodeOperator(BsonWriter writer, ElemMatchFilter elemMatch, EncoderContext encoderContext) {
        if (elemMatch.isNot()) {
            document(writer, "$not", () -> encodeFilter(writer, elemMatch, encoderContext));
        } else {
            encodeFilter(writer, elemMatch, encoderContext);
        }
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private void encodeFilter(BsonWriter writer, ElemMatchFilter elemMatch, EncoderContext encoderContext) {
        document(writer, elemMatch.getName(), () -> {
            List<Filter> filters = (List<Filter>) elemMatch.getValue();
            if (filters != null) {
                CodecRegistry registry = datastore.getCodecRegistry();
                for (Filter filter : filters) {
                    Codec codec = registry.get(filter.getClass());
                    codec.encode(writer, filter, encoderContext);
                }
            }
        });
    }

    @Override
    public Class<ElemMatchFilter> getEncoderClass() {
        return ElemMatchFilter.class;
    }
}
