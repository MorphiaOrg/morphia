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
import static dev.morphia.aggregation.stages.Limit.limit;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.RankFusion.rankFusion;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.aggregation.stages.VectorSearch.vectorSearch;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.gt;
import static dev.morphia.query.filters.Filters.gte;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The manual's $rankFusion example needs Atlas Search ($search and $vectorSearch) and a sample dataset, so there is no scenario:
 * {@link dev.morphia.test.atlas.TestAtlasRankFusion} runs the example's shape against Atlas Local, and these tests check the encoded
 * stage and run it with input pipelines a plain server can rank.
 */
public class TestRankFusion extends TestBase {
    private static final String COLLECTION = "example_test";

    @Test
    public void testEncoding() {
        assertEquals(Document.parse("{ $rankFusion: { input: { pipelines: { byX: [ { $sort: { x: 1 } } ] } } } }"),
                encode(rankFusion().pipeline("byX", sort().ascending("x"))));
        assertEquals(Document.parse("""
                { $rankFusion: {
                    input: { pipelines: {
                        ascending: [ { $sort: { x: 1 } } ],
                        descending: [ { $match: { x: { $gt: 1 } } }, { $sort: { x: -1 } }, { $limit: 20 } ] } },
                    combination: { weights: { ascending: 0.6, descending: 0.4 } },
                    scoreDetails: true } }"""),
                encode(rankFusion()
                        .pipeline("ascending", sort().ascending("x"))
                        .pipeline("descending", match(gt("x", 1)), sort().descending("x"), limit(20))
                        .weight("ascending", 0.6)
                        .weight("descending", 0.4)
                        .scoreDetails(true)));
    }

    @Test
    public void testRankFusion() {
        // the manual says 8.0, but 8.0 community servers refuse $rankFusion without a feature flag
        checkMinServerVersion(ServerVersion.V8_1);
        getDatabase().getCollection(COLLECTION)
                .insertMany(List.of(Document.parse("{ _id: 1, x: 1 }"), Document.parse("{ _id: 2, x: 5 }"),
                        Document.parse("{ _id: 3, x: 3 }")));

        // ascending ranks 1, 3, 2 and descending ranks 2, 3: with weights 2 and 1, document 3 has the highest fused score
        List<Object> ids = getDs().aggregate(aggregationOptions().collection(COLLECTION))
                .pipeline(rankFusion()
                        .pipeline("ascending", sort().ascending("x"))
                        .pipeline("descending", match(gt("x", 1)), sort().descending("x"))
                        .weight("ascending", 2)
                        .weight("descending", 1))
                .toList()
                .stream()
                .map(document -> document.get("_id"))
                .toList();

        assertEquals(List.of(3, 2, 1), ids);
    }

    @Test
    public void testInputPipelineFiltersMatch() {
        checkMinServerVersion(ServerVersion.V8_1);
        getDs().save(List.of(new Book("Dune", "Herbert"), new Book("Emma", "Austen"), new Book("Kim", "Kipling")));

        // before the input pipelines were mapped, "title" matched nothing: the field is stored as "name"
        List<String> titles = getDs().aggregate(Book.class)
                .pipeline(rankFusion().pipeline("titles", match(gte("title", "Emma")), sort().ascending("name")))
                .toList()
                .stream()
                .map(book -> book.title)
                .toList();

        assertEquals(List.of("Emma", "Kim"), titles);
    }

    @Test
    public void testInputPipelinesUseMappedNames() {
        // Book.title is stored as "name": input pipelines run against the collection's documents, so their filters are mapped
        AggregationImpl<Book> aggregation = (AggregationImpl<Book>) getDs().aggregate(Book.class)
                .pipeline(rankFusion()
                        .pipeline("vector", vectorSearch("vector_index", "embedding", 10)
                                .queryVector(0.5, 1.0)
                                .filter(eq("title", "Emma")))
                        .pipeline("titles", match(gte("title", "Dune")), sort().ascending("name")));

        Document pipelines = aggregation.pipeline().get(0).get("$rankFusion", Document.class)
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
