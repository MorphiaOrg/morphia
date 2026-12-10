package util.operators;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OperatorCatalogTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String MANUAL = "https://www.mongodb.com/docs/manual/";

    @TempDir
    Path root;

    private static Map<String, Object> page(String token, String context, String page, String id, String testClass) {
        return Map.of("id", id, "page", page,
                "destination", Map.of("testClass", testClass),
                "scope", Map.of("capability", Map.of("key", Map.of("token", token, "context", context))));
    }

    private OperatorCatalog catalog(String overrides, Map<String, Object>... pages) throws IOException {
        Path plan = root.resolve("scenario-plan.json");
        MAPPER.writeValue(plan.toFile(), Map.of("pages", List.of(pages)));
        return new OperatorCatalog(plan, new ByteArrayInputStream(overrides.getBytes(StandardCharsets.UTF_8)), root);
    }

    private void test(String path) throws IOException {
        Path file = root.resolve("core/src/test/java/dev/morphia/test/" + path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "");
    }

    private static TagUse use(OperatorType type, String operator, String label) {
        return new TagUse(type, operator, new Member(label, label.replace('#', '/') + ".html"), false);
    }

    private static JsonNode row(JsonNode data, OperatorType type, String operator) {
        for (JsonNode row : data.path("types").path(type.key())) {
            if (row.path("operator").asText().equals(operator)) {
                return row;
            }
        }
        throw new AssertionError(operator + " not found");
    }

    @Test
    void manualPagesAndTestsComeFromThePlanForTheTypesContexts() throws IOException {
        test("aggregation/expressions/TestMaxN.java");
        test("aggregation/expressions/TestMaxNWindow.java");
        test("query/updates/TestMax.java");
        OperatorCatalog catalog = catalog("{}",
                page("$maxN", "WINDOW_FUNCTION", "reference/mql/window-functions/maxN.txt", "aggregation/expressions/maxN-window",
                        "TestMaxNWindow"),
                page("$maxN", "GROUP_ACCUMULATOR", "reference/operator/aggregation/maxN.txt", "aggregation/expressions/maxN",
                        "TestMaxN"),
                page("$maxN", "AGGREGATION_EXPRESSION", "reference/expression/maxN.txt", "aggregation/expressions/maxN-array-element",
                        "TestMaxNArrayElement"),
                page("$max", "UPDATE_OPERATOR", "reference/operator/update/max.txt", "query/updates/max", "TestMax"));

        JsonNode data = MAPPER.readTree(catalog.build(List.of(
                use(OperatorType.EXPRESSIONS, "$maxN", "AccumulatorExpressions#maxN(Object,Object)"),
                use(OperatorType.UPDATES, "$max", "UpdateOperators#max(String,Object)")), "3.0.0", "abc123"));

        assertEquals(List.of(), catalog.errors());
        JsonNode maxN = row(data, OperatorType.EXPRESSIONS, "$maxN");
        assertEquals(MAPPER.readTree("""
                [{"context": "accumulator", "url": "%1$sreference/operator/aggregation/maxN/"},
                 {"context": "expression", "url": "%1$sreference/expression/maxN/"},
                 {"context": "window", "url": "%1$sreference/mql/window-functions/maxN/"}]""".formatted(MANUAL)),
                maxN.path("manual"));
        // TestMaxNArrayElement doesn't exist, so it isn't linked
        assertEquals(MAPPER.readTree("""
                ["core/src/test/java/dev/morphia/test/aggregation/expressions/TestMaxN.java",
                 "core/src/test/java/dev/morphia/test/aggregation/expressions/TestMaxNWindow.java"]"""),
                maxN.path("tests"));
        assertEquals("core/src/test/java/dev/morphia/test/query/updates/TestMax.java",
                row(data, OperatorType.UPDATES, "$max").path("tests").get(0).asText());
        assertEquals("3.0.0", data.path("version").asText());
        assertEquals("abc123", data.path("commit").asText());
        assertEquals(OperatorCatalog.SCHEMA_VERSION, data.path("schemaVersion").asInt());
    }

    @Test
    void anOperatorThePlanDocumentsOnlyForAnotherTypeIsAnError() throws IOException {
        OperatorCatalog catalog = catalog("{}",
                page("$sort", "PIPELINE_STAGE", "reference/operator/aggregation/sort.txt", "aggregation/stages/sort", "TestSort"));

        catalog.build(List.of(use(OperatorType.EXPRESSIONS, "$sort", "Sort")), "3.0.0", "abc123");

        assertEquals(List.of("expressions $sort has no manual page for its type in the scenario plan; fix the tag, or add it to "
                + "operator-overrides.json"), catalog.errors());
    }

    @Test
    void aTestsOnlyOverrideKeepsThePlansManualPages() throws IOException {
        test("query/updates/TestSet.java");
        test("TestUpdateOperations.java");
        OperatorCatalog catalog = catalog("{\"updates\": {\"$set\": {\"tests\": [\"TestUpdateOperations.java\"]}}}",
                page("$set", "UPDATE_OPERATOR", "reference/operator/update/set.txt", "query/updates/set", "TestSet"));

        JsonNode data = MAPPER.readTree(catalog.build(List.of(use(OperatorType.UPDATES, "$set", "UpdateOperators#set(String,Object)")),
                "3.0.0", "abc123"));

        assertEquals(List.of(), catalog.errors());
        JsonNode set = row(data, OperatorType.UPDATES, "$set");
        assertEquals(MANUAL + "reference/operator/update/set/", set.path("manual").get(0).path("url").asText());
        assertEquals(MAPPER.readTree("""
                ["core/src/test/java/dev/morphia/test/TestUpdateOperations.java",
                 "core/src/test/java/dev/morphia/test/query/updates/TestSet.java"]"""), set.path("tests"));
    }

    @Test
    void anOperatorNobodyDocumentsIsAnError() throws IOException {
        OperatorCatalog catalog = catalog("{}");

        catalog.build(List.of(use(OperatorType.STAGES, "$projection", "Projection")), "3.0.0", "abc123");

        assertEquals(List.of("stages $projection has no manual page for its type in the scenario plan; fix the tag, or add it to "
                + "operator-overrides.json"), catalog.errors());
    }

    @Test
    void overridesReplaceTheManualAndAddTests() throws IOException {
        test("TestUpdateOperations.java");
        OperatorCatalog catalog = catalog("""
                {"updates": {"$dec": {"manual": ["%sreference/operator/update/inc/"], "tests": ["TestUpdateOperations.java"]}},
                 "filters": {"$comment": {"manual": []}}}""".formatted(MANUAL));

        JsonNode data = MAPPER.readTree(catalog.build(List.of(
                use(OperatorType.UPDATES, "$dec", "UpdateOperators#dec(String)"),
                use(OperatorType.FILTERS, "$comment", "Filters#comment(String)")), "3.0.0", "abc123"));

        assertEquals(List.of(), catalog.errors());
        JsonNode dec = row(data, OperatorType.UPDATES, "$dec");
        assertEquals(MANUAL + "reference/operator/update/inc/", dec.path("manual").get(0).path("url").asText());
        assertEquals("core/src/test/java/dev/morphia/test/TestUpdateOperations.java", dec.path("tests").get(0).asText());
        assertTrue(row(data, OperatorType.FILTERS, "$comment").path("manual").isEmpty());
    }

    @Test
    void anOverrideNothingIsTaggedWithIsAnError() throws IOException {
        OperatorCatalog catalog = catalog("{\"filters\": {\"$uniqueDocs\": {\"manual\": []}}}");

        catalog.build(List.of(), "3.0.0", "abc123");

        assertEquals(List.of("operator-overrides.json lists filters $uniqueDocs, which nothing is tagged with"), catalog.errors());
    }

    @Test
    void typeTagsAreListedWithTheOtherMembers() throws IOException {
        OperatorCatalog catalog = catalog("{}",
                page("$group", "PIPELINE_STAGE", "reference/operator/aggregation/group.txt", "aggregation/stages/group", "TestGroup"));
        List<TagUse> uses = List.of(
                new TagUse(OperatorType.STAGES, "$group", new Member("Group", "Group.html"), true),
                use(OperatorType.STAGES, "$group", "Group#group()"));

        JsonNode members = row(MAPPER.readTree(catalog.build(uses, "3.0.0", "abc123")), OperatorType.STAGES, "$group").path("members");

        assertEquals(MAPPER.readTree("""
                [{"label": "Group", "javadoc": "Group.html"}, {"label": "Group#group()", "javadoc": "Group/group().html"}]"""),
                members);
    }

    @Test
    void outputIsStable() throws IOException {
        OperatorCatalog catalog = catalog("{}",
                page("$gt", "QUERY_PREDICATE", "reference/operator/query/gt.txt", "query/filters/gt", "TestGt"),
                page("$and", "QUERY_PREDICATE", "reference/operator/query/and.txt", "query/filters/and", "TestAnd"));
        List<TagUse> uses = List.of(
                use(OperatorType.FILTERS, "$gt", "Filters#gt(String,Object)"),
                use(OperatorType.FILTERS, "$and", "Filters#and(Filter...)"),
                use(OperatorType.FILTERS, "$gt", "Filters#gt(Object)"));

        String first = catalog.build(uses, "3.0.0", "abc123");
        String second = catalog.build(List.of(uses.get(2), uses.get(1), uses.get(0)), "3.0.0", "abc123");

        assertEquals(first, second);
        assertTrue(first.endsWith("}\n"));
        // fixed key order, not Map.of()'s, which changes from one JVM to the next
        assertTrue(Pattern.compile("\"label\" : \"Filters#and\\(Filter\\.\\.\\.\\)\",\\s+\"javadoc\"").matcher(first).find(),
                first);
        JsonNode filters = MAPPER.readTree(first).path("types").path("filters");
        assertEquals("$and", filters.get(0).path("operator").asText());
        assertEquals("Filters#gt(Object)", filters.get(1).path("members").get(0).path("label").asText());

        Path output = root.resolve("out/operators.json");
        OperatorCatalog.write(first, output);
        assertEquals(first, Files.readString(output));
    }
}
