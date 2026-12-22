package dev.morphia.query.filters;

import dev.morphia.Datastore;
import dev.morphia.annotations.internal.MorphiaInternal;

import org.bson.BsonDocument;
import org.bson.BsonDocumentWrapper;
import org.bson.BsonDocumentWriter;
import org.bson.BsonWriter;
import org.bson.codecs.BsonDocumentCodec;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.conversions.Bson;

import static dev.morphia.aggregation.codecs.ExpressionHelper.document;

/**
 * An array filter. It's encoded when the driver asks for the document, as only then is there a codec registry, and so a datastore.
 *
 * @morphia.internal
 * @since 2.4.22
 */
@MorphiaInternal
public class ArrayFilter implements Bson {
    private final Filter filter;

    /**
     * @param filter the filter
     * @morphia.internal
     */
    @MorphiaInternal
    public ArrayFilter(Filter filter) {
        this.filter = filter;
    }

    /**
     * Encodes this array filter
     *
     * @param datastore the datastore
     * @param writer    the writer
     * @param context   the context
     * @morphia.internal
     */
    @MorphiaInternal
    public void encode(Datastore datastore, BsonWriter writer, EncoderContext context) {
        Writer conditions = new Writer();
        document(conditions, () -> filter.encode(datastore, conditions, context));
        new BsonDocumentCodec().encode(writer, conditions.getDocument(), context);
    }

    @Override
    public <T> BsonDocument toBsonDocument(Class<T> documentClass, CodecRegistry codecRegistry) {
        return BsonDocumentWrapper.asBsonDocument(this, codecRegistry);
    }

    @Override
    public String toString() {
        return filter.toString();
    }

    /**
     * Its type tells a filter, however deeply nested, that it's in an array filter. It writes the values as they are, unlike the writer a
     * query uses, but doesn't combine conditions on one field either, so no filter may write a name twice in one document.
     */
    static class Writer extends BsonDocumentWriter {
        Writer() {
            super(new BsonDocument());
        }
    }
}
