package dev.morphia.test;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URL;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.result.InsertManyResult;
import com.mongodb.lang.NonNull;

import dev.morphia.MorphiaDatastore;
import dev.morphia.config.ManualMorphiaConfig;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.internal.MorphiaInternals;
import dev.morphia.mapping.CritterMapper;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.MapperType;
import dev.morphia.mapping.ReflectiveMapper;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.reader.DocumentReader;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.Query;
import dev.morphia.test.config.ManualMorphiaTestConfig;
import dev.morphia.test.config.MorphiaTestConfig;
import dev.morphia.test.mapping.codec.ZonedDateTimeCodec;

import org.awaitility.Awaitility;
import org.bson.Document;
import org.bson.UuidRepresentation;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecProvider;
import org.bson.codecs.configuration.CodecRegistry;
import org.jetbrains.annotations.NotNull;
import org.json.JSONException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.provider.Arguments;
import org.semver4j.Semver;
import org.skyscreamer.jsonassert.JSONAssert;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testcontainers.containers.MongoDBContainer;

import static com.mongodb.MongoClientSettings.builder;
import static dev.morphia.internal.MorphiaInternals.proxyClassesPresent;
import static java.lang.String.format;
import static java.nio.file.Files.lines;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toList;

@ExtendWith(MongoExtension.class)
public abstract class TestBase {
    private static final Logger LOG = LoggerFactory.getLogger(TestBase.class);

    public static File GIT_ROOT = new File(".").getAbsoluteFile();
    protected static File CORE_ROOT;

    static {
        while (!new File(GIT_ROOT, ".git").exists()) {
            GIT_ROOT = GIT_ROOT.getParentFile();
        }
        try {
            CORE_ROOT = new File(GIT_ROOT, "core").getCanonicalFile();
        } catch (IOException e) {
            throw new RuntimeException(e.getMessage(), e);
        }
        LOG.info("Running tests using driver version " + MorphiaInternals.getDriverVersion());
    }

    private MorphiaDatastore datastore;
    private MongoDatabase database;
    private MongoClient mongoClient;
    protected MorphiaConfig morphiaConfig;

    public TestBase() {
        morphiaConfig = buildConfig().codecProviders(List.of(new ZDTCodecProvider()));
    }

    public TestBase(MorphiaConfig config) {
        morphiaConfig = config;
    }

    public static Stream<Arguments> mapperTypes() {
        return Stream.of(
                Arguments.of(MapperType.REFLECTION),
                Arguments.of(MapperType.CRITTER));
    }

    // -------------------------------------------------------------------------
    // Infrastructure
    // -------------------------------------------------------------------------

    protected static MorphiaConfig buildConfig(Class<?>... entityTypes) {
        StackTraceElement[] stack = new Exception().getStackTrace();
        Class<?> testClass = Arrays.stream(stack)
                .map(StackTraceElement::getClassName)
                .filter(name -> !name.equals(TestBase.class.getName()))
                .map(name -> {
                    try {
                        return Class.forName(name);
                    } catch (ClassNotFoundException e) {
                        return null;
                    }
                })
                .filter(cls -> cls != null && TestBase.class.isAssignableFrom(cls)
                        && !java.lang.reflect.Modifier.isAbstract(cls.getModifiers()))
                .reduce((a, b) -> b)
                .orElseThrow(() -> new RuntimeException("Could not determine test class from stack"));
        String dbName = testClass.getName().replaceFirst("^dev\\.morphia\\.", "").replace('.', '_');
        String mapperProp = System.getProperty("morphia.mapper", "reflection");
        MorphiaConfig config = new ManualMorphiaTestConfig()
                .database(dbName)
                .mapper(MapperType.valueOf(mapperProp.toUpperCase()));
        if (entityTypes.length != 0) {
            config = config.packages(Arrays.stream(entityTypes)
                    .map(Class::getPackageName)
                    .collect(toList()));
        }
        return config;
    }

    protected MongoClient getMongoClient() {
        return mongoClient != null ? mongoClient : MongoExtension.getMongoClient();
    }

    public MorphiaDatastore getDs() {
        if (datastore == null) {
            Mapper mapper = morphiaConfig instanceof ManualMorphiaConfig manual ? mapperFor(manual) : null;
            datastore = mapper != null
                    ? new MorphiaDatastore(MongoExtension.getMongoClient(), morphiaConfig, mapper)
                    : new MorphiaDatastore(MongoExtension.getMongoClient(), morphiaConfig);
        }
        return datastore;
    }

    // Mapping ~100-200 test-model classes from scratch is the dominant cost of building a
    // datastore, and it's identical across every test whose config is mapping-equivalent
    // (same packages, mapper type, naming strategies, etc. — see
    // ManualMorphiaConfig#mappingCacheKey()). Cache one fully-mapped/validated "template"
    // Mapper per distinct mapping-relevant config and clone it (cheap: no re-validation, no
    // classpath scan) for each test, under that test's own config object so per-test settings
    // not covered by the key (database name, codec providers, etc.) still apply. EntityModel
    // is immutable once mapped, so sharing the cloned graph across tests is safe.
    private static final Map<Integer, Mapper> MAPPER_TEMPLATES = new ConcurrentHashMap<>();

    private static Mapper mapperFor(ManualMorphiaConfig config) {
        Mapper template = MAPPER_TEMPLATES.computeIfAbsent(config.mappingCacheKey(), k -> buildTemplateMapper(config));
        if (template instanceof CritterMapper critter) {
            return new CritterMapper(critter, config);
        } else if (template instanceof ReflectiveMapper reflective) {
            return new ReflectiveMapper(reflective, config);
        }
        throw new IllegalStateException("Unsupported mapper type: " + template.getClass());
    }

    private static Mapper buildTemplateMapper(MorphiaConfig config) {
        Mapper mapper = config.mapper() == MapperType.CRITTER
                ? new CritterMapper(config)
                : new ReflectiveMapper(config);
        config.packages().forEach(mapper::mapPackage);
        return mapper;
    }

    /**
     * The server doesn't always make the profiler entry visible by the time the query returns, so poll for it rather than
     * reading it once.
     */
    protected String loggedQuery(Query<?> query) {
        return Awaitility.await()
                .atMost(5, TimeUnit.SECONDS)
                .pollInterval(50, TimeUnit.MILLISECONDS)
                .until(query::getLoggedQuery, json -> !json.equals("{}"));
    }

    public MongoDatabase getDatabase() {
        if (database == null) {
            database = getDs().getDatabase();
        }
        return database;
    }

    public MongoDatabase getDatabase(String databaseName) {
        return getMongoClient().getDatabase(databaseName);
    }

    public Mapper getMapper() {
        return getDs().getMapper();
    }

    public void reset() {
        database = null;
        datastore = null;
    }

    protected Semver getServerVersion() {
        String version = (String) MongoExtension.getMongoClient()
                .getDatabase("admin")
                .runCommand(new Document("serverStatus", 1))
                .get("version");
        return Semver.parse(version);
    }

    public Document runIsMaster() {
        return MongoExtension.getMongoClient()
                .getDatabase("admin")
                .runCommand(new Document("ismaster", 1));
    }

    protected boolean isReplicaSet() {
        return runIsMaster().get("setName") != null;
    }

    protected boolean serverIsAtLeastVersion(Semver version) {
        return getServerVersion().isGreaterThanOrEqualTo(version);
    }

    protected void assumeTrue(boolean condition, String message) {
        if (!condition) {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, message);
        }
    }

    protected void checkMinDriverVersion(String version) {
        checkMinDriverVersion(Semver.parse(version));
    }

    protected void checkMinDriverVersion(Semver version) {
        assumeTrue(driverIsAtLeastVersion(version),
                format("Driver should be at least %s but found %s", version, MorphiaInternals.getDriverVersion()));
    }

    protected void checkMinServerVersion(String version) {
        checkMinServerVersion(Semver.parse(version));
    }

    protected void checkMinServerVersion(Semver version) {
        assumeTrue(serverIsAtLeastVersion(version),
                format("Server should be at least %s but found %s", version, getServerVersion()));
    }

    private boolean driverIsAtLeastVersion(Semver version) {
        return MorphiaInternals.getDriverVersion().isGreaterThanOrEqualTo(version);
    }

    protected void withSharding(Runnable body) {
        var savedConfig = morphiaConfig;
        var savedDatastore = datastore;
        var savedDatabase = database;
        var savedClient = mongoClient;
        try {
            String mongodb = MongoExtension.mongodbVersion();
            if ("local".equals(mongodb)) {
                morphiaConfig = MorphiaConfig.load();
                datastore = null;
                database = null;
                body.run();
            } else {
                // the sharded image starts a script that Testcontainers copies in while the container is already polling for it,
                // and now and then the script runs before it is ready and the container exits with code 126; a new container
                // starts cleanly, so give the start a few tries
                MongoDBContainer shardedContainer = new MongoDBContainer(MongoExtension.imageName(mongodb))
                        .withSharding()
                        .withStartupAttempts(3);
                shardedContainer.start();
                try (MongoClient shardedClient = MongoClients.create(builder()
                        .uuidRepresentation(UuidRepresentation.STANDARD)
                        .applyConnectionString(new ConnectionString(shardedContainer.getConnectionString()))
                        .build())) {
                    morphiaConfig = MorphiaConfig.load();
                    mongoClient = shardedClient;
                    datastore = new MorphiaDatastore(shardedClient, morphiaConfig);
                    database = datastore.getDatabase();
                    body.run();
                } finally {
                    shardedContainer.close();
                }
            }
        } finally {
            morphiaConfig = savedConfig;
            datastore = savedDatastore;
            database = savedDatabase;
            mongoClient = savedClient;
        }
    }

    protected void withTestConfig(MorphiaConfig config, List<Class<?>> types, Runnable body) {
        withConfig(new ManualMorphiaTestConfig(config).classes(types), body);
    }

    protected void withTestConfig(List<Class<?>> types, Runnable body) {
        withTestConfig(buildConfig(), types, body);
    }

    protected void withConfig(MorphiaConfig config, Runnable body) {
        var savedConfig = morphiaConfig;
        var savedDatastore = datastore;
        var savedDatabase = database;
        try {
            morphiaConfig = config;
            datastore = null;
            database = null;
            if (config instanceof MorphiaTestConfig testConfig) {
                List<Class<?>> classes = testConfig.classes();
                if (classes != null) {
                    getDs().getMapper().map(classes);
                }
                if (config.applyIndexes()) {
                    getDs().applyIndexes();
                }
            }
            body.run();
        } finally {
            morphiaConfig = savedConfig;
            datastore = savedDatastore;
            database = savedDatabase;
        }
    }

    // -------------------------------------------------------------------------
    // Setup / teardown
    // -------------------------------------------------------------------------

    @BeforeEach
    public void beforeEach() {
        cleanup();
    }

    protected void cleanup() {
        MongoDatabase db = MongoExtension.getMongoClient().getDatabase(morphiaConfig.database());
        db.runCommand(new Document("profile", 0).append("slowms", 0));
        db.drop();
        reset();
    }

    // -------------------------------------------------------------------------
    // Assertions
    // -------------------------------------------------------------------------

    public void assertDocumentEquals(String message, Document expected, Document actual) {
        assertDocumentEquals(message, expected, actual, true);
    }

    public void assertDocumentEquals(String message, Document expected, Document actual, boolean strict) {
        try {
            JSONAssert.assertEquals(message, toJson(expected), toJson(actual), strict);
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    public void assertDocumentEquals(Document expected, Document actual) {
        assertDocumentEquals(expected, actual, true);
    }

    public void assertDocumentEquals(Document expected, Document actual, boolean strict) {
        try {
            JSONAssert.assertEquals(toJson(expected), toJson(actual), strict);
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    public void assertDocumentListEquals(List<Document> expected, Object actual) {
        assertDocumentListEquals(expected, actual, true);
    }

    @SuppressWarnings("unchecked")
    public void assertDocumentListEquals(List<Document> expected, Object actual, boolean strict) {
        if (actual instanceof List<?> actualDocuments) {
            try {
                JSONAssert.assertEquals(toJson(expected), toJson((List<Document>) actualDocuments), strict);
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
        } else {
            Assertions.assertEquals(expected, actual);
        }
    }

    @SuppressWarnings("unchecked")
    public void assertDocumentListEquals(String message, List<Document> expected, Object actual, boolean strict) {
        if (actual instanceof List<?> actualDocuments) {
            try {
                JSONAssert.assertEquals(message, toJson(expected), toJson((List<Document>) actualDocuments), strict);
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
        } else {
            Assertions.assertEquals(expected, actual, message);
        }
    }

    protected void assertCapped(Class<?> type, Integer max) {
        Document result = getOptions(type);
        Assertions.assertTrue(result.getBoolean("capped"));
        Assertions.assertEquals(max, result.get("max"));
        Assertions.assertEquals(1048576, result.get("size"));
    }

    protected void assertDocumentEquals(Object actual, Object expected) {
        assertDocumentEquals("", actual, expected);
    }

    protected void assertDocumentEquals(Object actual, Object expected, String message) {
        try {
            assertDocumentEquals("", actual, expected);
        } catch (AssertionError error) {
            Assertions.fail(message);
        }
    }

    protected void assertLazy(Supplier<String> messageSupplier, Runnable assertion) {
        try {
            assertion.run();
        } catch (AssertionError error) {
            Assertions.fail(messageSupplier.get(), error);
        }
    }

    protected void assertListEquals(Collection<?> actual, Collection<?> expected) {
        Assertions.assertEquals(expected.size(), actual.size());
        expected.forEach(
                d -> assertTrueLazy(actual.contains(coerceToLong(d)), () -> {
                    String actualString = actual.stream()
                            .map(Object::toString)
                            .collect(joining("\n\t", "actual list:\n\t", ""));
                    String expectedString = expected.stream()
                            .map(Object::toString)
                            .collect(joining("\n\t", "expected list:\n\t", ""));
                    return format("Lists do not match:\n%s \n%s", actualString, expectedString);
                }));
    }

    public void assertTrueLazy(boolean condition, Supplier<String> messageSupplier) {
        if (!condition) {
            Assertions.fail(messageSupplier.get());
        }
    }

    protected void checkForProxyTypes() {
        assumeTrue(proxyClassesPresent(), "Proxy classes are needed for this test");
    }

    protected void checkForReplicaSet() {
        assumeTrue(isReplicaSet(), "This test requires a replica set");
    }

    // -------------------------------------------------------------------------
    // Utilities
    // -------------------------------------------------------------------------

    protected void download(URL url, File file) throws IOException {
        LOG.info("Downloading zip data set to " + file);
        try (var inputStream = url.openStream(); var outputStream = new FileOutputStream(file)) {
            byte[] read = new byte[49152];
            int count;
            while ((count = inputStream.read(read)) != -1) {
                outputStream.write(read, 0, count);
            }
        }
    }

    public void installData() {
        File file = new File("zips.json");
        try {
            if (!file.exists()) {
                file = new File("target/zips.json");
                if (!file.exists()) {
                    download(new URL("https://media.mongodb.org/zips.json"), file);
                }
            }
            MongoCollection<Document> zips = getDatabase().getCollection("zipcodes");
            if (zips.countDocuments() == 0) {
                LOG.info("Count is 0.  (Re)installing sample data");
                MongoCollection<Document> zipcodes = getDatabase().getCollection("zipcodes");
                zipcodes.drop();
                zipcodes.insertMany(
                        lines(file.toPath())
                                .map(Document::parse)
                                .collect(toList()));
            }
        } catch (Exception e) {
            LOG.error(e.getMessage(), e);
        }
        assumeTrue(file.exists(), "Failed to process media files");
    }

    public static <T> T walk(Map map, List<String> steps) {
        Object value = map;
        for (String step : steps) {
            if (value instanceof Map) {
                value = ((Map<?, ?>) value).get(step);
            }
        }
        return (T) value;
    }

    protected int count(MongoCursor<?> cursor) {
        int count = 0;
        while (cursor.hasNext()) {
            cursor.next();
            count++;
        }
        return count;
    }

    protected int count(Iterator<?> iterator) {
        int count = 0;
        while (iterator.hasNext()) {
            count++;
            iterator.next();
        }
        return count;
    }

    protected <T> T fromDocument(Class<T> type, Document document) {
        Class<T> aClass = type;
        Mapper mapper = getMapper();
        EntityModel model = mapper.mapEntity(type);
        String key = model != null ? model.discriminatorKey() : mapper.getConfig().discriminatorKey();
        if (document.containsKey(key)) {
            aClass = mapper.getClass(document.getString(key));
        }
        DocumentReader reader = new DocumentReader(document, getMapper().getConversions());
        return getDs().getCodecRegistry()
                .get(aClass)
                .decode(reader, DecoderContext.builder().build());
    }

    protected MongoCollection<Document> getDocumentCollection(Class<?> type) {
        return getDatabase().getCollection(getMapper().getEntityModel(type).collectionName());
    }

    protected List<Document> getIndexInfo(Class<?> clazz) {
        return getDs().getCollection(clazz).listIndexes().into(new ArrayList<>());
    }

    @NonNull
    protected Document getOptions(Class<?> type) {
        String collection = getMapper().getEntityModel(type).collectionName();
        Document result = getDatabase().runCommand(new Document("listCollections", 1.0)
                .append("filter", new Document("name", collection)));
        Document cursor = (Document) result.get("cursor");
        return (Document) cursor.getList("firstBatch", Document.class)
                .get(0)
                .get("options");
    }

    protected void insert(String collectionName, List<Document> list) {
        MongoCollection<Document> collection = getDatabase().getCollection(collectionName);
        collection.deleteMany(new Document());
        if (!list.isEmpty()) {
            InsertManyResult insertManyResult = collection.insertMany(list);
            Assertions.assertEquals(list.size(), insertManyResult.getInsertedIds().size());
        }
    }

    protected List<Document> removeIds(List<Document> documents) {
        return documents.stream()
                .peek(d -> removeId(d))
                .collect(toList());
    }

    private static Object removeId(Document d) {
        Object doc = d.remove("_id");
        d.values().forEach(v -> {
            if (v instanceof Document document) {
                removeId(document);
            } else if (v instanceof List<?> list) {
                list.forEach(e -> {
                    if (e instanceof Document document) {
                        removeId(document);
                    }
                });
            }
        });
        return doc;
    }

    protected Document toDocument(Object entity) {
        final Class<?> type = getMapper().getEntityModel(entity.getClass()).getType();
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        ((Codec) getDs().getCodecRegistry().get(type)).encode(writer, entity, EncoderContext.builder().build());
        return writer.getDocument();
    }

    protected void toFile(String name, List<Document> pipeline) {
        try (var writer = new PrintWriter("target/%s.json".formatted(name))) {
            writer.println(toJson(pipeline));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    protected String toJson(Document document) {
        return document.toJson(TemplatedTestBase.JSON_WRITER_SETTINGS, getDatabase().getCodecRegistry().get(Document.class));
    }

    protected String toJson(List<Document> pipeline) {
        return pipeline.stream()
                .map(d -> d.toJson(TemplatedTestBase.JSON_WRITER_SETTINGS, getDatabase().getCodecRegistry().get(Document.class)))
                .collect(joining("\n, ", "[\n", "\n]"));
    }

    protected String toString(Document document) {
        return document.toJson(getDs().getCodecRegistry().get(Document.class));
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private void assertDocumentEquals(String path, Object actual, Object expected) {
        assertSameNullity(path, expected, actual);
        if (expected == null) {
            return;
        }
        if (expected instanceof Document document) {
            document.entrySet()
                    .forEach(entry -> {
                        final String key = entry.getKey();
                        Object actualValue = ((Document) actual).get(key);
                        Object expectedValue = entry.getValue();
                        assertDocumentEquals(append(path, key), actualValue, expectedValue);
                    });
        } else if (expected instanceof List list) {
            List copy = new ArrayList<>((List) actual);
            Object o;
            for (int i = 0; i < list.size(); i++) {
                o = list.get(i);
                boolean found = false;
                final Iterator other = copy.iterator();
                String newPath = null;
                while (!found && other.hasNext()) {
                    try {
                        newPath = format("%s[%d]", path, i);
                        assertDocumentEquals(newPath, other.next(), o);
                        other.remove();
                        found = true;
                    } catch (AssertionError ignore) {
                    }
                }
                if (!found) {
                    Assertions.fail("mismatch found at %s.\n\tactual = %s,\n\texpected = %s".formatted(newPath, actual, expected));
                }
            }
        } else {
            Assertions.assertEquals(coerceToLong(expected), coerceToLong(actual),
                    format("mismatch found at %s:%n%s vs %s", path, expected, actual));
        }
    }

    @NotNull
    private static String append(String path, String key) {
        return path.isEmpty() ? key : path + "." + key;
    }

    public static Object coerceToLong(Object object) {
        return object instanceof Integer ? ((Integer) object).longValue() : object;
    }

    private void assertSameNullity(String path, Object expected, Object actual) {
        if (expected == null && actual != null
                || actual == null && expected != null) {
            Assertions.assertEquals(expected, actual, format("mismatch found at %s:%n%s vs %s", path, expected, actual));
        }
    }

    public static class ZDTCodecProvider implements CodecProvider {
        @Override
        @SuppressWarnings("unchecked")
        public <T> Codec<T> get(Class<T> clazz, CodecRegistry registry) {
            if (clazz.equals(ZonedDateTime.class)) {
                return (Codec<T>) new ZonedDateTimeCodec();
            }
            return null;
        }
    }
}
