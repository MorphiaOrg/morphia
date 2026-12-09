package dev.morphia.test.aggregation.stages;

import java.util.List;

import dev.morphia.aggregation.stages.Stage;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.Expressions.meta;
import static dev.morphia.aggregation.expressions.MathExpressions.multiply;
import static dev.morphia.aggregation.expressions.MetadataKeyword.SCORE;
import static dev.morphia.aggregation.expressions.MetadataKeyword.SCOREDETAILS;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Score.score;
import static dev.morphia.aggregation.stages.ScoreNormalization.MIN_MAX_SCALER;
import static dev.morphia.aggregation.stages.ScoreNormalization.SIGMOID;
import static dev.morphia.aggregation.stages.Sort.sort;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The manual's $score page has no examples, so there is no scenario: these tests check the encoded stage and run it.
 */
public class TestScore extends TestBase {
    private static final String COLLECTION = "example_test";

    @Test
    public void testEncoding() {
        assertEquals(Document.parse("{ $score: { score: '$x' } }"), encode(score("$x")));
        assertEquals(Document.parse("""
                { $score: { score: { $multiply: [ '$x', 2 ] }, scoreDetails: true, normalization: 'minMaxScaler', weight: 0.5 } }"""),
                encode(score(multiply("$x", 2))
                        .normalization(MIN_MAX_SCALER)
                        .weight(0.5)
                        .scoreDetails(true)));
        assertEquals(Document.parse("{ $score: { score: '$x', normalization: 'sigmoid' } }"), encode(score("$x").normalization(SIGMOID)));
        assertEquals(Document.parse("{ $project: { score: { $meta: 'score' }, details: { $meta: 'scoreDetails' } } }"),
                encode(project().include("score", meta(SCORE)).include("details", meta(SCOREDETAILS))));
    }

    @Test
    public void testScore() {
        checkMinServerVersion(ServerVersion.V8_2);
        getDatabase().getCollection(COLLECTION)
                .insertMany(List.of(Document.parse("{ _id: 1, x: 1 }"), Document.parse("{ _id: 2, x: 5 }"),
                        Document.parse("{ _id: 3, x: 3 }")));

        List<Document> results = getDs().aggregate(aggregationOptions().collection(COLLECTION))
                .pipeline(score(multiply("$x", 2)).normalization(MIN_MAX_SCALER).weight(0.5),
                        project().include("score", meta(SCORE)),
                        sort().ascending("_id"))
                .toList();

        assertEquals(List.of(Document.parse("{ _id: 1, score: 0.0 }"), Document.parse("{ _id: 2, score: 0.5 }"),
                Document.parse("{ _id: 3, score: 0.25 }")), results);
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private Document encode(Stage stage) {
        Codec codec = getDs().getCodecRegistry().get(stage.getClass());
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        codec.encode(writer, stage, EncoderContext.builder().build());
        return writer.getDocument();
    }
}
