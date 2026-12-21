package dev.morphia.mapping.codec.updates;

import java.util.HashSet;
import java.util.Set;

import dev.morphia.MorphiaDatastore;
import dev.morphia.internal.PathTarget;
import dev.morphia.query.ValidationException;
import dev.morphia.query.updates.SetOnInsertOperator;
import dev.morphia.sofia.Sofia;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.namedValue;
import static dev.morphia.mapping.codec.CodecHelper.value;

public class SetOnInsertOperatorCodec extends BaseOperatorCodec<SetOnInsertOperator> {
    public SetOnInsertOperatorCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public void encode(BsonWriter writer, SetOnInsertOperator operator, EncoderContext encoderContext) {
        document(writer, () -> {
            document(writer, operator.operator(), () -> {
                var model = operator.model();
                var mapper = datastore.getMapper();
                Set<String> paths = new HashSet<>();
                operator.insertValues().forEach((key, value) -> {
                    PathTarget keyTarget = new PathTarget(mapper, model, key, operator.validate());
                    String path = keyTarget.translatedPath();
                    if (!paths.add(path)) {
                        throw new ValidationException(Sofia.repeatedUpdateOperator(operator.operator(), path));
                    }
                    namedValue(writer, datastore, path, value, encoderContext);
                });
            });
        });
    }

    @Override
    public Class<SetOnInsertOperator> getEncoderClass() {
        return SetOnInsertOperator.class;
    }
}
