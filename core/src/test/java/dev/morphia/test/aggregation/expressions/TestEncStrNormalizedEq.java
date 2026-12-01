package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.EncryptedStringExpressions.encStrNormalizedEq;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.query.filters.Filters.expr;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@code $encStrNormalizedEq} only runs against an encrypted field in a collection with Queryable Encryption enabled, which the
 * test servers don't have, so this test checks the pipeline Morphia renders against the documented one and skips running
 * it.
 */
public class TestEncStrNormalizedEq extends TestBase {
    static final String QUERYABLE_ENCRYPTION = "$encStrNormalizedEq needs a Queryable Encryption deployment with an encrypted "
            + "field that has substring queries enabled; the test servers run unencrypted";

    @Test
    @DisplayName("Compare an encrypted field with a normalized string")
    public void testMain() {
        List<Document> pipeline = ((AggregationImpl<Document>) getDs().aggregate(aggregationOptions().collection("employees"))
                .pipeline(match(expr(encStrNormalizedEq("$employeeLastName", "Béatrice")))))
                .pipeline();

        assertEquals(List.of(Document.parse("""
                { $match: { $expr: { $encStrNormalizedEq: { input: '$employeeLastName', string: 'Béatrice' } } } }""")),
                pipeline);
        assumeTrue(false, QUERYABLE_ENCRYPTION);
    }
}
