package dev.morphia.test.atlas;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import dev.morphia.aggregation.stages.RankFusion;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.atlas.models.Film;

import org.bson.BsonReader;
import org.bson.BsonWriter;
import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecProvider;
import org.bson.codecs.configuration.CodecRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.Expressions.meta;
import static dev.morphia.aggregation.expressions.MetadataKeyword.SCOREDETAILS;
import static dev.morphia.aggregation.stages.Limit.limit;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.RankFusion.rankFusion;
import static dev.morphia.aggregation.stages.VectorSearch.vectorSearch;
import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Runs the manual's {@code $rankFusion} example on Atlas Local: one input pipeline ranks by {@code $vectorSearch}, the other by
 * {@code $search}. The manual's example is a template over a sample dataset, so this keeps its shape with four films of its own.
 * <p>
 * Morphia has no {@code $search} builder yet, so that stage is a stand-in here that writes the stage document as given; everything
 * else is built with Morphia's stages.
 */
public class TestAtlasRankFusion extends AtlasSearchTestBase {
    @Override
    protected List<Class<?>> entities() {
        return List.of(Film.class);
    }

    @Override
    protected List<CodecProvider> codecProviders() {
        return List.of(new SearchCodecProvider());
    }

    @BeforeEach
    public void indexFilms() {
        // the manual says 8.0, but 8.0 servers refuse $rankFusion without a feature flag
        checkMinServerVersion(ServerVersion.V8_1);
        getDs().save(List.of(
                new Film("The Matrix", 1999, List.of(0.1, 0.2, 0.3)),
                new Film("The Matrix Reloaded", 2003, List.of(0.1, 0.2, 0.31)),
                new Film("Toy Story", 1995, List.of(0.9, 0.1, 0.0)),
                new Film("Toy Story 3", 2010, List.of(0.85, 0.15, 0.0))));
        createSearchIndexes(Film.class,
                vectorIndex("plot_vectors", "plot_embedding", 3, "cosine"),
                searchIndex("titles", new Document("mappings", new Document("dynamic", true))));
    }

    /**
     * The manual's example: no weights, so each pipeline counts the same. The vector pipeline ranks The Matrix, The Matrix Reloaded,
     * Toy Story 3; the text pipeline ranks the two Toy Story films. Toy Story 3 is the only film in both, so it has the highest
     * fused score whichever way the text pipeline's films tie.
     */
    @Test
    public void vectorAndTextSearch() {
        List<String> titles = awaitResults(() -> getDs().aggregate(Film.class)
                .pipeline(fusion().get(), limit(20))
                .toList()
                .stream()
                .map(Film::getTitle)
                .toList(),
                found -> found.size() == 4 && found.get(0).equals("Toy Story 3"));

        assertEquals("Toy Story 3", titles.get(0));
        assertEquals(Set.of("The Matrix", "The Matrix Reloaded", "Toy Story", "Toy Story 3"), titles.stream().collect(toSet()));
    }

    /**
     * With the vector pipeline's ranks weighted 100 to 1, its order decides: 100/61, 100/62 and 100/63 + 1/61 (or 1/62) for its three
     * films, then the film only the text pipeline found.
     */
    @Test
    public void weightsAndScoreDetails() {
        List<String> expected = List.of("The Matrix", "The Matrix Reloaded", "Toy Story 3", "Toy Story");
        List<Document> films = awaitResults(() -> getDs().aggregate(Film.class, Document.class)
                .pipeline(fusion().get()
                        .weight("searchOne", 100)
                        .weight("searchTwo", 1)
                        .scoreDetails(true),
                        limit(20),
                        project().include("title").include("scoreDetails", meta(SCOREDETAILS)))
                .toList(),
                found -> expected.equals(titles(found)));

        assertEquals(expected, titles(films));
        for (Document film : films) {
            Document scoreDetails = film.get("scoreDetails", Document.class);
            assertEquals(Set.of("searchOne", "searchTwo"), scoreDetails.getList("details", Document.class)
                    .stream()
                    .map(detail -> detail.getString("inputPipelineName"))
                    .collect(toSet()), film.toJson());
        }
    }

    /**
     * Stages are single-use, so each attempt builds its own.
     */
    private static Supplier<RankFusion> fusion() {
        return () -> rankFusion()
                .pipeline("searchOne", vectorSearch("plot_vectors", "plot_embedding", 3)
                        .queryVector(0.1, 0.2, 0.3)
                        .numCandidates(500))
                .pipeline("searchTwo", new Search(new Document("index", "titles")
                        .append("text", new Document("query", "toy").append("path", "title"))), limit(20));
    }

    private static List<String> titles(List<Document> films) {
        return films.stream().map(film -> film.getString("title")).toList();
    }

    /**
     * Stands in for the {@code $search} builder Morphia doesn't have yet.
     */
    private static final class Search extends Stage {
        private final Document definition;

        private Search(Document definition) {
            super("$search");
            this.definition = definition;
        }
    }

    private static final class SearchCodecProvider implements CodecProvider {
        @Override
        @SuppressWarnings("unchecked")
        public <T> Codec<T> get(Class<T> type, CodecRegistry registry) {
            return type != Search.class ? null : (Codec<T>) new Codec<Search>() {
                @Override
                public void encode(BsonWriter writer, Search value, EncoderContext encoderContext) {
                    writer.writeStartDocument();
                    writer.writeName(value.stageName());
                    encoderContext.encodeWithChildContext(registry.get(Document.class), writer, value.definition);
                    writer.writeEndDocument();
                }

                @Override
                public Search decode(BsonReader reader, DecoderContext decoderContext) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public Class<Search> getEncoderClass() {
                    return Search.class;
                }
            };
        }
    }
}
