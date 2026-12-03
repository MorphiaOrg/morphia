package dev.morphia.test.query.updates;

import dev.morphia.UpdateOptions;
import dev.morphia.aggregation.stages.Set;
import dev.morphia.query.updates.CurrentDateOperator.TypeSpecification;
import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.Expressions.document;
import static dev.morphia.aggregation.expressions.SystemVariables.CLUSTER_TIME;
import static dev.morphia.aggregation.expressions.SystemVariables.NOW;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.updates.UpdateOperators.currentDate;
import static dev.morphia.query.updates.UpdateOperators.set;

public class TestCurrentDate extends TemplatedTestBase {

    /**
     * test data: dev/morphia/test/query/updates/currentDate/currentDateUpdateOperator
     */
    @Test
    @DisplayName("main")
    public void testCurrentDateUpdateOperator() {
        testUpdate((query) -> query.filter(eq("_id", 1)),
                currentDate("lastModified"), currentDate("cancellation.date").type(TypeSpecification.TIMESTAMP),
                set("cancellation.reason", "user request"), set("status", "D"));
    }

    /**
     * test data: dev/morphia/test/query/updates/currentDate/aggregationAlternativeToCurrentDate
     */
    @Test
    @DisplayName("Aggregation Alternative to $currentDate")
    public void testAggregationAlternativeToCurrentDate() {
        // $$CLUSTER_TIME is only available on a replica set or a sharded cluster.
        checkForReplicaSet();
        testUpdate((query) -> query.filter(eq("_id", 1)), new UpdateOptions(),
                Set.set().field("lastModified", NOW)
                        .field("cancellation", document().field("date", CLUSTER_TIME).field("reason", "user request"))
                        .field("status", "D"));
    }
}
