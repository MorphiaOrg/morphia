package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.aggregation.expressions.impls.TrimExpression;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.StringExpressions.concat;
import static dev.morphia.aggregation.expressions.StringExpressions.ltrim;
import static dev.morphia.aggregation.expressions.StringExpressions.rtrim;
import static dev.morphia.aggregation.expressions.StringExpressions.trim;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Sort.sort;
import static org.bson.Document.parse;

/**
 * {@link TrimExpression#chars(Object)} with the characters given as a string and as an expression. The server accepts
 * any expression that resolves to a string for {@code chars}, as 2.x's {@code chars(Expression)} allowed.
 */
public class TestTrimChars extends TestBase {
    @BeforeEach
    public void seed() {
        getDatabase().getCollection("padded").insertMany(List.of(
                parse("{ _id: 1, value: '-*-word-*-', left: '-', right: '*' }"),
                parse("{ _id: 2, value: '**xx**', left: '*', right: '' }")));
    }

    @Test
    public void charsFromAnExpression() {
        List<Document> actual = getDs().aggregate(aggregationOptions().collection("padded"))
                .pipeline(sort().ascending("_id"),
                        project().suppressId()
                                .include("trimmed", trim("$value").chars(concat("$left", "$right")))
                                .include("left", ltrim("$value").chars(concat("$left", "$right")))
                                .include("right", rtrim("$value").chars(concat("$left", "$right"))))
                .toList();

        assertDocumentListEquals(List.of(
                parse("{ trimmed: 'word', left: 'word-*-', right: '-*-word' }"),
                parse("{ trimmed: 'xx', left: 'xx**', right: '**xx' }")), actual);
    }

    @Test
    public void charsFromAString() {
        List<Document> actual = getDs().aggregate(aggregationOptions().collection("padded"))
                .pipeline(sort().ascending("_id"),
                        project().suppressId().include("trimmed", trim("$value").chars("-*")))
                .toList();

        assertDocumentListEquals(List.of(
                parse("{ trimmed: 'word' }"),
                parse("{ trimmed: 'xx' }")), actual);
    }
}
