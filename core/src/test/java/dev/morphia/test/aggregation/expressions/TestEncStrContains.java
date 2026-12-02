package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.BooleanExpressions.and;
import static dev.morphia.aggregation.expressions.EncryptedStringExpressions.encStrContains;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.query.filters.Filters.expr;

/**
 * {@code $encStrContains} only runs against an encrypted field in a collection with Queryable Encryption enabled, which the test
 * servers don't have, so its scenarios skip running and check only that Morphia renders the documented pipeline.
 */
public class TestEncStrContains extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/encStrContains/matchASubstringOfAnEncryptedField
     */
    @Test
    @DisplayName("Match a Substring of an Encrypted Field")
    public void testMatchASubstringOfAnEncryptedField() {
        testPipeline((aggregation) -> aggregation.pipeline(match(expr(encStrContains("$employeeLastName", "earso")))));
    }

    /**
     * test data: dev/morphia/test/aggregation/expressions/encStrContains/matchSubstringsOfSeveralEncryptedFields
     */
    @Test
    @DisplayName("Match Substrings of Several Encrypted Fields")
    public void testMatchSubstringsOfSeveralEncryptedFields() {
        testPipeline((aggregation) -> aggregation.pipeline(match(expr(and(encStrContains("$employeeLastName", "earso"),
                encStrContains("$employeeFirstName", "John"))))));
    }
}
