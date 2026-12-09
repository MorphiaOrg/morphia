package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.WindowExpressions.minMaxScaler;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.query.Sort.ascending;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The manual's example for {@code $minMaxScaler} has no scenario (the audit's reader can't read the page yet), so this
 * test runs it by hand: it checks the BSON Morphia emits, then the results the page prints, on a server that has the
 * operator.
 */
public class TestMinMaxScaler extends TestBase {
    @Test
    public void testScaleToDefaultAndCustomRanges() {
        getDatabase().getCollection("example").insertMany(List.of(
                new Document("_id", 1).append("a", 1),
                new Document("_id", 2).append("a", 5),
                new Document("_id", 3).append("a", 13),
                new Document("_id", 4).append("a", 21)));
        Aggregation<Document> aggregation = getDs().aggregate(aggregationOptions().collection("example"))
                .pipeline(setWindowFields()
                        .sortBy(ascending("a"))
                        .output(output("scaled").operator(minMaxScaler("$a")),
                                output("scaledTo100").operator(minMaxScaler("$a", 0, 100))),
                        project().suppressId().include("a").include("scaled").include("scaledTo100"));

        // The manual writes the default range as { $minMaxScaler: "$a" }, but the server rejects that shorthand, so
        // Morphia always writes the document form.
        Document output = ((AggregationImpl<Document>) aggregation).pipeline().get(0)
                .get("$setWindowFields", Document.class).get("output", Document.class);
        assertEquals(Document.parse("{ $minMaxScaler: { input: '$a' } }"), output.get("scaled"));
        assertEquals(Document.parse("{ $minMaxScaler: { input: '$a', min: 0, max: 100 } }"), output.get("scaledTo100"));

        checkMinServerVersion(ServerVersion.V8_2);
        assertDocumentListEquals(List.of(
                Document.parse("{ a: 1, scaled: 0, scaledTo100: 0 }"),
                Document.parse("{ a: 5, scaled: 0.2, scaledTo100: 20 }"),
                Document.parse("{ a: 13, scaled: 0.6, scaledTo100: 60 }"),
                Document.parse("{ a: 21, scaled: 1, scaledTo100: 100 }")), aggregation.toList(), false);
    }

    @Test
    public void testScaleOverABoundedWindow() {
        getDatabase().getCollection("example").insertMany(List.of(
                new Document("_id", 1).append("a", 1),
                new Document("_id", 2).append("a", 5),
                new Document("_id", 3).append("a", 13)));
        Aggregation<Document> aggregation = getDs().aggregate(aggregationOptions().collection("example"))
                .pipeline(setWindowFields()
                        .sortBy(ascending("a"))
                        .output(output("scaled").operator(minMaxScaler("$a")).window().documents(-1, 0)),
                        project().suppressId().include("a").include("scaled"));

        Document scaled = ((AggregationImpl<Document>) aggregation).pipeline().get(0)
                .get("$setWindowFields", Document.class).get("output", Document.class).get("scaled", Document.class);
        assertEquals(Document.parse("{ $minMaxScaler: { input: '$a' }, window: { documents: [ -1, 0 ] } }"), scaled);

        checkMinServerVersion(ServerVersion.V8_2);
        // Each document is scaled against itself and the one before it.
        assertDocumentListEquals(List.of(
                Document.parse("{ a: 1, scaled: 0 }"),
                Document.parse("{ a: 5, scaled: 1 }"),
                Document.parse("{ a: 13, scaled: 1 }")), aggregation.toList(), false);
    }
}
