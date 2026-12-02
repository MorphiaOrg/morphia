package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.EncryptedStringExpressions.encStrNormalizedEq;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.query.filters.Filters.expr;

/**
 * {@code $encStrNormalizedEq} only runs against an encrypted field in a collection with Queryable Encryption enabled, which the test
 * servers don't have, so its scenarios skip running and check only that Morphia renders the documented pipeline.
 */
public class TestEncStrNormalizedEq extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/encStrNormalizedEq/matchAnEncryptedFieldIgnoringCaseAndDiacritics
     */
    @Test
    @DisplayName("Match an Encrypted Field Ignoring Case and Diacritics")
    public void testMatchAnEncryptedFieldIgnoringCaseAndDiacritics() {
        testPipeline((aggregation) -> aggregation.pipeline(match(expr(encStrNormalizedEq("$employeeLastName", "Béatrice")))));
    }
}
