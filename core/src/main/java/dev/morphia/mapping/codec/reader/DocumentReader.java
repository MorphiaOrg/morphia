package dev.morphia.mapping.codec.reader;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.UUID;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.codec.BsonTypeMap;
import dev.morphia.mapping.codec.Conversions;

import org.bson.BsonBinary;
import org.bson.BsonDbPointer;
import org.bson.BsonInvalidOperationException;
import org.bson.BsonJavaScript;
import org.bson.BsonJavaScriptWithScope;
import org.bson.BsonReader;
import org.bson.BsonReaderMark;
import org.bson.BsonRegularExpression;
import org.bson.BsonSerializationException;
import org.bson.BsonTimestamp;
import org.bson.BsonType;
import org.bson.BsonUndefined;
import org.bson.Document;
import org.bson.types.Binary;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;

import static java.lang.String.format;

/**
 * @hidden
 * @morphia.internal
 */
@MorphiaInternal
public class DocumentReader implements BsonReader {
    private static final BsonTypeMap TYPE_MAP = new BsonTypeMap() {
        private final Map<Class<?>, BsonType> localMap = new HashMap<>();
        {
            localMap.put(BsonBinary.class, BsonType.BINARY);
            localMap.put(BsonJavaScript.class, BsonType.JAVASCRIPT);
            localMap.put(BsonJavaScriptWithScope.class, BsonType.JAVASCRIPT_WITH_SCOPE);
            // never decoded from BSON, but a pre-load callback can put one in the Document
            localMap.put(Instant.class, BsonType.DATE_TIME);
        }

        @Override
        public BsonType get(Class<?> type) {
            BsonType bsonType = super.get(type);
            return bsonType != null ? bsonType : localMap.get(type);
        }
    };
    private final ReaderState start;
    private final Conversions conversions;
    private ReaderState current;

    /**
     * Construct a new instance.
     *
     * @param document    the document to read from
     * @param conversions the Conversions instance to use
     */
    public DocumentReader(Document document, Conversions conversions) {
        current = new DocumentState(this, document);
        start = current;
        this.conversions = conversions;
    }

    /**
     * @return the current state of the reader
     */
    public ReaderState currentState() {
        return current;
    }

    @Override
    public BsonType getCurrentBsonType() {
        return stage().getCurrentBsonType();
    }

    @Override
    public String getCurrentName() {
        return stage().name();
    }

    @Override
    public BsonBinary readBinaryData() {
        verifyBsonType("readBinaryData", BsonType.BINARY);
        Object value = stage().value();
        if (value instanceof UUID) {
            return new BsonBinary((UUID) value);
        } else if (value instanceof Binary) {
            return new BsonBinary(((Binary) value).getType(), ((Binary) value).getData());
        } else {
            return (BsonBinary) value;
        }
    }

    @Override
    public byte peekBinarySubType() {
        BsonReaderMark mark = getMark();
        try {
            Object binary = stage().value();
            if (binary instanceof UUID) {
                return (byte) ((UUID) binary).version();
            } else if (binary instanceof Binary) {
                return ((Binary) binary).getType();
            } else {
                return ((BsonBinary) binary).getType();
            }
        } finally {
            mark.reset();
        }
    }

    @Override
    public int peekBinarySize() {
        BsonReaderMark mark = getMark();
        try {
            Object value = stage().value();
            if (value instanceof UUID) {
                return 16;
            } else if (value instanceof Binary) {
                return ((Binary) value).getData().length;
            } else {
                return ((BsonBinary) value).getData().length;
            }
        } finally {
            mark.reset();
        }
    }

    @Override
    public BsonBinary readBinaryData(String name) {
        verifyName(name);
        return readBinaryData();
    }

    @Override
    public boolean readBoolean() {
        verifyBsonType("readBoolean", BsonType.BOOLEAN);
        return stage().value();
    }

    @Override
    public boolean readBoolean(String name) {
        verifyName(name);
        return readBoolean();
    }

    @Override
    public BsonType readBsonType() {
        return stage().getCurrentBsonType();
    }

    @Override
    public long readDateTime() {
        verifyBsonType("readDateTime", BsonType.DATE_TIME);
        return conversions.convert(stage().value(), long.class);
    }

    @Override
    public long readDateTime(String name) {
        verifyName(name);
        return readDateTime();
    }

    @Override
    public double readDouble() {
        verifyBsonType("readDouble", BsonType.DOUBLE);
        return stage().value();
    }

    @Override
    public double readDouble(String name) {
        verifyName(name);
        return readDouble();
    }

    @Override
    public void readEndArray() {
        stage().endArray();
    }

    @Override
    public void readEndDocument() {
        stage().endDocument();
    }

    @Override
    public int readInt32() {
        verifyBsonType("readInt32", BsonType.INT32);
        return stage().value();
    }

    @Override
    public int readInt32(String name) {
        verifyName(name);
        return readInt32();
    }

    @Override
    public long readInt64() {
        verifyBsonType("readInt64", BsonType.INT64);
        return stage().value();
    }

    @Override
    public long readInt64(String name) {
        verifyName(name);
        return readInt64();
    }

    @Override
    public Decimal128 readDecimal128() {
        verifyBsonType("readDecimal128", BsonType.DECIMAL128);
        return stage().value();
    }

    @Override
    public Decimal128 readDecimal128(String name) {
        verifyName(name);
        return readDecimal128();
    }

    @Override
    public String readJavaScript() {
        verifyBsonType("readJavaScript", BsonType.JAVASCRIPT);
        return stage().<BsonJavaScript> value().getCode();
    }

    @Override
    public String readJavaScript(String name) {
        verifyName(name);
        return readJavaScript();
    }

    @Override
    public String readJavaScriptWithScope() {
        verifyBsonType("readJavaScriptWithScope", BsonType.JAVASCRIPT_WITH_SCOPE);
        return stage().<BsonJavaScriptWithScope> value().getCode();
    }

    @Override
    public String readJavaScriptWithScope(String name) {
        verifyName(name);
        return readJavaScriptWithScope();
    }

    @Override
    public void readMaxKey() {
        verifyBsonType("readMaxKey", BsonType.MAX_KEY);
        stage().skipValue();
    }

    @Override
    public void readMaxKey(String name) {
        verifyName(name);
        readMaxKey();
    }

    @Override
    public void readMinKey() {
        verifyBsonType("readMinKey", BsonType.MIN_KEY);
        stage().skipValue();
    }

    @Override
    public void readMinKey(String name) {
        verifyName(name);
        readMinKey();
    }

    @Override
    public String readName() {
        return stage().name();
    }

    @Override
    public void readName(String name) {
        verifyName(name);
    }

    @Override
    public void readNull() {
        stage().advance();
    }

    @Override
    public void readNull(String name) {
        verifyName(name);
        readNull();
    }

    @Override
    public ObjectId readObjectId() {
        verifyBsonType("readObjectId", BsonType.OBJECT_ID);
        return stage().value();
    }

    @Override
    public ObjectId readObjectId(String name) {
        verifyName(name);
        return readObjectId();
    }

    @Override
    public BsonRegularExpression readRegularExpression() {
        verifyBsonType("readRegularExpression", BsonType.REGULAR_EXPRESSION);
        return stage().value();
    }

    @Override
    public BsonRegularExpression readRegularExpression(String name) {
        verifyName(name);
        return readRegularExpression();
    }

    @Override
    public BsonDbPointer readDBPointer() {
        verifyBsonType("readDBPointer", BsonType.DB_POINTER);
        return stage().value();
    }

    @Override
    public BsonDbPointer readDBPointer(String name) {
        verifyName(name);
        return readDBPointer();
    }

    @Override
    public void readStartArray() {
        stage().startArray();
    }

    @Override
    public void readStartDocument() {
        stage().startDocument();
    }

    @Override
    public String readString() {
        verifyBsonType("readString", BsonType.STRING);
        return stage().value();
    }

    @Override
    public String readString(String name) {
        verifyName(name);
        return readString();
    }

    @Override
    public String readSymbol() {
        verifyBsonType("readSymbol", BsonType.SYMBOL);
        return stage().value();
    }

    @Override
    public String readSymbol(String name) {
        verifyName(name);
        return readSymbol();
    }

    @Override
    public BsonTimestamp readTimestamp() {
        verifyBsonType("readTimestamp", BsonType.TIMESTAMP);
        return stage().value();
    }

    @Override
    public BsonTimestamp readTimestamp(String name) {
        verifyName(name);
        return readTimestamp();
    }

    @Override
    public void readUndefined() {
        verifyBsonType("readUndefined", BsonType.UNDEFINED);
        BsonReaderMark mark = getMark();
        Object value = stage().value();
        if (!(value instanceof BsonUndefined)) {
            mark.reset();
            throw new BsonInvalidOperationException(format(
                    "readUndefined can only be called for a BsonUndefined value, not %s.",
                    value.getClass().getName()));
        }
    }

    @Override
    public void readUndefined(String name) {
        verifyName(name);
        readUndefined();
    }

    @Override
    public void skipName() {
        stage().skipName();
    }

    @Override
    public void skipValue() {
        stage().skipValue();
    }

    @Override
    public BsonReaderMark getMark() {
        return new Mark(this, stage());
    }

    @Override
    public void close() {
    }

    protected void verifyName(String expectedName) {
        String actualName = readName();
        if (!actualName.equals(expectedName)) {
            throw new BsonSerializationException(format("Expected element name to be '%s', not '%s'.",
                    expectedName, actualName));
        }
    }

    /**
     * Rejects a value of another BSON type before reading it, as {@code BsonReader} does, so a caller that marked the
     * reader can still rewind and convert the value.
     */
    private void verifyBsonType(String method, BsonType expected) {
        BsonType actual = getCurrentBsonType();
        if (actual != expected) {
            throw wrongType(method, expected, actual);
        }
    }

    private static BsonInvalidOperationException wrongType(String method, BsonType expected, BsonType actual) {
        return new BsonInvalidOperationException(format(
                "%s can only be called when CurrentBSONType is %s, not when CurrentBSONType is %s.",
                method, expected, actual));
    }

    @Override
    public String toString() {
        StringJoiner joiner = new StringJoiner(", ", DocumentReader.class.getSimpleName() + "[", "]");
        ReaderState location = start;
        while (location != null) {
            if (location == current) {
                joiner.add("<<" + location + ">>");
            } else {
                joiner.add(location.toString());
            }
            location = location.nextState();
        }
        return joiner
                .toString();
    }

    BsonType getBsonType(@Nullable Object o) {
        BsonType bsonType = o == null ? BsonType.NULL : TYPE_MAP.get(o.getClass());
        if (bsonType == null) {
            if (o instanceof List) {
                bsonType = BsonType.ARRAY;
            } else {
                bsonType = BsonType.UNDEFINED;
            }
        }
        return bsonType;
    }

    void reset(ReaderState bookmark) {
        current = bookmark;
    }

    ReaderState stage() {
        return this.current;
    }

    void state(@Nullable ReaderState next) {
        current = next;
    }
}
