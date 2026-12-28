package dev.morphia.test.mapping.codec;

import java.util.function.Consumer;

import dev.morphia.mapping.codec.Conversions;
import dev.morphia.mapping.codec.reader.DocumentReader;
import dev.morphia.mapping.codec.reader.NameState;
import dev.morphia.mapping.codec.reader.ValueState;

import org.bson.BsonInvalidOperationException;
import org.bson.BsonReader;
import org.bson.BsonType;
import org.bson.BsonUndefined;
import org.bson.Document;
import org.bson.types.MaxKey;
import org.bson.types.MinKey;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentReaderTerminalTest {

    @Test
    void advancesAfterMinKey() {
        assertTerminalValue(new MinKey(), BsonType.MIN_KEY, BsonReader::readMinKey);
    }

    @Test
    void advancesAfterMaxKey() {
        assertTerminalValue(new MaxKey(), BsonType.MAX_KEY, BsonReader::readMaxKey);
    }

    @Test
    void advancesAfterUndefined() {
        assertTerminalValue(new BsonUndefined(), BsonType.UNDEFINED, BsonReader::readUndefined);
    }

    @Test
    void rejectsWrongTypeWithoutConsumingTheValue() {
        assertWrongType(BsonReader::readMinKey);
        assertWrongType(BsonReader::readMaxKey);
        assertWrongType(BsonReader::readUndefined);
    }

    @Test
    void rejectsUnmappedValueWithoutConsumingIt() {
        DocumentReader reader = reader(new Document("value", UnmappedValue.SAMPLE)
                .append("next", "done"));

        reader.readStartDocument();
        assertEquals("value", reader.readName());
        assertEquals(BsonType.UNDEFINED, reader.getCurrentBsonType());

        BsonInvalidOperationException error = assertThrows(BsonInvalidOperationException.class, reader::readUndefined);

        assertTrue(error.getMessage().contains(UnmappedValue.class.getName()));
        assertInstanceOf(ValueState.class, reader.currentState());
        assertEquals(BsonType.UNDEFINED, reader.getCurrentBsonType());
        reader.skipValue();
        assertEquals("next", reader.readName());
        assertEquals("done", reader.readString());
        reader.readEndDocument();
    }

    @Test
    void rejectsTerminalReadsBeforeReadingName() {
        assertReadBeforeName(new MinKey(), BsonReader::readMinKey);
        assertReadBeforeName(new MaxKey(), BsonReader::readMaxKey);
        assertReadBeforeName(new BsonUndefined(), BsonReader::readUndefined);
    }

    private static void assertTerminalValue(Object value, BsonType type, Consumer<BsonReader> readValue) {
        DocumentReader reader = reader(new Document("terminal", value).append("next", "done"));

        reader.readStartDocument();
        assertEquals(type, reader.getCurrentBsonType());
        assertEquals("terminal", reader.readName());

        readValue.accept(reader);

        assertEquals("next", reader.readName());
        assertEquals("done", reader.readString());
        reader.readEndDocument();
    }

    private static void assertWrongType(Consumer<BsonReader> readValue) {
        DocumentReader reader = reader(new Document("value", "text"));

        reader.readStartDocument();
        assertEquals("value", reader.readName());

        assertThrows(BsonInvalidOperationException.class, () -> readValue.accept(reader));

        assertEquals(BsonType.STRING, reader.getCurrentBsonType());
        assertEquals("text", reader.readString());
        reader.readEndDocument();
    }

    private static void assertReadBeforeName(Object value, Consumer<BsonReader> readValue) {
        DocumentReader reader = reader(new Document("terminal", value));

        reader.readStartDocument();
        assertInstanceOf(NameState.class, reader.currentState());
        assertThrows(IllegalStateException.class, () -> readValue.accept(reader));
        assertEquals("terminal", reader.readName());
        readValue.accept(reader);
        reader.readEndDocument();
    }

    private static DocumentReader reader(Document document) {
        return new DocumentReader(document, new Conversions(Thread.currentThread().getContextClassLoader()));
    }

    private enum UnmappedValue {
        SAMPLE
    }
}
