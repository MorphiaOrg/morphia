package dev.morphia.mapping.codec.filters;

import dev.morphia.MorphiaDatastore;
import dev.morphia.query.filters.Filter;
import dev.morphia.sofia.Sofia;

import org.bson.BsonReader;
import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;

import static dev.morphia.mapping.codec.CodecHelper.document;

public abstract class BaseFilterCodec<T extends Filter> implements Codec<T> {
    protected MorphiaDatastore datastore;

    public BaseFilterCodec(MorphiaDatastore datastore) {
        this.datastore = datastore;
    }

    @Override
    public final T decode(BsonReader reader, DecoderContext decoderContext) {
        throw new UnsupportedOperationException(Sofia.encodingOnly());
    }

    /**
     * Writes a filter's operator, inside a {@code $not} if the filter is negated
     */
    protected static void operator(BsonWriter writer, Filter filter, Runnable operator) {
        if (filter.isNot()) {
            document(writer, "$not", operator);
        } else {
            operator.run();
        }
    }

}
