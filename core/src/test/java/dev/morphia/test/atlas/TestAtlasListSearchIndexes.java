package dev.morphia.test.atlas;

import java.util.List;
import java.util.Set;

import dev.morphia.aggregation.stages.ListSearchIndexes;
import dev.morphia.test.atlas.models.Movie;

import org.bson.Document;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import static dev.morphia.aggregation.stages.ListSearchIndexes.listSearchIndexes;
import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Runs {@code $listSearchIndexes} stages built with Morphia's {@code ListSearchIndexes} against Atlas Local.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class TestAtlasListSearchIndexes extends AtlasSearchTestBase {
    @Override
    protected List<Class<?>> entities() {
        return List.of(Movie.class);
    }

    /**
     * The tests only read the index list, so they share one set of indexes. Dropping and recreating same-named indexes
     * before each test raced mongot's cleanup of the dropped ones, which sometimes never built the new plot_vectors
     * index (#4775).
     */
    @Override
    public void dropDatabase() {
    }

    @BeforeAll
    public void createIndexes() {
        super.dropDatabase();
        getDs().save(new Movie("The Matrix", List.of(0.1, 0.2, 0.3)));
        createSearchIndexes(Movie.class,
                searchIndex("default", new Document("mappings", new Document("dynamic", true))),
                vectorIndex("plot_vectors", "plot_embedding", 3, "cosine"));
    }

    @Test
    public void listAll() {
        assertEquals(Set.of("default", "plot_vectors"), names(list(listSearchIndexes())));
    }

    @Test
    public void listByName() {
        List<Document> indexes = list(listSearchIndexes().name("plot_vectors"));

        assertEquals(1, indexes.size(), indexes.toString());
        assertEquals("plot_vectors", indexes.get(0).getString("name"));
        assertEquals("vectorSearch", indexes.get(0).getString("type"));
    }

    @Test
    public void listById() {
        List<Document> named = list(listSearchIndexes().name("default"));
        assertEquals(1, named.size(), named.toString());
        String id = named.get(0).getString("id");

        List<Document> indexes = list(listSearchIndexes().id(id));

        assertEquals(1, indexes.size(), indexes.toString());
        assertEquals("default", indexes.get(0).getString("name"));
        assertEquals(id, indexes.get(0).getString("id"));
    }

    private List<Document> list(ListSearchIndexes stage) {
        return getDs().aggregate(Movie.class, Document.class).pipeline(stage).toList();
    }

    private static Set<String> names(List<Document> indexes) {
        return indexes.stream().map(index -> index.getString("name")).collect(toSet());
    }
}
