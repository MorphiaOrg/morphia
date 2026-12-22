package dev.morphia.mapping.codec;

import dev.morphia.Datastore;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.query.filters.ArrayFilter;
import dev.morphia.sofia.Sofia;

import org.bson.BsonReader;
import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;

/**
 * Encodes an array filter
 *
 * @morphia.internal
 * @since 2.4.22
 */
@MorphiaInternal
public class ArrayFilterCodec implements Codec<ArrayFilter> {
    private final Datastore datastore;

    /**
     * Creates a codec
     *
     * @param datastore the datastore
     */
    public ArrayFilterCodec(Datastore datastore) {
        this.datastore = datastore;
    }

    @Override
    public ArrayFilter decode(BsonReader reader, DecoderContext decoderContext) {
        throw new UnsupportedOperationException(Sofia.encodingOnly());
    }

    @Override
    public void encode(BsonWriter writer, ArrayFilter value, EncoderContext encoderContext) {
        value.encode(datastore, writer, encoderContext);
    }

    @Override
    public Class<ArrayFilter> getEncoderClass() {
        return ArrayFilter.class;
    }
}
