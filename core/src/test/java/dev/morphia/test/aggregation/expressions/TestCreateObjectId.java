package dev.morphia.test.aggregation.expressions;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TemplatedTestBase;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.Miscellaneous.createObjectId;
import static dev.morphia.aggregation.stages.GraphLookup.graphLookup;
import static dev.morphia.aggregation.stages.Projection.project;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

public class TestCreateObjectId extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/createObjectId/generateIdentifiersInAView
     * <p>
     * The scenario keeps only the page's final {@code $graphLookup}, which reads the {@code moviesViewWithId} view that
     * {@code $createObjectId} builds, and its behavior isn't run because it needs the {@code sample_mflix} dataset.
     * {@link #testCreateIdentifiersForAView()} builds that view and runs it.
     */
    @Test
    @DisplayName("Generate identifiers in a view")
    public void testGenerateIdentifiersInAView() {
        testPipeline((aggregation) -> aggregation.pipeline(graphLookup("moviesViewWithId")
                .startWith("$cast")
                .connectFromField("cast")
                .connectToField("cast")
                .as("relatedMovies")));
    }

    /**
     * Builds the page's two views, the second with Morphia's {@code $createObjectId} pipeline, and checks that every
     * document in it gets its own ObjectId. The emitted stage is checked on every server; the views run only on 8.3 or
     * later, where {@code $createObjectId} was added.
     */
    @Test
    @DisplayName("Create identifiers for a view")
    public void testCreateIdentifiersForAView() {
        Aggregation<Document> withId = getDs().aggregate(aggregationOptions().collection("moviesView"))
                .pipeline(project()
                        .include("_id", createObjectId())
                        .include("title")
                        .include("cast"));
        List<Document> pipeline = ((AggregationImpl<Document>) withId).pipeline();
        assertEquals(List.of(Document.parse("{$project: {_id: {$createObjectId: {}}, title: 1, cast: 1}}")), pipeline);

        checkMinServerVersion(ServerVersion.V8_3);
        getDatabase().getCollection("movies").insertMany(List.of(
                new Document("title", "The Matrix").append("cast", List.of("Keanu Reeves", "Carrie-Anne Moss")),
                new Document("title", "John Wick").append("cast", List.of("Keanu Reeves")),
                new Document("title", "Memento").append("cast", List.of("Carrie-Anne Moss"))));
        getDatabase().createView("moviesView", "movies", List.of(Document.parse("{$project: {_id: 0, title: 1, cast: 1}}")));
        getDatabase().createView("moviesViewWithId", "moviesView", pipeline);

        List<Document> movies = getDatabase().getCollection("moviesViewWithId").find().into(new ArrayList<>());
        assertEquals(3, movies.size());
        Set<Object> ids = new HashSet<>();
        movies.forEach(movie -> ids.add(assertInstanceOf(ObjectId.class, movie.get("_id"))));
        assertEquals(3, ids.size());

        List<Document> related = getDs().aggregate(aggregationOptions().collection("movies"))
                .pipeline(graphLookup("moviesViewWithId")
                        .startWith("$cast")
                        .connectFromField("cast")
                        .connectToField("cast")
                        .as("relatedMovies"))
                .toList();
        related.forEach(movie -> assertEquals(3, movie.getList("relatedMovies", Document.class).size(), movie::toJson));
    }
}
