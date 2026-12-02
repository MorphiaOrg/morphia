package dev.morphia.test.aggregation.stages;

import java.util.ArrayList;
import java.util.List;

import dev.morphia.aggregation.AggregationException;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.stages.ListLocalSessions.listLocalSessions;
import static java.util.List.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code $listLocalSessions} runs only as the first stage of a database-level aggregation ({@code aggregate: 1}), which
 * Morphia's collection-bound aggregations don't issue, so each test checks the stage's BSON and then runs that BSON through the
 * driver's database-level aggregate.
 */
public class TestListLocalSessions extends TestBase {
    @Test
    public void testCurrentUser() {
        // Without access control the server lists every cached session, and this test's own operations ran in one.
        List<Document> results = run(listLocalSessions(), "{ $listLocalSessions: { } }");
        assertFalse(results.isEmpty());
        results.forEach(session -> assertTrue(session.containsKey("_id"), session::toJson));
    }

    @Test
    public void testAllUsers() {
        // This test's own operations ran in a session, so the server's cache holds at least that one.
        List<Document> results = run(listLocalSessions().allUsers(true), "{ $listLocalSessions: { allUsers: true } }");
        assertFalse(results.isEmpty());
        results.forEach(session -> assertTrue(session.containsKey("lastUse"), session::toJson));
    }

    @Test
    public void testUsers() {
        List<Document> results = run(listLocalSessions().user("myAppReader", "test").user("myAppWriter", "test"),
                """
                        { $listLocalSessions: { users: [ { user: "myAppReader", db: "test" },
                                                         { user: "myAppWriter", db: "test" } ] } }""");
        // Neither user exists, so no cached session belongs to them.
        assertTrue(results.isEmpty(), results::toString);
    }

    @Test
    public void testConflictingOptions() {
        assertThrows(AggregationException.class, () -> listLocalSessions().allUsers(true).user("myAppReader", "test"));
        assertThrows(AggregationException.class, () -> listLocalSessions().user("myAppReader", "test").allUsers(true));
    }

    private List<Document> run(Stage stage, String expected) {
        List<Document> pipeline = ((AggregationImpl<Document>) getDs().aggregate(aggregationOptions().collection("unused"))
                .pipeline(stage)).pipeline();
        assertEquals(of(Document.parse(expected)), pipeline);
        return getDatabase().aggregate(pipeline).into(new ArrayList<>());
    }
}
