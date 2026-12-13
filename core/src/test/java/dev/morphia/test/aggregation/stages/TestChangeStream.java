package dev.morphia.test.aggregation.stages;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Iterator;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.changestream.FullDocument;
import com.mongodb.client.model.changestream.FullDocumentBeforeChange;

import dev.morphia.aggregation.stages.ChangeStream;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.MorphiaCursor;
import dev.morphia.test.aggregation.AggregationTest;

import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.stages.ChangeStream.changeStream;
import static java.lang.String.format;
import static java.time.LocalDateTime.now;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TestChangeStream extends AggregationTest {
    @Test
    @SuppressWarnings("unchecked")
    public void testChangeStream() {
        checkForReplicaSet();

        String collName = "aggtest";
        Iterator<Document> input = loadJson(format("%s/%s/data.json", prefix(), "changeStream")).iterator();
        MongoCollection<Document> collection = getDatabase().getCollection(collName);

        try (MorphiaCursor<Document> cursor = getDs().aggregate(collName)
                .changeStream(changeStream())
                .execute(Document.class)) {
            while (input.hasNext()) {
                Document inserted = input.next();
                collection.insertOne(inserted);
                Document next = cursor.next();
                assertDocumentEquals(next.get("fullDocument"), inserted);
            }
        }
    }

    @Test
    public void testChangeStreamOptions() {
        LocalDateTime startAtOperationTime = now();
        ChangeStream changeStream = changeStream().allChangesForCluster(true)
                .fullDocument(FullDocument.REQUIRED)
                .fullDocumentBeforeChange(FullDocumentBeforeChange.REQUIRED)
                .resumeAfter(new Document("resume", "after"))
                .startAfter(new Document("start", "after"))
                .startAtOperationTime(startAtOperationTime);

        Codec<ChangeStream> codec = getDs().getCodecRegistry().get(ChangeStream.class);

        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        codec.encode(writer, changeStream, EncoderContext.builder().build());
        Document document = writer.getDocument().get("$changeStream", Document.class);
        assertTrue(document.getBoolean("allChangesForCluster"));
        assertEquals(FullDocument.REQUIRED.getValue(), document.getString("fullDocument"));
        assertEquals(FullDocumentBeforeChange.REQUIRED.getValue(), document.getString("fullDocumentBeforeChange"));
        assertEquals(new Document("resume", "after"), document.get("resumeAfter", Document.class));
        assertEquals(new Document("start", "after"), document.get("startAfter", Document.class));
        assertEquals(startAtOperationTime.truncatedTo(ChronoUnit.MILLIS), document.get("startAtOperationTime", LocalDateTime.class));
    }
}
