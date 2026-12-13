package dev.morphia.test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.lang.NonNull;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.codec.reader.DocumentReader;
import dev.morphia.query.MorphiaQuery;
import dev.morphia.query.Query;

import org.bson.Document;
import org.bson.codecs.DecoderContext;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static java.lang.Character.toLowerCase;
import static java.lang.String.format;
import static java.util.stream.Collectors.toList;
import static org.bson.json.JsonWriterSettings.builder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;

public abstract class TemplatedTestBase extends TestBase {
    private static final Logger LOG = LoggerFactory.getLogger(TemplatedTestBase.class);

    protected final ObjectMapper mapper = new ObjectMapper();

    public TemplatedTestBase() {
    }

    public TemplatedTestBase(MorphiaConfig config) {
        super(config);
    }

    public final String prefix() {
        String root = getClass().getSimpleName().substring(4);
        return toLowerCase(root.charAt(0)) + root.substring(1);
    }

    public void testPipeline(String serverVersion, String resourceNamed, boolean removeIds, boolean orderMatters,
            Function<Aggregation<Document>, Aggregation<Document>> pipeline) {
        String collection = "aggtest";
        checkMinServerVersion(serverVersion);
        var resourceName = discoverResourceName(new Exception().getStackTrace());
        loadData(collection, "data.json");

        List<Document> documents = runPipeline(resourceName, pipeline.apply(getDs().aggregate(collection)));

        List<Document> actual = removeIds ? removeIds(documents) : documents;
        List<Document> expected = loadExpected(resourceName);

        if (orderMatters) {
            assertEquals(expected, actual);
        } else {
            assertListEquals(actual, expected);
        }
    }

    public <D> void testQuery(MorphiaQuery<D> query, boolean orderMatters) {
        var resourceName = discoverResourceName(new Exception().getStackTrace());

        loadData(getDs().getCollection(query.getEntityClass()).getNamespace().getCollectionName(), "data.json");

        List<D> actual = runQuery(resourceName, query);

        List<D> expected = map(query.getEntityClass(), loadExpected(resourceName));

        if (orderMatters) {
            assertEquals(expected, actual);
        } else {
            assertListEquals(actual, expected);
        }
    }

    protected void loadData(String collection, String fileName) {
        var resourceName = discoverResourceName(new Exception().getStackTrace());
        insert(collection, loadJson(format("%s/%s/%s", prefix(), resourceName, fileName)));
    }

    protected @NotNull List<Document> loadExpected(String resourceName) {
        return loadJson(format("%s/%s/expected.json", prefix(), resourceName));
    }

    protected @NotNull <T> List<T> loadExpected(Class<T> type, String resourceName) {
        return loadJson(type, format("%s/%s/expected.json", prefix(), resourceName));
    }

    @NotNull
    protected List<Document> loadJson(String name) {
        List<Document> data = new ArrayList<>();
        InputStream stream = getClass().getResourceAsStream(name);
        if (stream == null) {
            fail(format("missing data file: src/test/resources/%s/%s", getClass().getPackageName().replace('.', '/'), name));
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream))) {
            while (reader.ready()) {
                data.add(Document.parse(reader.readLine()));
            }
        } catch (IOException e) {
            throw new RuntimeException(e.getMessage(), e);
        }
        return data;
    }

    @NotNull
    protected <T> List<T> loadJson(Class<T> type, String name) {
        List<T> data = new ArrayList<>();
        InputStream stream = getClass().getResourceAsStream(name);
        if (stream == null) {
            fail("missing data file: " + name);
        }
        ObjectMapper mapper = new ObjectMapper();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream))) {
            while (reader.ready()) {
                data.add(mapper.readValue(reader.readLine(), type));
            }
        } catch (IOException e) {
            throw new RuntimeException(e.getMessage(), e);
        }
        return data;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    protected List<Document> runPipeline(String pipelineTemplate, Aggregation<Document> aggregation) {
        String pipelineName = format("%s/%s/pipeline.json", prefix(), pipelineTemplate);
        try {
            List<Document> pipeline = ((AggregationImpl) aggregation).pipeline();

            InputStream stream = getClass().getResourceAsStream(pipelineName);
            if (stream == null) {
                fail(format("missing data file: src/test/resources/%s/%s",
                        getClass().getPackageName().replace('.', '/'),
                        pipelineName));
            }

            Iterator<Map<String, Object>> iterator = mapper.readValue(stream, List.class)
                    .iterator();
            for (Document stage : pipeline) {
                Object next = iterator.next();
                assertEquals(next, mapper.readValue(stage.toJson(), Map.class),
                        pipeline.stream()
                                .map(d -> d.toJson(builder()
                                        .indent(true)
                                        .build()))
                                .collect(Collectors.joining("\n", "[\n", "\n]")));
            }

            return aggregation.execute(Document.class).toList();
        } catch (IOException e) {
            throw new RuntimeException(e.getMessage(), e);
        }

    }

    @NonNull
    protected <D> List<D> runQuery(@NonNull String queryTemplate, @NonNull Query<D> query) {
        String queryName = format("%s/%s/query.json", prefix(), queryTemplate);
        try {

            InputStream stream = getClass().getResourceAsStream(queryName);
            assertNotNull(stream, "Could not find query template: " + queryName);
            Document expectedQuery;
            try (InputStreamReader reader = new InputStreamReader(stream)) {
                expectedQuery = Document.parse(new BufferedReader(reader).readLine());
            }

            assertDocumentEquals(((MorphiaQuery) query).toDocument(), expectedQuery);

            try (var cursor = query.iterator()) {
                return cursor.toList();
            }
        } catch (IOException e) {
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    private String discoverResourceName(StackTraceElement[] stackTrace) {
        String methodName = Arrays.stream(stackTrace)
                .filter(e -> isTestMethod(e))
                .findFirst()
                .get().getMethodName();
        if (methodName.startsWith("test")) {
            methodName = methodName.substring(4);
            methodName = methodName.substring(0, 1).toLowerCase() + methodName.substring(1);
        }
        return methodName;
    }

    private boolean isTestMethod(StackTraceElement element) {
        try {
            Class<?> klass = Class.forName(element.getClassName(), true, Thread.currentThread().getContextClassLoader());
            Method method = klass.getDeclaredMethod(element.getMethodName());

            return method.getAnnotation(Test.class) != null;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private <D> List<D> map(Class<D> entityClass, List<Document> documents) {
        var codec = getDs().getCodecRegistry().get(entityClass);

        DecoderContext context = DecoderContext.builder().build();
        return documents.stream()
                .map(document -> (D) codec.decode(new DocumentReader(document, getMapper().getConversions()), context))
                .collect(toList());
    }
}
