package dev.morphia.test.aggregation.stages;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import com.mongodb.client.MongoCollection;

import dev.morphia.aggregation.AggregationException;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.stages.ListSessions.listSessions;
import static java.util.List.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code $listSessions} runs only against the {@code system.sessions} collection of the {@code config} database, not the test
 * database the test datastore is bound to, so each test checks the stage's BSON and then runs that BSON through the driver
 * against {@code config.system.sessions}. A server writes its cached sessions to that collection only every few minutes, so the
 * tests store a session record of their own rather than wait for one.
 */
public class TestListSessions extends TestBase {
    private final UUID sessionId = UUID.randomUUID();

    @BeforeEach
    public void storeSession() throws NoSuchAlgorithmException {
        // Without access control every session belongs to the unauthenticated user, whose uid is the SHA-256 digest of "".
        byte[] uid = MessageDigest.getInstance("SHA-256").digest(new byte[0]);
        sessions().insertOne(new Document("_id", new Document("id", sessionId).append("uid", new Binary(uid)))
                .append("lastUse", new Date()));
    }

    @AfterEach
    public void removeSession() {
        sessions().deleteOne(new Document("_id.id", sessionId));
    }

    @Test
    public void testCurrentUser() {
        assertListed(run(listSessions(), "{ $listSessions: { } }"));
    }

    @Test
    public void testAllUsers() {
        assertListed(run(listSessions().allUsers(true), "{ $listSessions: { allUsers: true } }"));
    }

    @Test
    public void testUsers() {
        List<Document> results = run(listSessions().user("myAppReader", "test").user("myAppWriter", "test"),
                """
                        { $listSessions: { users: [ { user: "myAppReader", db: "test" },
                                                    { user: "myAppWriter", db: "test" } ] } }""");
        // Neither user exists, so no stored session belongs to them.
        assertTrue(results.isEmpty(), results::toString);
    }

    @Test
    public void testConflictingOptions() {
        assertThrows(AggregationException.class, () -> listSessions().allUsers(true).user("myAppReader", "test"));
        assertThrows(AggregationException.class, () -> listSessions().user("myAppReader", "test").allUsers(true));
    }

    private List<Document> run(Stage stage, String expected) {
        List<Document> pipeline = ((AggregationImpl<Document>) getDs().aggregate(aggregationOptions().collection("unused"))
                .pipeline(stage)).pipeline();
        assertEquals(of(Document.parse(expected)), pipeline);
        return sessions().aggregate(pipeline).into(new ArrayList<>());
    }

    private void assertListed(List<Document> results) {
        assertTrue(results.stream().anyMatch(session -> sessionId.equals(session.get("_id", Document.class).get("id"))),
                results::toString);
    }

    private MongoCollection<Document> sessions() {
        return getMongoClient().getDatabase("config").getCollection("system.sessions");
    }
}
