package dev.morphia.test.atlas;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.SearchIndexModel;
import com.mongodb.client.model.SearchIndexType;

import dev.morphia.MorphiaDatastore;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.MapperType;
import dev.morphia.test.config.ManualMorphiaTestConfig;

import org.bson.Document;
import org.bson.codecs.configuration.CodecProvider;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.semver4j.Semver;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Base class for tests that need MongoDB Search or Vector Search. Tagged {@code atlas-search}: the default build
 * excludes the tag and {@code -Patlas-search} runs only these tests.
 * <p>
 * Two things differ from tests against a plain mongod, and the helpers here cover both:
 * <ul>
 * <li>search indexes build asynchronously: {@link #createSearchIndexes} waits until every index is queryable</li>
 * <li>mongot follows writes through a change stream, so a write shows up in search results a moment later (about
 * 0.5-1s locally): {@link #awaitResults} polls until the results satisfy the test's expectation</li>
 * </ul>
 * Search scores tie often on small data sets and tie order differs between server versions, so assert on contents,
 * not order, unless the scores clearly differ.
 */
@Tag("atlas-search")
@ExtendWith(AtlasLocalExtension.class)
@TestInstance(TestInstance.Lifecycle.PER_METHOD)
public abstract class AtlasSearchTestBase {
    private static final Duration INDEX_TIMEOUT = Duration.ofSeconds(60);
    private static final Duration RESULTS_TIMEOUT = Duration.ofSeconds(30);

    private MorphiaDatastore datastore;

    /**
     * Unique per test: the suite defaults to PER_CLASS, but PER_METHOD gives each test its own instance. mongot drops a
     * database's search indexes a moment after the database itself, and ignores a request for an index whose namespace
     * and name match one it hasn't dropped yet, so a test that reused a name could wait forever for its index (#4775,
     * #4851). This also keeps runs that share a deployment (a connection string or {@code local}) apart.
     */
    private final String databaseName = getClass().getSimpleName() + "_"
            + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

    protected abstract List<Class<?>> entities();

    /**
     * Codecs for types Morphia has none for, such as a test's stand-in for a stage that has no builder yet.
     */
    protected List<CodecProvider> codecProviders() {
        return List.of();
    }

    /**
     * Skips the test on a deployment older than {@code version}. {@code -Datlas.local} picks the deployment, and CI runs
     * more than one image line.
     */
    protected void checkMinServerVersion(String version) {
        String found = AtlasLocalExtension.getMongoClient().getDatabase("admin")
                .runCommand(new Document("buildInfo", 1))
                .getString("version");
        assumeTrue(Semver.parse(found).isGreaterThanOrEqualTo(version),
                "Server should be at least %s but found %s".formatted(version, found));
    }

    public MorphiaDatastore getDs() {
        if (datastore == null) {
            MorphiaConfig config = new ManualMorphiaTestConfig()
                    .database(databaseName)
                    .mapper(MapperType.valueOf(System.getProperty("morphia.mapper", "reflection").toUpperCase()))
                    .packages(entities().stream().map(Class::getPackageName).distinct().toList())
                    .codecProviders(codecProviders());
            datastore = new MorphiaDatastore(AtlasLocalExtension.getMongoClient(), config);
            if (config.mapper() == MapperType.CRITTER) {
                entities().forEach(type -> org.junit.jupiter.api.Assertions.assertInstanceOf(
                        dev.morphia.mapping.codec.pojo.critter.CritterEntityModel.class,
                        datastore.getMapper().getEntityModel(type), type.getName()));
            }
        }
        return datastore;
    }

    @AfterEach
    public void dropDatabase() {
        getDs().getDatabase().drop();
    }

    protected <T> MongoCollection<T> collection(Class<T> type) {
        return getDs().getCollection(type);
    }

    protected static SearchIndexModel searchIndex(String name, Document definition) {
        return new SearchIndexModel(name, definition, SearchIndexType.search());
    }

    protected static SearchIndexModel vectorIndex(String name, String path, int dimensions, String similarity) {
        return new SearchIndexModel(name, new Document("fields", List.of(new Document("type", "vector")
                .append("path", path)
                .append("numDimensions", dimensions)
                .append("similarity", similarity))),
                SearchIndexType.vectorSearch());
    }

    /**
     * Creates the indexes and waits until all of them are queryable. The collection must exist first: create the
     * indexes after inserting test data.
     */
    protected void createSearchIndexes(Class<?> type, SearchIndexModel... indexes) {
        MongoCollection<?> collection = collection(type);
        collection.createSearchIndexes(List.of(indexes));
        Set<String> names = Arrays.stream(indexes).map(SearchIndexModel::getName).collect(Collectors.toSet());
        // creation is asynchronous: an index may not be listed yet, so wait for every requested name
        await().atMost(INDEX_TIMEOUT)
                .pollInterval(Duration.ofMillis(250))
                .until(() -> collection.listSearchIndexes()
                        .into(new ArrayList<>())
                        .stream()
                        .filter(index -> index.getBoolean("queryable", false))
                        .map(index -> index.getString("name"))
                        .collect(Collectors.toSet())
                        .containsAll(names));
    }

    /**
     * Runs the pipeline, mapped through Morphia, until its results satisfy {@code expected}.
     */
    protected <T> List<T> awaitResults(Class<T> type, List<? extends Bson> pipeline, Predicate<List<T>> expected) {
        return awaitResults(() -> collection(type).aggregate(pipeline).into(new ArrayList<>()), expected);
    }

    protected <T> List<T> awaitResults(Supplier<List<T>> query, Predicate<List<T>> expected) {
        // mongot can fail a query transiently (e.g. while it reconnects to mongod): retry those too
        return await().atMost(RESULTS_TIMEOUT)
                .pollInterval(Duration.ofMillis(100))
                .ignoreExceptions()
                .until(query::get, expected);
    }
}
