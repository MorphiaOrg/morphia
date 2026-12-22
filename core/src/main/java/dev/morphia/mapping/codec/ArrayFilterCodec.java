package dev.morphia.mapping.codec;

import dev.morphia.Datastore;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.codec.writer.ArrayFilterWriter;
import dev.morphia.query.filters.ArrayFilter;
import dev.morphia.sofia.Sofia;

import org.bson.BsonReader;
import org.bson.BsonWriter;
import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;

import static dev.morphia.aggregation.codecs.ExpressionHelper.document;

/**
 * Encodes an array filter as its filter is encoded in a query
 *
 * @morphia.internal
 * @hidden
 * @since 2.4.22
 */
@MorphiaInternal
public class ArrayFilterCodec implements Codec<ArrayFilter> {
    private final Datastore datastore;

    /**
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
        ArrayFilterWriter filter = new ArrayFilterWriter(datastore.getMapper().getConfig());
        document(filter, () -> value.filter().encode(datastore, filter, encoderContext));
        datastore.getCodecRegistry().get(Document.class).encode(writer, filter.getDocument(), encoderContext);
    }

    @Override
    public Class<ArrayFilter> getEncoderClass() {
        return ArrayFilter.class;
    }
}
