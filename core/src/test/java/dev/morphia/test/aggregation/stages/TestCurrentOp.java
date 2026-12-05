package dev.morphia.test.aggregation.stages;

import java.util.List;

import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.stages.CurrentOp.currentOp;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.query.filters.Filters.eq;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The manual's {@code $currentOp} examples run on {@code db.getSiblingDB("admin").aggregate()}, a database-level
 * aggregate the audits can't turn into a scenario, and report the server's in-progress operations, which no seeded data
 * decides. This test checks that Morphia writes the page's "Inactive Sessions" pipeline.
 */
public class TestCurrentOp extends TestBase {
    @Test
    @DisplayName("Inactive Sessions")
    public void testInactiveSessions() {
        var aggregation = (AggregationImpl<Document>) getDs().aggregate(aggregationOptions().collection("unused"))
                .pipeline(currentOp().allUsers(true).idleSessions(true),
                        match(eq("type", "idleSession")));

        assertEquals(List.of(
                Document.parse("{ $currentOp : { allUsers: true, idleSessions: true } }"),
                Document.parse("{ $match : { type: 'idleSession' } }")),
                aggregation.pipeline());
    }
}
