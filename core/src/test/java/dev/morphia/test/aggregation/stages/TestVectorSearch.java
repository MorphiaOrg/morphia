package dev.morphia.test.aggregation.stages;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.aggregation.stages.VectorSearch.NestedScoreMode;
import dev.morphia.internal.DriverFeature;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.test.TestBase;
import dev.morphia.test.models.Book;

import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.stages.VectorSearch.vectorSearch;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.gte;
import static dev.morphia.query.filters.Filters.or;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The manual's $vectorSearch page has no examples, so these tests check the encoded stage. The stage needs MongoDB Vector Search
 * (mongot), which the regular test servers don't have: {@link dev.morphia.test.atlas.TestAtlasVectorSearch} runs it against Atlas
 * Local.
 */
public class TestVectorSearch extends TestBase {
    @Test
    public void testEncoding() {
        assertEquals(Document.parse("""
                { $vectorSearch: { index: 'vector_index', path: 'plot_embedding', queryVector: [ 0.5, -0.25, 1.0 ],
                    numCandidates: 150, limit: 10 } }"""),
                encode(vectorSearch("vector_index", "plot_embedding", 10)
                        .queryVector(0.5, -0.25, 1.0)
                        .numCandidates(150)));

        assertEquals(Document.parse("""
                { $vectorSearch: { index: 'vector_index', path: 'plot_embedding', queryVector: [ 0.5, 1.0 ], limit: 5, exact: true,
                    filter: { year: { $gte: 2000 }, genres: 'Action' }, parentFilter: { kind: 'movie' },
                    nestedOptions: { scoreMode: 'avg' }, returnStoredSource: true, searchNodePreference: { key: 'node-1' } } }"""),
                encode(vectorSearch("vector_index", "plot_embedding", 5)
                        .queryVector(0.5, 1.0)
                        .exact(true)
                        .filter(gte("year", 2000), eq("genres", "Action"))
                        .parentFilter(eq("kind", "movie"))
                        .nestedScoreMode(NestedScoreMode.AVG)
                        .returnStoredSource(true)
                        .searchNodePreference("node-1")));

        assertEquals(Document.parse("""
                { $vectorSearch: { index: 'auto_index', path: 'plot', query: { text: 'time travel' }, model: 'voyage-4',
                    numCandidates: 100, limit: 10 } }"""),
                encode(vectorSearch("auto_index", "plot", 10)
                        .query("time travel")
                        .model("voyage-4")
                        .numCandidates(100)));
    }

    @Test
    public void testBinaryQueryVector() {
        // BinaryVector is new in driver 5.3, and the driver matrix runs older ones: only BinaryVectors refers to it, so this
        // class still loads there
        checkMinDriverVersion(DriverFeature.BINARY_VECTOR);
        BinaryVectors.assertEncoded(this);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testFiltersUseMappedNames() {
        Aggregation<Book> aggregation = getDs().aggregate(Book.class)
                .pipeline(vectorSearch("vector_index", "embedding", 10)
                        .queryVector(0.5, 1.0)
                        .filter(gte("title", "Dune"), or(eq("title", "Emma"), eq("title", "Kim")))
                        .parentFilter(eq("title", "Emma")));

        Document stage = ((AggregationImpl<Book>) aggregation).pipeline().get(0).get("$vectorSearch", Document.class);
        assertEquals(Document.parse("{ name: { $gte: 'Dune' }, $or: [ { name: 'Emma' }, { name: 'Kim' } ] }"), stage.get("filter"));
        assertEquals(new Document("name", "Emma"), stage.get("parentFilter"));
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private Document encode(Stage stage) {
        Codec codec = getDs().getCodecRegistry().get(stage.getClass());
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        codec.encode(writer, stage, EncoderContext.builder().build());
        return writer.getDocument();
    }

    private static final class BinaryVectors {
        static void assertEncoded(TestVectorSearch test) {
            org.bson.BinaryVector vector = org.bson.BinaryVector.floatVector(new float[] { 0.5f, 1.0f });
            Document binary = test.encode(vectorSearch("vector_index", "plot_embedding", 10).queryVector(vector))
                    .get("$vectorSearch", Document.class);
            assertEquals(new org.bson.BsonBinary(vector), binary.get("queryVector"));
        }
    }
}
