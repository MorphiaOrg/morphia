package dev.morphia.rewrite.recipes.test.apidrift;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import dev.morphia.rewrite.recipes.test.QueryDatastoreUpgradeTest;

import org.junit.jupiter.api.Test;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.Recipe;
import org.openrewrite.Result;
import org.openrewrite.SourceFile;
import org.openrewrite.config.Environment;
import org.openrewrite.config.YamlResourceLoader;
import org.openrewrite.internal.InMemoryLargeSourceSet;
import org.openrewrite.java.JavaParser;

import static dev.morphia.rewrite.recipes.RewriteUtils.findMorphiaDependencies;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Applies the shipped {@code UpgradeToMorphia30} recipe and the generated YAML to the call sites that
 * {@code rewrite/bin/gen_migration.py} writes, and saves each result next to them for
 * {@code gen_migration.py coverage} to score. It only runs when {@code rewrite/bin/api-drift} passes the
 * {@value #DIR_PROPERTY} and {@value #BASELINE_PROPERTY} system properties; a normal build skips it.
 */
public class ApiDriftCoverageTest {
    static final String DIR_PROPERTY = "api-drift.generated";
    static final String BASELINE_PROPERTY = "api-drift.baseline";

    @Test
    public void applyRecipes() throws Exception {
        String dir = System.getProperty(DIR_PROPERTY);
        assumeTrue(dir != null && !dir.isBlank(), "set -D" + DIR_PROPERTY + " (rewrite/bin/api-drift does)");
        Path generatedDir = Path.of(dir);
        String baseline = System.getProperty(BASELINE_PROPERTY);
        if (baseline == null || baseline.isBlank()) {
            throw new IllegalStateException("set -D" + BASELINE_PROPERTY + " to the release the call sites target");
        }

        Path yml = generatedDir.resolve("rewrite-generated.yml");
        Recipe generated;
        try (InputStream in = Files.newInputStream(yml)) {
            generated = Environment.builder()
                    .load(new YamlResourceLoader(in, yml.toUri(), new Properties()))
                    .build()
                    .activateRecipes("dev.morphia.UpgradeToMorphia30.Generated");
        }
        Set<Path> classpath = baselineClasspath(baseline);
        apply(generatedDir, classpath, QueryDatastoreUpgradeTest.upgradeRecipe(), "existing");
        apply(generatedDir, classpath, generated, "generated");
    }

    /**
     * Pins the old side to the baseline release revapi compares against: findMorphiaDependencies() takes the newest
     * local pre-3.0 morphia-core, which may be a snapshot.
     */
    private static Set<Path> baselineClasspath(String baseline) {
        Path core = Path.of(System.getProperty("user.home"),
                ".m2/repository/dev/morphia/morphia/morphia-core/%s/morphia-core-%s.jar".formatted(baseline, baseline));
        if (!Files.exists(core)) {
            throw new IllegalStateException("missing " + core
                    + "; run: ./mvnw dependency:get -Dartifact=dev.morphia.morphia:morphia-core:" + baseline);
        }
        Set<Path> classpath = new LinkedHashSet<>();
        classpath.add(core);
        findMorphiaDependencies().stream()
                .filter(path -> !path.getFileName().toString().startsWith("morphia-core"))
                .forEach(classpath::add);
        return classpath;
    }

    private static void apply(Path generatedDir, Set<Path> classpath, Recipe recipe, String label) throws Exception {
        String source = Files.readString(generatedDir.resolve("CallSites.java"));
        InMemoryExecutionContext ctx = new InMemoryExecutionContext(Throwable::printStackTrace);
        List<SourceFile> sources = JavaParser.fromJavaVersion()
                .classpath(classpath)
                .build()
                .parse(ctx, source)
                .toList();
        String after = source;
        for (Result result : recipe.run(new InMemoryLargeSourceSet(sources), ctx).getChangeset().getAllResults()) {
            after = result.getAfter().printAll();
        }
        Files.writeString(generatedDir.resolve("CallSites." + label + ".java"), after);
    }
}
