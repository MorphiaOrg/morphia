package util.operators;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Builds the operator reference data the docs render: for each tagged operator, its manual pages, the public API that
 * builds it, and its tests.
 * <p>
 * Manual pages and test classes come from the audits module's scenario plan, which maps every documented operator page
 * to its operator, its context (an expression, an accumulator, a window function, ...) and its test class. Operators
 * the plan doesn't cover (system variables, Atlas-only stages, operators without a manual page) must be listed in
 * {@code operator-overrides.json}, so a misspelled tag fails the build instead of publishing a broken link.
 */
public class OperatorCatalog {
    /** The version of the data file's layout. */
    public static final int SCHEMA_VERSION = 1;

    private static final String MANUAL = "https://www.mongodb.com/docs/manual/";
    private static final String TESTS = "core/src/test/java/dev/morphia/test/";

    private final ObjectMapper mapper = new ObjectMapper();
    private final List<String> errors = new ArrayList<>();
    private final Map<String, List<PlanPage>> plan = new TreeMap<>();
    private final JsonNode overrides;
    private final Path rootDirectory;

    private record PlanPage(String context, String url, String test) {
    }

    /**
     * @param scenarioPlan  the audits module's scenario plan
     * @param overrides     the overrides for operators the plan doesn't cover
     * @param rootDirectory the repository root, which test paths are relative to
     * @throws IOException if a file can't be read
     */
    public OperatorCatalog(Path scenarioPlan, InputStream overrides, Path rootDirectory) throws IOException {
        this.rootDirectory = rootDirectory;
        this.overrides = mapper.readTree(overrides);
        for (JsonNode page : mapper.readTree(scenarioPlan.toFile()).path("pages")) {
            JsonNode key = page.path("scope").path("capability").path("key");
            String id = page.path("id").asText();
            String testPackage = id.substring(0, id.lastIndexOf('/') + 1);
            String test = TESTS + testPackage + page.path("destination").path("testClass").asText() + ".java";
            plan.computeIfAbsent(key.path("token").asText(), k -> new ArrayList<>())
                    .add(new PlanPage(key.path("context").asText(), manualUrl(page.path("page").asText()), test));
        }
    }

    /**
     * @return the problems found while building; the data must not be published while there are any
     */
    public List<String> errors() {
        return errors;
    }

    private static String manualUrl(String page) {
        return MANUAL + page.replaceAll("\\.txt$", "") + "/";
    }

    /**
     * @param uses    every operator tag on the public API
     * @param version the version being built
     * @param commit  the commit being built, which test links point at
     * @return the data file's content
     * @throws IOException if it can't be serialized
     */
    public String build(List<TagUse> uses, String version, String commit) throws IOException {
        Map<String, Object> types = new LinkedHashMap<>();
        for (OperatorType type : OperatorType.values()) {
            types.put(type.key(), rows(type, uses));
        }
        checkUnusedOverrides(uses);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("schemaVersion", SCHEMA_VERSION);
        data.put("version", version);
        data.put("commit", commit);
        data.put("types", types);

        DefaultPrettyPrinter printer = new DefaultPrettyPrinter()
                .withObjectIndenter(new DefaultIndenter("  ", "\n"))
                .withArrayIndenter(new DefaultIndenter("  ", "\n"));
        return mapper.writer(printer).writeValueAsString(data) + "\n";
    }

    private List<Map<String, Object>> rows(OperatorType type, List<TagUse> uses) {
        Map<String, Set<Member>> members = new TreeMap<>();
        for (TagUse use : uses) {
            if (use.type() == type) {
                members.computeIfAbsent(use.operator(), k -> new TreeSet<>()).add(use.member());
            }
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        members.forEach((operator, tagged) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("operator", operator);
            row.put("manual", manual(type, operator));
            row.put("members", tagged.stream().map(m -> entry("label", m.label(), "javadoc", m.javadoc())).toList());
            row.put("tests", tests(type, operator));
            rows.add(row);
        });
        return rows;
    }

    private List<Map<String, String>> manual(OperatorType type, String operator) {
        JsonNode override = overrides.path(type.key()).path(operator);
        List<Map<String, String>> manual = new ArrayList<>();
        if (override.has("manual")) {
            for (JsonNode url : override.path("manual")) {
                manual.add(entry("url", url.asText()));
            }
            return manual;
        }
        Set<String> seen = new TreeSet<>();
        for (PlanPage page : planPages(type, operator)) {
            if (seen.add(page.url())) {
                manual.add(entry("context", type.contextLabel(page.context()), "url", page.url()));
            }
        }
        if (manual.isEmpty()) {
            // the plan lists only pages with runnable examples, so a real operator can be missing from it, but so is a
            // misspelled tag or one on the wrong kind of operator: make whoever adds it say which
            errors.add(String.format("%s %s has no manual page for its type in the scenario plan; fix the tag, or add it to "
                    + "operator-overrides.json", type.key(), operator));
        }
        return manual;
    }

    /**
     * Map.of() iterates in an order that changes from one JVM to the next, and the output must not.
     */
    private static Map<String, String> entry(String... keysAndValues) {
        Map<String, String> entry = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            entry.put(keysAndValues[i], keysAndValues[i + 1]);
        }
        return entry;
    }

    private List<String> tests(OperatorType type, String operator) {
        Set<String> tests = new TreeSet<>();
        planPages(type, operator).forEach(page -> tests.add(page.test()));
        overrides.path(type.key()).path(operator).path("tests").forEach(test -> tests.add(TESTS + test.asText()));
        if (operator.matches("\\$[A-Za-z].*")) {
            String name = operator.substring(1);
            tests.add(TESTS + type.testPackage() + "/Test" + Character.toUpperCase(name.charAt(0)) + name.substring(1) + ".java");
        }
        return tests.stream().filter(test -> Files.exists(rootDirectory.resolve(test))).toList();
    }

    private List<PlanPage> planPages(OperatorType type, String operator) {
        return plan.getOrDefault(operator, List.of()).stream()
                .filter(page -> type.contexts().contains(page.context()))
                .sorted(Comparator.comparing((PlanPage page) -> type.contextLabel(page.context())).thenComparing(PlanPage::url))
                .toList();
    }

    private void checkUnusedOverrides(List<TagUse> uses) {
        for (OperatorType type : OperatorType.values()) {
            overrides.path(type.key()).fieldNames().forEachRemaining(operator -> {
                if (uses.stream().noneMatch(use -> use.type() == type && use.operator().equals(operator))) {
                    errors.add(String.format("operator-overrides.json lists %s %s, which nothing is tagged with", type.key(), operator));
                }
            });
        }
    }

    /**
     * Writes the data, leaving the file untouched when its content hasn't changed.
     *
     * @param content the data
     * @param output  the file to write
     * @throws IOException if it can't be written
     */
    public static void write(String content, Path output) throws IOException {
        if (Files.exists(output) && Files.readString(output, StandardCharsets.UTF_8).equals(content)) {
            return;
        }
        Files.createDirectories(output.getParent());
        Files.writeString(output, content, StandardCharsets.UTF_8);
    }
}
