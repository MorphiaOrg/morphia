package dev.morphia.test.aggregation.stages;

import java.util.List;

import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;
import dev.morphia.test.models.Book;

import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.AccumulatorExpressions.sum;
import static dev.morphia.aggregation.expressions.Expressions.meta;
import static dev.morphia.aggregation.expressions.MathExpressions.multiply;
import static dev.morphia.aggregation.expressions.MetadataKeyword.SCORE;
import static dev.morphia.aggregation.stages.Limit.limit;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Score.score;
import static dev.morphia.aggregation.stages.ScoreFusion.scoreFusion;
import static dev.morphia.aggregation.stages.ScoreNormalization.MIN_MAX_SCALER;
import static dev.morphia.aggregation.stages.ScoreNormalization.NONE;
import static dev.morphia.aggregation.stages.ScoreNormalization.SIGMOID;
import static dev.morphia.aggregation.stages.VectorSearch.vectorSearch;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.gt;
import static dev.morphia.query.filters.Filters.gte;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The manual's $scoreFusion example needs Atlas Search ($search and $vectorSearch) and a sample dataset, so there is no scenario: these
 * tests check the encoded stage and run it with input pipelines a plain server can score.
 */
public class TestScoreFusion extends TestBase {
    private static final String COLLECTION = "example_test";

    @Test
    public void testEncoding() {
        assertEquals(Document.parse("""
                { $scoreFusion: { input: { pipelines: { byX: [ { $score: { score: '$x' } } ] }, normalization: 'minMaxScaler' } } }"""),
                encode(scoreFusion(MIN_MAX_SCALER).pipeline("byX", score("$x"))));
        assertEquals(Document.parse("""
                { $scoreFusion: {
                    input: {
                        pipelines: {
                            searchOne: [ { $match: { x: { $gte: 1 } } }, { $score: { score: '$x' } }, { $limit: 20 } ],
                            searchTwo: [ { $score: { score: '$y' } } ] },
                        normalization: 'sigmoid' },
                    combination: { method: 'expression', expression: { $sum: [ { $multiply: [ '$$searchOne', 10 ] }, '$$searchTwo' ] } },
                    scoreDetails: true } }"""),
                encode(scoreFusion(SIGMOID)
                        .pipeline("searchOne", match(gte("x", 1)), score("$x"), limit(20))
                        .pipeline("searchTwo", score("$y"))
                        .expression(sum(multiply("$$searchOne", 10), "$$searchTwo"))
                        .scoreDetails(true)));
        assertEquals(Document.parse("""
                { $scoreFusion: {
                    input: { pipelines: { a: [ { $score: { score: '$x' } } ], b: [ { $score: { score: '$y' } } ] }, normalization: 'none' },
                    combination: { weights: { a: 0.6, b: 0.4 } } } }"""),
                encode(scoreFusion(NONE)
                        .pipeline("a", score("$x"))
                        .pipeline("b", score("$y"))
                        .weight("a", 0.6)
                        .weight("b", 0.4)));
    }

    @Test
    public void testScoreFusion() {
        // the manual says 8.3, but 8.2 servers run $scoreFusion
        checkMinServerVersion(ServerVersion.V8_2);
        getDatabase().getCollection(COLLECTION)
                .insertMany(List.of(Document.parse("{ _id: 1, x: 1 }"), Document.parse("{ _id: 2, x: 5 }"),
                        Document.parse("{ _id: 3, x: 3 }")));

        // document 1 isn't in pipeline b, so its b score is 0
        List<Document> results = getDs().aggregate(aggregationOptions().collection(COLLECTION))
                .pipeline(scoreFusion(NONE)
                        .pipeline("a", match(gte("x", 1)), score("$x"))
                        .pipeline("b", match(gt("x", 1)), score(multiply("$x", 2)))
                        .expression(sum(multiply("$$a", 10), "$$b")),
                        project().include("score", meta(SCORE)))
                .toList();

        assertEquals(List.of(Document.parse("{ _id: 2, score: 60.0 }"), Document.parse("{ _id: 3, score: 36.0 }"),
                Document.parse("{ _id: 1, score: 10.0 }")), results);
    }

    @Test
    public void testInputPipelinesUseMappedNames() {
        // Book.title is stored as "name": input pipelines run against the collection's documents, so their filters are mapped
        AggregationImpl<Book> aggregation = (AggregationImpl<Book>) getDs().aggregate(Book.class)
                .pipeline(scoreFusion(NONE)
                        .pipeline("vector", vectorSearch("vector_index", "embedding", 10)
                                .queryVector(0.5, 1.0)
                                .filter(eq("title", "Emma")))
                        .pipeline("titles", match(gte("title", "Dune")), score("$name")));

        Document pipelines = aggregation.pipeline().get(0).get("$scoreFusion", Document.class)
                .get("input", Document.class)
                .get("pipelines", Document.class);
        Document vectorSearch = pipelines.getList("vector", Document.class).get(0).get("$vectorSearch", Document.class);
        assertEquals(new Document("name", "Emma"), vectorSearch.get("filter"));
        assertEquals(Document.parse("{ $match: { name: { $gte: 'Dune' } } }"), pipelines.getList("titles", Document.class).get(0));
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private Document encode(Stage stage) {
        Codec codec = getDs().getCodecRegistry().get(stage.getClass());
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        codec.encode(writer, stage, EncoderContext.builder().build());
        return writer.getDocument();
    }
}
