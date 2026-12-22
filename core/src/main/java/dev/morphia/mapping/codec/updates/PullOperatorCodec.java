package dev.morphia.mapping.codec.updates;

import dev.morphia.MorphiaDatastore;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.filters.Filter;
import dev.morphia.query.updates.PullOperator;

import org.bson.BsonValue;
import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.array;
import static dev.morphia.mapping.codec.CodecHelper.bsonValue;
import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.encoded;
import static dev.morphia.mapping.codec.CodecHelper.unnamedValue;

public class PullOperatorCodec extends BaseOperatorCodec<PullOperator> {
    public PullOperatorCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public void encode(BsonWriter writer, PullOperator operator, EncoderContext encoderContext) {
        Object value = operator.value();
        if (value instanceof Filter[] filters) {
            document(writer, () -> {
                document(writer, operator.operator(), () -> {
                    writer.writeName(operator.field());
                    DocumentWriter.filter(writer);
                    document(writer, () -> {
                        for (Filter filter : filters) {
                            unnamedValue(writer, datastore, filter, encoderContext);
                        }
                    });
                });
            });
            return;
        }
        BsonValue bson = encoded(datastore, value, encoderContext);
        // $pull runs a bare document as a condition, and its $eq looks inside nested arrays, so only $pullAll removes just the
        // elements equal to a document: #4900
        boolean literal = bson.isDocument();
        document(writer, () -> {
            document(writer, literal ? "$pullAll" : operator.operator(), () -> {
                writer.writeName(operator.field());
                if (literal) {
                    array(writer, () -> bsonValue(writer, bson, encoderContext));
                } else {
                    bsonValue(writer, bson, encoderContext);
                }
            });
        });
    }

    @Override
    public Class<PullOperator> getEncoderClass() {
        return PullOperator.class;
    }
}
