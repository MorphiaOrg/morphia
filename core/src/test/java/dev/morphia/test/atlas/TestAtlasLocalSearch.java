package dev.morphia.test.atlas;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import dev.morphia.test.atlas.models.Movie;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Proves the Atlas Local setup end to end: Morphia-mapped entities indexed by mongot and read back through
 * {@code $search}, {@code $searchMeta} and {@code $vectorSearch}. The pipelines are raw documents so this setup doesn't
 * depend on the stage builders still in review; switch to them once they merge.
 */
public class TestAtlasLocalSearch extends AtlasSearchTestBase {
    private static final List<Movie> MOVIES = List.of(
            new Movie("The Matrix", List.of(0.1, 0.2, 0.3)),
            new Movie("The Matrix Reloaded", List.of(0.1, 0.2, 0.31)),
            new Movie("Toy Story", List.of(0.9, 0.1, 0.0)));

    @Override
    protected List<Class<?>> entities() {
        return List.of(Movie.class);
    }

    @Test
    public void textSearch() {
        getDs().save(MOVIES);
        createSearchIndexes(Movie.class, searchIndex("default", new Document("mappings", new Document("dynamic", true))));

        List<Movie> found = awaitResults(Movie.class,
                List.of(new Document("$search", new Document("text", new Document("query", "matrix").append("path", "title")))),
                movies -> movies.size() == 2);

        assertEquals(Set.of("The Matrix", "The Matrix Reloaded"), found.stream().map(Movie::getTitle).collect(toSet()));
    }

    @Test
    public void writesAfterIndexingAreEventuallyVisible() {
        getDs().save(MOVIES);
        createSearchIndexes(Movie.class, searchIndex("default", new Document("mappings", new Document("dynamic", true))));
        getDs().save(new Movie("The Matrix Resurrections", List.of(0.1, 0.2, 0.29)));

        awaitResults(
                () -> collection(Movie.class).withDocumentClass(Document.class)
                        .aggregate(List.of(new Document("$searchMeta", new Document("count", new Document("type", "total"))
                                .append("text", new Document("query", "matrix").append("path", "title")))))
                        .into(new ArrayList<>()),
                docs -> ((Document) docs.get(0).get("count")).get("total", Number.class).intValue() == 3);
    }

    @Test
    public void vectorSearchUsesMappedFieldName() {
        getDs().save(MOVIES);
        createSearchIndexes(Movie.class, vectorIndex("plot_vectors", "plot_embedding", 3, "cosine"));

        List<Movie> found = awaitResults(Movie.class,
                List.of(new Document("$vectorSearch", new Document("index", "plot_vectors")
                        .append("path", "plot_embedding")
                        .append("queryVector", List.of(0.9, 0.1, 0.0))
                        .append("numCandidates", 10)
                        .append("limit", 1))),
                movies -> movies.size() == 1);

        assertEquals("Toy Story", found.get(0).getTitle());
        assertEquals(List.of(0.9, 0.1, 0.0), found.get(0).getPlotEmbedding());
    }
}
