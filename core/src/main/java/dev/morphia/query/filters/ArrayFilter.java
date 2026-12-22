package dev.morphia.query.filters;

import dev.morphia.annotations.internal.MorphiaInternal;

import org.bson.BsonDocument;
import org.bson.BsonDocumentWrapper;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.conversions.Bson;

/**
 * An array filter. It's encoded when the driver asks for the document, as only then is there a codec registry.
 *
 * @morphia.internal
 * @hidden
 * @since 2.4.22
 */
@MorphiaInternal
public class ArrayFilter implements Bson {
    private final Filter filter;

    /**
     * @param filter the filter
     * @morphia.internal
     * @hidden
     */
    @MorphiaInternal
    public ArrayFilter(Filter filter) {
        this.filter = filter;
    }

    /**
     * @return the filter
     * @morphia.internal
     * @hidden
     */
    @MorphiaInternal
    public Filter filter() {
        return filter;
    }

    @Override
    public <T> BsonDocument toBsonDocument(Class<T> documentClass, CodecRegistry codecRegistry) {
        return BsonDocumentWrapper.asBsonDocument(this, codecRegistry);
    }

    @Override
    public String toString() {
        return filter.toString();
    }
}
