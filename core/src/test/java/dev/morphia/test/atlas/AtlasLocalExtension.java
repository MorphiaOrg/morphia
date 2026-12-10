package dev.morphia.test.atlas;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;

import org.bson.Document;
import org.bson.UuidRepresentation;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testcontainers.containers.output.OutputFrame;
import org.testcontainers.mongodb.MongoDBAtlasLocalContainer;
import org.testcontainers.utility.DockerImageName;

import static com.mongodb.MongoClientSettings.builder;
import static org.awaitility.Awaitility.await;

/**
 * Starts one {@code mongodb/mongodb-atlas-local} container per test JVM: mongod plus mongot (MongoDB Search) as a
 * single node replica set, so {@code $search}, {@code $searchMeta}, {@code $vectorSearch} and the search index
 * commands work. Kept separate from {@link dev.morphia.test.MongoExtension} so the regular suite never pays for the
 * larger image.
 * <p>
 * {@code -Datlas.local} picks the deployment: an image tag such as {@code 8.0}, {@code 8.3.17} or {@code 9.0}; or a
 * {@code mongodb://} / {@code mongodb+srv://} connection string to a deployment that's already running, such as one from
 * {@code atlas deployments setup --type local} or a real Atlas cluster; or {@code local}, short for
 * {@code mongodb://localhost:27017/?directConnection=true}.
 */
public class AtlasLocalExtension implements BeforeAllCallback, AfterAllCallback {
    private static final Logger LOG = LoggerFactory.getLogger(AtlasLocalExtension.class);
    private static final Object LOCK = new Object();

    /**
     * The image tag used when {@code -Datlas.local} isn't given. Atlas Local publishes 7.0, 8.0, 8.3 and 9.0 lines but
     * no 8.2, so this can't track {@link dev.morphia.test.MongoExtension}'s default.
     */
    static final String DEFAULT_TAG = "8.0";

    private static MongoDBAtlasLocalContainer container;
    private static MongoClient mongoClient;

    static String imageTag() {
        String tag = System.getProperty("atlas.local", "").trim();
        return tag.isEmpty() ? DEFAULT_TAG : tag;
    }

    @Override
    public void beforeAll(ExtensionContext context) {
        synchronized (LOCK) {
            if (mongoClient != null) {
                return;
            }
            String tag = imageTag();
            String connectionString = null;
            if ("local".equals(tag)) {
                connectionString = "mongodb://localhost:27017/?directConnection=true";
                LOG.info("Running Atlas search tests against " + connectionString);
            } else if (tag.startsWith("mongodb://") || tag.startsWith("mongodb+srv://")) {
                connectionString = tag;
                LOG.info("Running Atlas search tests against the atlas.local connection string");
            } else {
                DockerImageName image = DockerImageName.parse("mongodb/mongodb-atlas-local:" + tag);
                LOG.info("Running Atlas search tests using " + image);
                // mongot only logs to stdout when asked: without this the 8.x images log mongod alone
                container = new MongoDBAtlasLocalContainer(image)
                        .withEnv("MONGOT_LOG_FILE", "/dev/stdout")
                        .withLogConsumer(new FileLogConsumer(Path.of("target", "atlas-local-" + tag + ".log")));
            }
            MongoClient client = null;
            try {
                if (container != null) {
                    container.start();
                    connectionString = container.getConnectionString();
                }
                client = MongoClients.create(builder()
                        .uuidRepresentation(UuidRepresentation.STANDARD)
                        .applyConnectionString(new ConnectionString(connectionString))
                        .build());
                awaitSearchReady(client);
                // published only once search works, so a failed start is retried by the next class, not skipped
                mongoClient = client;
            } catch (RuntimeException e) {
                if (client != null) {
                    client.close();
                }
                if (container != null) {
                    container.stop();
                    container = null;
                }
                throw e;
            }
        }
    }

    /**
     * Waits until a search index can be built and queried. The image's runner starts mongod three times while it
     * configures the deployment, and its healthcheck can pass before the last restart: on 9.0 that restart sometimes
     * lands after tests have started, failing their first search command with {@code CallbackCanceled: gRPC stream
     * establishment was cancelled}. A full round trip only succeeds once mongot is up and syncing for good.
     */
    private static void awaitSearchReady(MongoClient client) {
        // unique per run: a shared deployment (a connection string) may serve several runs at once
        MongoDatabase probe = client.getDatabase("atlas_local_probe_" + UUID.randomUUID().toString().replace("-", ""));
        long start = System.nanoTime();
        try {
            await().atMost(Duration.ofMinutes(2))
                    .pollInterval(Duration.ofMillis(500))
                    .ignoreExceptions()
                    .until(() -> {
                        MongoCollection<Document> collection = probe.getCollection("probe");
                        if (collection.countDocuments() == 0) {
                            collection.insertOne(new Document("text", "ready"));
                        }
                        if (!collection.listSearchIndexes().into(new ArrayList<>()).isEmpty()) {
                            return collection.aggregate(List.of(new Document("$search",
                                    new Document("text", new Document("query", "ready").append("path", "text")))))
                                    .first() != null;
                        }
                        collection.createSearchIndex(new Document("mappings", new Document("dynamic", true)));
                        return false;
                    });
        } finally {
            try {
                probe.drop();
            } catch (RuntimeException e) {
                LOG.warn("Could not drop " + probe.getName(), e);
            }
        }
        LOG.info("MongoDB Search ready after " + Duration.ofNanos(System.nanoTime() - start).toMillis() + "ms");
    }

    /**
     * Keeps the container's mongod and mongot output: Testcontainers removes the container when the JVM exits, and
     * search failures are usually only explained by mongot's log.
     */
    private static final class FileLogConsumer implements Consumer<OutputFrame> {
        private final Path file;

        private FileLogConsumer(Path file) {
            this.file = file;
            try {
                Files.createDirectories(file.getParent());
                Files.deleteIfExists(file);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public synchronized void accept(OutputFrame frame) {
            try {
                Files.writeString(file, frame.getUtf8String(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                LOG.warn("Could not write container log to " + file, e);
            }
        }
    }

    @Override
    public void afterAll(ExtensionContext context) {
        if (mongoClient == null) {
            return;
        }
        mongoClient.getDatabase(AtlasSearchTestBase.databaseName(context.getRequiredTestClass())).drop();
    }

    public static MongoClient getMongoClient() {
        return mongoClient;
    }
}
