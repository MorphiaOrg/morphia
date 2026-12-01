package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.EncryptedStringExpressions.encStrEndsWith;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.query.filters.Filters.expr;

/**
 * {@code $encStrEndsWith} only runs against an encrypted field in a collection with Queryable Encryption enabled, which the test
 * servers don't have, so its scenarios skip running and check only that Morphia renders the documented pipeline.
 */
public class TestEncStrEndsWith extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/encStrEndsWith/matchTheEndOfAnEncryptedField
     */
    @Test
    @DisplayName("Match the End of an Encrypted Field")
    public void testMatchTheEndOfAnEncryptedField() {
        testPipeline((aggregation) -> aggregation.pipeline(match(expr(encStrEndsWith("$employeeFirstName", "son")))));
    }
}
