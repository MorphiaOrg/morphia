package dev.morphia.query.filters;

import java.util.List;

import dev.morphia.annotations.internal.MorphiaInternal;

import org.bson.BsonDocument;
import org.bson.BsonDocumentWrapper;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.conversions.Bson;

/**
 * The conditions of one array filter. They're encoded when the driver asks for the document, as only then is there a codec registry.
 *
 * @hidden
 * @morphia.internal
 */
@MorphiaInternal
public class ArrayFilter extends LogicalFilter implements Bson {
    /**
     * @param conditions the conditions
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public ArrayFilter(List<Filter> conditions) {
        super("$and", conditions.toArray(new Filter[0]));
    }

    @Override
    public <T> BsonDocument toBsonDocument(Class<T> documentClass, CodecRegistry codecRegistry) {
        return BsonDocumentWrapper.asBsonDocument(this, codecRegistry);
    }
}
