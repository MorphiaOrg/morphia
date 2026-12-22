package dev.morphia.mapping.codec.writer;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.Mapper;

import org.bson.BsonBinary;
import org.bson.BsonDbPointer;
import org.bson.BsonMaxKey;
import org.bson.BsonMinKey;
import org.bson.BsonReader;
import org.bson.BsonRegularExpression;
import org.bson.BsonSymbol;
import org.bson.BsonTimestamp;
import org.bson.BsonUndefined;
import org.bson.BsonWriter;
import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.types.Code;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;

/**
 * Utility to write out to a Document
 *
 * @hidden
 * @morphia.internal
 */
@MorphiaInternal
@SuppressWarnings("unchecked")
public class DocumentWriter implements BsonWriter {
    private final RootState root;
    private final MorphiaConfig config;
    private final boolean query;
    private WriteState state;

    /**
     * Creates a new Writer
     *
     * @param config
     */
    public DocumentWriter(MorphiaConfig config) {
        this(config, null);
    }

    /**
     * Creates a new Writer with a seeded Document
     *
     * @param config
     * @param seed   the seed Document
     */
    public DocumentWriter(MorphiaConfig config, @Nullable Document seed) {
        this(config, seed, false);
    }

    /**
     * Creates a new Writer with a seeded Document
     *
     * @param config
     * @param seed   the seed Document
     * @param query  true if this writer builds a query filter, so clauses on the same field are combined as query clauses
     */
    public DocumentWriter(MorphiaConfig config, @Nullable Document seed, boolean query) {
        this.config = config;
        this.query = query;
        root = new RootState(this, seed);
        state = root;
    }

    /**
     * Encodes a value in to this Writer
     *
     * @param codecRegistry  the registry to use
     * @param value          the value to encode
     * @param encoderContext the context
     * @return this
     */
    public DocumentWriter encode(CodecRegistry codecRegistry, Object value, EncoderContext encoderContext) {
        ((Codec) codecRegistry.get(value.getClass()))
                .encode(this, value, encoderContext);

        return this;
    }

    /**
     * Encodes a value.
     *
     * @param value         the value to encode
     * @param mapper
     * @param codecRegistry
     * @return the encoded Document
     */
    public static Document encode(Object value, Mapper mapper, CodecRegistry codecRegistry) {
        return encode(value, mapper, codecRegistry, EncoderContext.builder().build());
    }

    /**
     * Encodes this writer's structuring using the given codec
     *
     * @param value          the value to encode
     * @param mapper
     * @param codecRegistry
     * @param encoderContext the encoder context
     * @return the encoded Document
     */
    public static Document encode(Object value, Mapper mapper, CodecRegistry codecRegistry, EncoderContext encoderContext) {
        DocumentWriter writer = new DocumentWriter(mapper.getConfig());
        Codec codec = codecRegistry.get(value.getClass());
        codec.encode(writer, value, encoderContext);
        return writer.getDocument();
    }

    /**
     * Marks the value about to be written for the current name as a query filter, so clauses on the same field are combined as query
     * clauses. Other writers don't combine values, so this does nothing for them.
     *
     * @param writer the writer
     */
    public static void filter(BsonWriter writer) {
        if (writer instanceof DocumentWriter documentWriter && documentWriter.state instanceof NameState name) {
            name.filter();
        }
    }

    /**
     * @param writer the writer
     * @return true if the writer is inside a document and expects a name next, rather than a value. Always false for other writers.
     */
    public static boolean inDocument(BsonWriter writer) {
        return writer instanceof DocumentWriter documentWriter && documentWriter.state instanceof DocumentState;
    }

    @Override
    public void flush() {
    }

    /**
     * @return the root, or output, of this writer. usually a Document.
     */
    public Document getDocument() {
        return root.getDocument();
    }

    boolean isQuery() {
        return query;
    }

    /**
     * @return the state
     */
    public WriteState state() {
        return state;
    }

    @Override
    public void writeBinaryData(BsonBinary binary) {
        state.value(binary);
    }

    @Override
    public void writeBinaryData(String name, BsonBinary binary) {
        state.name(name).value(binary);
    }

    @Override
    public void writeBoolean(boolean value) {
        state.value(value);
    }

    @Override
    public void writeBoolean(String name, boolean value) {
        state.name(name).value(value);
    }

    @Override
    public void writeDateTime(long value) {
        // a query is only sent, so it keeps the exact instant: a local time in the hour a clock is set back is ambiguous
        state.value(query ? new Date(value)
                : LocalDateTime.ofInstant(Instant.ofEpochMilli(value), config.dateStorage().getZone()));
    }

    @Override
    public void writeDateTime(String name, long value) {
        state.name(name);
        writeDateTime(value);
    }

    @Override
    public void writeDBPointer(BsonDbPointer value) {
        state.value(value);
    }

    @Override
    public void writeDBPointer(String name, BsonDbPointer value) {
        state.name(name).value(value);
    }

    @Override
    public void writeDouble(double value) {
        state.value(value);
    }

    @Override
    public void writeDouble(String name, double value) {
        state.name(name).value(value);
    }

    @Override
    public void writeEndArray() {
        state.end();
    }

    @Override
    public void writeEndDocument() {
        state.end();
    }

    @Override
    public void writeInt32(int value) {
        state.value(value);
    }

    @Override
    public void writeInt32(String name, int value) {
        state.name(name).value(value);
    }

    @Override
    public void writeInt64(long value) {
        state.value(value);
    }

    @Override
    public void writeInt64(String name, long value) {
        state.name(name).value(value);
    }

    @Override
    public void writeDecimal128(Decimal128 value) {
        state.value(value);
    }

    @Override
    public void writeDecimal128(String name, Decimal128 value) {
        state.name(name).value(value);
    }

    @Override
    public void writeJavaScript(String code) {
        // as a string, a query would compare with strings
        state.value(query ? new Code(code) : code);
    }

    @Override
    public void writeMaxKey(String name) {
        writeName(name);
        writeMaxKey();
    }

    @Override
    public void writeJavaScript(String name, String code) {
        writeName(name);
        writeJavaScript(code);
    }

    @Override
    public void writeMinKey(String name) {
        writeName(name);
        writeMinKey();
    }

    @Override
    public void writeJavaScriptWithScope(String code) {
        state.value(code);
    }

    @Override
    public void writeJavaScriptWithScope(String name, String code) {
        state.name(name).value(code);
    }

    @Override
    public void writeMaxKey() {
        state.value(new BsonMaxKey());
    }

    @Override
    public void writeMinKey() {
        state.value(new BsonMinKey());
    }

    @Override
    public void writeName(String name) {
        state.name(name);
    }

    @Override
    public void writeNull() {
        state.value(null);
    }

    @Override
    public void writeNull(String name) {
        writeName(name);
        state.value(null);
    }

    @Override
    public void writeObjectId(ObjectId objectId) {
        state.value(objectId);
    }

    @Override
    public void writeStartArray(String name) {
        writeName(name);
        writeStartArray();
    }

    @Override
    public void writeObjectId(String name, ObjectId objectId) {
        state.name(name).value(objectId);
    }

    @Override
    public void writeRegularExpression(BsonRegularExpression regularExpression) {
        state.value(regularExpression);
    }

    @Override
    public void writeRegularExpression(String name, BsonRegularExpression regularExpression) {
        state.name(name).value(regularExpression);
    }

    @Override
    public void writeStartArray() {
        state.array();
    }

    @Override
    public void writeStartDocument() {
        state.document();
    }

    @Override
    public void writeSymbol(String name, String value) {
        writeName(name);
        writeSymbol(value);
    }

    @Override
    public void writeStartDocument(String name) {
        state.name(name).document();
    }

    @Override
    public void writeString(String value) {
        state.value(value);
    }

    @Override
    public void writeString(String name, String value) {
        state.name(name).value(value);
    }

    @Override
    public void writeUndefined(String name) {
        writeName(name);
        writeUndefined();
    }

    @Override
    public void pipe(BsonReader reader) {
        throw new UnsupportedOperationException("org.bson.io.TestingDocumentWriter.pipe has not yet been implemented.");
    }

    @Override
    public void writeSymbol(String value) {
        state.value(new BsonSymbol(value));
    }

    @Override
    public void writeTimestamp(BsonTimestamp value) {
        state.value(value);
    }

    @Override
    public void writeTimestamp(String name, BsonTimestamp value) {
        writeName(name);
        state.value(value);
    }

    @Override
    public void writeUndefined() {
        state.value(new BsonUndefined());
    }

    @Override
    public String toString() {
        return root.toString();
    }

    void state(WriteState state) {
        this.state = state;
    }

}
