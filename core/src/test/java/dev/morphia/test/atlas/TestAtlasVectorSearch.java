package dev.morphia.test.atlas;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import com.mongodb.client.model.SearchIndexModel;
import com.mongodb.client.model.SearchIndexType;

import dev.morphia.aggregation.stages.VectorSearch;
import dev.morphia.query.filters.Filter;
import dev.morphia.test.atlas.models.Film;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.stages.VectorSearch.vectorSearch;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.gte;
import static java.util.stream.Collectors.toList;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Runs {@code $vectorSearch} stages built with Morphia's {@code VectorSearch} against a vector search index on Atlas Local.
 */
public class TestAtlasVectorSearch extends AtlasSearchTestBase {
    @Override
    protected List<Class<?>> entities() {
        return List.of(Film.class);
    }

    @BeforeEach
    public void indexFilms() {
        getDs().save(List.of(
                new Film("The Matrix", 1999, List.of(0.1, 0.2, 0.3)),
                new Film("The Matrix Reloaded", 2003, List.of(0.1, 0.2, 0.31)),
                new Film("Toy Story", 1995, List.of(0.9, 0.1, 0.0)),
                new Film("Toy Story 3", 2010, List.of(0.85, 0.15, 0.0))));
        createSearchIndexes(Film.class, new SearchIndexModel("plot_vectors",
                new Document("fields", List.of(
                        new Document("type", "vector")
                                .append("path", "plot_embedding")
                                .append("numDimensions", 3)
                                .append("similarity", "cosine"),
                        new Document("type", "filter").append("path", "release_year"))),
                SearchIndexType.vectorSearch()));
    }

    @Test
    public void approximateSearch() {
        assertTitles(List.of("Toy Story", "Toy Story 3"), () -> vectorSearch("plot_vectors", "plot_embedding", 2)
                .queryVector(0.9, 0.1, 0.0)
                .numCandidates(10));
    }

    @Test
    public void exactSearch() {
        assertTitles(List.of("The Matrix"), () -> vectorSearch("plot_vectors", "plot_embedding", 1)
                .queryVector(0.1, 0.2, 0.3)
                .exact(true));
    }

    @Test
    public void filtersUseMappedNames() {
        // the entity's "year" is stored and indexed as release_year
        assertTitles(List.of("Toy Story 3", "The Matrix Reloaded"), () -> vectorSearch("plot_vectors", "plot_embedding", 4)
                .queryVector(0.9, 0.1, 0.0)
                .numCandidates(10)
                .filter(gte("year", 2000)));
    }

    @Test
    public void sameFieldFilters() {
        assertSameFieldFilters(filters -> vectorSearch("plot_vectors", "plot_embedding", 4)
                .queryVector(0.9, 0.1, 0.0)
                .numCandidates(10)
                .filter(filters));
    }

    @Test
    @Disabled("atlas-local images pushed 2026-12-21 ignore parentFilter: #4901")
    public void sameFieldParentFilters() {
        collection(Film.class).updateMany(new Document(),
                List.of(Document.parse("{$set: {scenes: [{embedding: '$plot_embedding'}]}}")));
        createSearchIndexes(Film.class, new SearchIndexModel("scene_vectors", Document.parse("""
                { nestedRoot: 'scenes', fields: [
                    { type: 'vector', path: 'scenes.embedding', numDimensions: 3, similarity: 'cosine' },
                    { type: 'filter', path: 'release_year' } ] }"""),
                SearchIndexType.vectorSearch()));

        assertSameFieldFilters(filters -> vectorSearch("scene_vectors", "scenes.embedding", 4)
                .queryVector(0.9, 0.1, 0.0)
                .numCandidates(10)
                .parentFilter(filters));
    }

    private void assertSameFieldFilters(Function<Filter[], VectorSearch> stage) {
        // the stricter filter comes first, so the later one replacing it would let more films through
        assertTitles(List.of("Toy Story 3"), () -> stage.apply(new Filter[] { gte("year", 2005), gte("year", 2000) }));
        assertTitles(List.of("Toy Story 3"), () -> stage.apply(new Filter[] { eq("year", 2010), gte("year", 2000) }));
        assertTitles(List.of(), () -> stage.apply(new Filter[] { eq("year", 2010), eq("year", 2003) }));
    }

    /**
     * Waits for the expected titles, in order: mongot indexes asynchronously, so early results can be partial. Stages are
     * single-use, so each attempt builds its own.
     */
    private void assertTitles(List<String> expected, Supplier<VectorSearch> stage) {
        List<String> titles = awaitResults(() -> getDs().aggregate(Film.class).pipeline(stage.get()).toList()
                .stream()
                .map(Film::getTitle)
                .collect(toList()), expected::equals);

        assertEquals(expected, titles);
    }
}
