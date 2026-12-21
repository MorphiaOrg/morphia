package dev.morphia.aggregation.codecs.stages;

import com.mongodb.lang.Nullable;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.VectorSearch;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.filters.Filter;

import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;

import static dev.morphia.mapping.codec.CodecHelper.array;
import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.mapping.codec.CodecHelper.value;

/**
 * Encodes a $vectorSearch stage
 *
 * @hidden
 * @morphia.internal
 * @since 3.0
 */
@MorphiaInternal
public class VectorSearchCodec extends StageCodec<VectorSearch> {
    public VectorSearchCodec(MorphiaDatastore datastore) {
        super(datastore);
    }

    @Override
    public Class<VectorSearch> getEncoderClass() {
        return VectorSearch.class;
    }

    @Override
    protected void encodeStage(BsonWriter writer, VectorSearch value, EncoderContext encoderContext) {
        document(writer, () -> {
            value(writer, "index", value.index());
            value(writer, "path", value.path());
            double[] vector = value.queryVector();
            if (vector != null) {
                array(writer, "queryVector", () -> {
                    for (double element : vector) {
                        writer.writeDouble(element);
                    }
                });
            }
            value(getCodecRegistry(), writer, "queryVector", value.binaryQueryVector(), encoderContext);
            String text = value.queryText();
            if (text != null) {
                document(writer, "query", () -> value(writer, "text", text));
            }
            value(writer, "model", value.model());
            value(writer, "numCandidates", value.numCandidates());
            writer.writeInt32("limit", value.limit());
            value(writer, "exact", value.exact());
            filters(writer, "filter", value.filters(), encoderContext);
            filters(writer, "parentFilter", value.parentFilters(), encoderContext);
            VectorSearch.NestedScoreMode scoreMode = value.nestedScoreMode();
            if (scoreMode != null) {
                document(writer, "nestedOptions", () -> value(writer, "scoreMode", scoreMode));
            }
            value(writer, "returnStoredSource", value.returnStoredSource());
            String preference = value.searchNodePreference();
            if (preference != null) {
                document(writer, "searchNodePreference", () -> value(writer, "key", preference));
            }
        });
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private void filters(BsonWriter writer, String name, @Nullable Filter[] filters, EncoderContext encoderContext) {
        if (filters != null) {
            writer.writeName(name);
            DocumentWriter.filter(writer);
            document(writer, () -> {
                for (Filter filter : filters) {
                    Codec codec = getCodecRegistry().get(filter.getClass());
                    codec.encode(writer, filter, encoderContext);
                }
            });
        }
    }
}
