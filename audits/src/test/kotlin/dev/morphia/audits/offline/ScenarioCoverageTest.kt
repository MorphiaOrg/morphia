package dev.morphia.audits.offline

import com.fasterxml.jackson.databind.ObjectMapper
import dev.morphia.audits.coverage.AuditJson
import dev.morphia.audits.extraction.Coverage
import dev.morphia.audits.extraction.DocumentedExamples
import dev.morphia.audits.extraction.MissingReport
import dev.morphia.audits.extraction.Overrides
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * The audit's completeness checks, against the committed inventory, overrides, scenarios and tests.
 * They need no docs checkout: extraction recorded what the pages hold.
 */
class ScenarioCoverageTest {
    private val root: Path =
        generateSequence(Path.of("").toAbsolutePath()) { it.parent }
            .first { Files.isDirectory(it.resolve("core/src/test/resources")) }

    private val overrides = AuditJson.overrides(Files.readString(root.resolve(Overrides.PATH)))

    @Test
    fun overridesAreReviewable() {
        assertEquals(emptyList<String>(), Overrides.problems(overrides))
    }

    /**
     * The committed inventory is extraction's output at the pinned docs commit. A pin moved without
     * re-extracting, or an inventory extracted elsewhere, would leave overrides and scenarios
     * checked against a revision nobody named.
     */
    @Test
    fun theInventoryIsAtThePin() {
        val pin =
            ObjectMapper()
                .readTree(root.resolve("audits/config/manual-baseline-sources.json").toFile())
                .path("revision")
                .asText()
        val inventory =
            AuditJson.exampleInventory(Files.readString(root.resolve(DocumentedExamples.PATH)))
        assertEquals(
            pin,
            inventory.commit,
            "The docs pin is $pin but ${DocumentedExamples.PATH} was extracted at " +
                "${inventory.commit}; run `make -C audits extract` after moving the pin.",
        )
    }

    @Test
    fun overrideRulesAreCoresRules() {
        val source =
            Files.readString(root.resolve("core/src/test/java/dev/morphia/test/FormRules.java"))
        val rules =
            Regex("""enum Rule \{([^}]*)\}""")
                .find(source)!!
                .groupValues[1]
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        assertEquals(rules, Overrides.RULES)
    }

    /**
     * Every in-scope documented example has a scenario, or a reviewed exclusion. Every missing one
     * is listed on every run by category, with guidance and its source blocks, in
     * `audits/target/missing-scenarios.md` and `.json`.
     */
    @Test
    fun everyExampleHasAScenario() {
        val inventory =
            AuditJson.exampleInventory(Files.readString(root.resolve(DocumentedExamples.PATH)))
        val missing = Coverage.missingScenarios(root, inventory, overrides)
        val groups = MissingReport.groups(root, inventory, overrides)
        val report = root.resolve("audits/target/missing-scenarios.json")
        Files.createDirectories(report.parent)
        Files.writeString(report, AuditJson.write(groups) + "\n")
        val markdown = root.resolve("audits/target/missing-scenarios.md")
        Files.writeString(markdown, MissingReport.markdown(groups))
        println(MissingReport.summary(groups) + "Report: $markdown and $report")
        assertEquals(
            emptyList<String>(),
            missing,
            "${missing.size} documented examples have no scenario. Fix the reader, or exclude the " +
                "example in ${Overrides.PATH} with a reason.",
        )
    }

    /**
     * Every scenario has its test or a baseline entry. Every untested scenario is listed on every
     * run, in `audits/target/untested-scenarios.json` and the printed summary, not only the new
     * ones.
     */
    @Test
    fun everyScenarioHasItsTestOrABaselineEntry() {
        val baseline = AuditJson.untested(Files.readString(root.resolve(Coverage.UNTESTED)))
        val (untested, problems) = Coverage.baseline(Coverage.untested(root), baseline)
        val queue = root.resolve("audits/target/untested-scenarios.json")
        Files.createDirectories(queue.parent)
        Files.writeString(queue, AuditJson.write(untested) + "\n")
        println(Coverage.summary(untested) + "Work queue: $queue")
        assertEquals(emptyList<String>(), problems)
    }
}
