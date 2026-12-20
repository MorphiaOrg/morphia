package dev.morphia.mapping.codec.reader;

import java.util.Date;
import java.util.List;

import dev.morphia.mapping.codec.Conversions;

import org.bson.BsonInvalidOperationException;
import org.bson.BsonReaderMark;
import org.bson.BsonType;
import org.bson.Document;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DocumentReaderDateTimeTest {

    @Test
    void readsValidDates() {
        long epoch = 0L;
        long positive = 1_700_000_000_000L;
        long negative = -86_400_000L;
        long named = 1_709_214_330_123L;

        Document document = new Document("epoch", new Date(epoch))
                .append("positive", new Date(positive))
                .append("negative", new Date(negative))
                .append("namedDate", new Date(named));

        DocumentReader reader = new DocumentReader(document, new Conversions(getClass().getClassLoader()));
        reader.readStartDocument();

        assertEquals(BsonType.DATE_TIME, reader.readBsonType());
        assertEquals("epoch", reader.readName());
        assertEquals(BsonType.DATE_TIME, reader.getCurrentBsonType());
        assertEquals(epoch, reader.readDateTime());

        assertEquals(BsonType.DATE_TIME, reader.readBsonType());
        assertEquals("positive", reader.readName());
        assertEquals(positive, reader.readDateTime());

        assertEquals(BsonType.DATE_TIME, reader.readBsonType());
        assertEquals("negative", reader.readName());
        assertEquals(negative, reader.readDateTime());

        assertEquals(BsonType.DATE_TIME, reader.readBsonType());
        assertEquals(named, reader.readDateTime("namedDate"));

        reader.readEndDocument();
    }

    @Test
    void rejectsWrongTypesWithoutAdvancing() {
        Document document = new Document("bool", true)
                .append("intVal", 42)
                .append("longVal", 1_700_000_000_000L)
                .append("invalidString", "not-a-date")
                .append("numericString", "1700000000000")
                .append("doc", new Document("a", 1))
                .append("array", List.of(1, 2))
                .append("nullVal", null);

        DocumentReader reader = new DocumentReader(document, new Conversions(getClass().getClassLoader()));
        reader.readStartDocument();

        assertEquals(BsonType.BOOLEAN, reader.readBsonType());
        assertEquals("bool", reader.readName());
        assertWrongType(reader, BsonType.BOOLEAN);
        assertEquals(BsonType.BOOLEAN, reader.getCurrentBsonType());
        assertTrue(reader.readBoolean());

        assertEquals(BsonType.INT32, reader.readBsonType());
        assertEquals("intVal", reader.readName());
        assertWrongType(reader, BsonType.INT32);
        assertEquals(BsonType.INT32, reader.getCurrentBsonType());
        assertEquals(42, reader.readInt32());

        assertEquals(BsonType.INT64, reader.readBsonType());
        assertEquals("longVal", reader.readName());
        assertWrongType(reader, BsonType.INT64);
        assertEquals(BsonType.INT64, reader.getCurrentBsonType());
        assertEquals(1_700_000_000_000L, reader.readInt64());

        assertEquals(BsonType.STRING, reader.readBsonType());
        assertEquals("invalidString", reader.readName());
        assertWrongType(reader, BsonType.STRING);
        assertEquals(BsonType.STRING, reader.getCurrentBsonType());
        assertEquals("not-a-date", reader.readString());

        assertEquals(BsonType.STRING, reader.readBsonType());
        assertEquals("numericString", reader.readName());
        assertWrongType(reader, BsonType.STRING);
        assertEquals(BsonType.STRING, reader.getCurrentBsonType());
        assertEquals("1700000000000", reader.readString());

        assertEquals(BsonType.DOCUMENT, reader.readBsonType());
        assertEquals("doc", reader.readName());
        assertWrongType(reader, BsonType.DOCUMENT);
        assertEquals(BsonType.DOCUMENT, reader.getCurrentBsonType());
        reader.skipValue();

        assertEquals(BsonType.ARRAY, reader.readBsonType());
        assertEquals("array", reader.readName());
        assertWrongType(reader, BsonType.ARRAY);
        assertEquals(BsonType.ARRAY, reader.getCurrentBsonType());
        reader.skipValue();

        assertEquals(BsonType.NULL, reader.readBsonType());
        assertEquals("nullVal", reader.readName());
        assertWrongType(reader, BsonType.NULL);
        assertEquals(BsonType.NULL, reader.getCurrentBsonType());
        reader.readNull();

        reader.readEndDocument();
    }

    @Test
    void rewindsMarkedReaderAfterWrongTypeDateTimeRead() {
        Document document = new Document("bool", false)
                .append("intVal", 7)
                .append("longVal", 1_700_000_000_000L)
                .append("invalidString", "nope")
                .append("numericString", "1700000000000");

        DocumentReader reader = new DocumentReader(document, new Conversions(getClass().getClassLoader()));
        reader.readStartDocument();

        reader.readBsonType();
        assertEquals("bool", reader.readName());
        BsonReaderMark mark = reader.getMark();
        assertWrongType(reader, BsonType.BOOLEAN);
        mark.reset();
        assertEquals(false, reader.readBoolean());

        reader.readBsonType();
        assertEquals("intVal", reader.readName());
        mark = reader.getMark();
        assertWrongType(reader, BsonType.INT32);
        mark.reset();
        assertEquals(7, reader.readInt32());

        reader.readBsonType();
        assertEquals("longVal", reader.readName());
        mark = reader.getMark();
        assertWrongType(reader, BsonType.INT64);
        mark.reset();
        assertEquals(1_700_000_000_000L, reader.readInt64());

        reader.readBsonType();
        assertEquals("invalidString", reader.readName());
        mark = reader.getMark();
        assertWrongType(reader, BsonType.STRING);
        mark.reset();
        assertEquals("nope", reader.readString());

        reader.readBsonType();
        assertEquals("numericString", reader.readName());
        mark = reader.getMark();
        assertWrongType(reader, BsonType.STRING);
        mark.reset();
        assertEquals("1700000000000", reader.readString());

        reader.readEndDocument();
    }

    private static void assertWrongType(DocumentReader reader, BsonType actual) {
        BsonInvalidOperationException e = assertThrows(BsonInvalidOperationException.class, reader::readDateTime);
        assertEquals(
                "readDateTime can only be called when CurrentBSONType is DATE_TIME, not when CurrentBSONType is " + actual + ".",
                e.getMessage());
    }
}
