package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.BooleanExpressions.and;
import static dev.morphia.aggregation.expressions.EncryptedStringExpressions.encStrContains;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.query.filters.Filters.expr;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@code $encStrContains} only runs against an encrypted field in a collection with Queryable Encryption enabled, which the
 * test servers don't have, so these tests check the pipeline Morphia renders against the documented one and skip running
 * it.
 */
public class TestEncStrContains extends TestBase {
    static final String QUERYABLE_ENCRYPTION = "$encStrContains needs a Queryable Encryption deployment with an encrypted "
            + "field that has substring queries enabled; the test servers run unencrypted";

    @Test
    @DisplayName("Search an encrypted field for a substring")
    public void testMain() {
        List<Document> pipeline = ((AggregationImpl<Document>) getDs().aggregate(aggregationOptions().collection("employees"))
                .pipeline(match(expr(encStrContains("$employeeLastName", "earso")))))
                .pipeline();

        assertEquals(List.of(Document.parse("""
                { $match: { $expr: { $encStrContains: { input: '$employeeLastName', substring: 'earso' } } } }""")),
                pipeline);
        assumeTrue(false, QUERYABLE_ENCRYPTION);
    }

    @Test
    @DisplayName("Search several encrypted fields for substrings")
    public void testSeveralFields() {
        List<Document> pipeline = ((AggregationImpl<Document>) getDs().aggregate(aggregationOptions().collection("employees"))
                .pipeline(match(expr(and(
                        encStrContains("$employeeLastName", "earso"),
                        encStrContains("$employeeFirstName", "John"))))))
                .pipeline();

        assertEquals(List.of(Document.parse("""
                { $match: { $expr: { $and: [
                    { $encStrContains: { input: '$employeeLastName', substring: 'earso' } },
                    { $encStrContains: { input: '$employeeFirstName', substring: 'John' } } ] } } }""")),
                pipeline);
        assumeTrue(false, QUERYABLE_ENCRYPTION);
    }
}
