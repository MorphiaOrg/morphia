package dev.morphia.mapping.codec.updates;

import dev.morphia.MorphiaDatastore;
import dev.morphia.query.filters.ElemMatchFilter;
import dev.morphia.query.filters.Filter;
import dev.morphia.query.updates.PullOperator;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.namedValue;
import static dev.morphia.mapping.codec.CodecHelper.unnamedValue;

public class PullOperatorCodec extends BaseOperatorCodec<PullOperator> {
    public PullOperatorCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public void encode(BsonWriter writer, PullOperator operator, EncoderContext encoderContext) {
        document(writer, () -> {
            document(writer, operator.operator(), () -> {
                Object value = operator.value();
                if (value instanceof Filter[] filters && filters.length == 1 && fieldless(filters[0])) {
                    // A condition such as { $elemMatch: ... } is the whole of the field's value, a document of its own.
                    writer.writeName(operator.field());
                    unnamedValue(writer, datastore, filters[0], encoderContext);
                } else if (value instanceof Filter[] filters) {
                    document(writer, operator.field(), () -> {
                        for (Filter filter : filters) {
                            unnamedValue(writer, datastore, filter, encoderContext);
                        }
                    });
                } else {
                    namedValue(writer, datastore, operator.field(), value, encoderContext);
                }
            });
        });

    }

    private static boolean fieldless(Filter filter) {
        return filter instanceof ElemMatchFilter && (filter.getField() == null || filter.getField().isEmpty());
    }

    @Override
    public Class<PullOperator> getEncoderClass() {
        return PullOperator.class;
    }
}
