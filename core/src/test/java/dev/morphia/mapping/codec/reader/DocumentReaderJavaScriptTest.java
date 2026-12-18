package dev.morphia.mapping.codec.reader;

import dev.morphia.mapping.codec.Conversions;

import org.bson.BsonDocument;
import org.bson.BsonInt32;
import org.bson.BsonInvalidOperationException;
import org.bson.BsonJavaScript;
import org.bson.BsonJavaScriptWithScope;
import org.bson.BsonType;
import org.bson.Document;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class DocumentReaderJavaScriptTest {

    @Test
    void readsBsonJavaScript() {
        String firstCode = "function() { return 1; }";
        String secondCode = "function() { return 2; }";
        Document document = new Document("js", new BsonJavaScript(firstCode))
                .append("namedJs", new BsonJavaScript(secondCode));

        DocumentReader reader = new DocumentReader(document, new Conversions(getClass().getClassLoader()));
        reader.readStartDocument();

        assertEquals(BsonType.JAVASCRIPT, reader.readBsonType());
        assertEquals("js", reader.readName());
        assertEquals(BsonType.JAVASCRIPT, reader.getCurrentBsonType());
        assertThrows(BsonInvalidOperationException.class, reader::readJavaScriptWithScope);
        assertEquals(firstCode, reader.readJavaScript());

        assertEquals(BsonType.JAVASCRIPT, reader.readBsonType());
        assertEquals(secondCode, reader.readJavaScript("namedJs"));

        reader.readEndDocument();
    }

    @Test
    void readsBsonJavaScriptWithScope() {
        String firstCode = "function() { return x; }";
        String secondCode = "function() { return y; }";
        Document document = new Document("jsWithScope",
                new BsonJavaScriptWithScope(firstCode, new BsonDocument("x", new BsonInt32(1))))
                .append("namedJsWithScope",
                        new BsonJavaScriptWithScope(secondCode, new BsonDocument("y", new BsonInt32(2))));

        DocumentReader reader = new DocumentReader(document, new Conversions(getClass().getClassLoader()));
        reader.readStartDocument();

        assertEquals(BsonType.JAVASCRIPT_WITH_SCOPE, reader.readBsonType());
        assertEquals("jsWithScope", reader.readName());
        assertEquals(BsonType.JAVASCRIPT_WITH_SCOPE, reader.getCurrentBsonType());
        assertThrows(BsonInvalidOperationException.class, reader::readJavaScript);
        assertEquals(firstCode, reader.readJavaScriptWithScope());

        assertEquals(BsonType.JAVASCRIPT_WITH_SCOPE, reader.readBsonType());
        assertEquals(secondCode, reader.readJavaScriptWithScope("namedJsWithScope"));

        reader.readEndDocument();
    }
}
