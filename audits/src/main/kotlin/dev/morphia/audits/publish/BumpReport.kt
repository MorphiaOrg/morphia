package dev.morphia.audits.publish

import dev.morphia.audits.extraction.MissingScenario

/**
 * What discovery hands the docs bump job, written last so its presence means discovery finished:
 * the new [docs] commit, the [previous] pin, the [base] commit the patch is against, whether the
 * patch is [empty], how core's operator [tests] went at head (`passed`, `failed` or `not-run`), and
 * the [milestone] the PR joins.
 */
data class BumpRecord(
    val schemaVersion: Int = 1,
    val docs: String,
    val previous: String,
    val base: String,
    val empty: Boolean,
    val tests: String,
    val milestone: String,
)

/** What `PublishMainKt missing` prints: the in-scope examples with no scenario or exclusion. */
data class MissingScenarioReport(val schemaVersion: Int = 1, val missing: List<MissingScenario>)

/** The docs bump PR's description, from one discovery run. */
object BumpReport {
    private val unextracted = Regex("""^NOT EXTRACTED .*$""")
    /**
     * Extraction's own count lines, matched whole: an error's continuation line can hold docs text
     * that merely starts the same way, and that must not leave its span.
     */
    private val counts =
        Regex("""^(Wrote \d+ scenarios|Refreshed \d+ scenarios whose source changed)$""")
    /** Extraction's last line, which ends a failure's record like any other of its own lines. */
    private val tally = Regex("""^\d+ documented examples have no scenario or exclusion$""")

    /**
     * Each `NOT EXTRACTED` record of [extraction], whole: a failure's detail can run over several
     * lines, which continue it until extraction's next line of its own.
     */
    private fun failures(extraction: String): List<String> {
        val records = mutableListOf<MutableList<String>>()
        var current: MutableList<String>? = null
        extraction
            .lines()
            .map { it.trim() }
            .forEach { line ->
                when {
                    unextracted.matches(line) ->
                        current = mutableListOf(line).also { records += it }
                    counts.matches(line) || tally.matches(line) -> current = null
                    line.isNotEmpty() -> current?.add(line)
                }
            }
        return records.map { it.joinToString(" ") }
    }

    fun missingReport(missing: List<MissingScenario>) = MissingScenarioReport(missing = missing)

    /**
     * What got worse at the new docs head: extraction's failures, then each missing-scenario entry
     * that is new or whose text changed since [before]. An entry that was already missing, the same
     * way, isn't the bump's doing.
     */
    fun needsAttention(
        before: List<MissingScenario>,
        after: List<MissingScenario>,
        extraction: String,
    ): List<String> {
        val was = before.associate { it.key to it.line }
        return (failures(extraction) + after.filter { was[it.key] != it.line }.map { it.line })
            .distinct()
    }

    fun body(
        record: BumpRecord,
        summary: Map<String, Int>,
        extraction: String,
        before: List<MissingScenario>,
        after: List<MissingScenario>,
        findings: List<Finding>,
        runUrl: String?,
    ): String = buildString {
        val compare = "https://github.com/mongodb/docs/compare/${record.previous}...${record.docs}"
        appendLine(
            "Moves the operator docs pin from mongodb/docs `${record.previous.take(10)}` to " +
                "`${record.docs.take(10)}` ([compare]($compare)), with the inventory and scenarios " +
                "extraction wrote at the new commit."
        )
        appendLine()
        appendLine("| Measure | Count |")
        appendLine("| --- | --- |")
        summary.toSortedMap().forEach { (key, value) -> appendLine("| $key | $value |") }
        extraction
            .lines()
            .map { it.trim() }
            .filter { counts.matches(it) }
            .takeIf { it.isNotEmpty() }
            ?.let {
                appendLine()
                appendLine(it.joinToString("; ") + ".")
            }
        appendLine()
        appendLine("## Needs attention")
        appendLine()
        list(needsAttention(before, after, extraction))
        appendLine("## New examples")
        appendLine()
        list(findings.filter { it.type == FindingType.NEW_EXAMPLE }.map { it.title })
        append("Operator tests at head: **${record.tests}** (run on `${record.base.take(10)}`)")
        appendLine(runUrl?.let { ". [The run]($it)." } ?: ".")
        appendLine()
        appendLine("This branch is regenerated each Monday until someone pushes to it.")
    }

    private fun StringBuilder.list(lines: List<String>) {
        if (lines.isEmpty()) appendLine("Nothing.")
        lines.forEach { appendLine("- ${span(it)}") }
        appendLine()
    }

    /**
     * [text] as a code span, so text from the docs can't mention a user or reference an issue: the
     * delimiter is longer than any run of backticks inside it, and padding keeps a leading or
     * trailing backtick inside.
     */
    fun span(text: String): String {
        val flat = text.replace(Regex("""\s*\R\s*"""), " ")
        val longest = Regex("`+").findAll(flat).maxOfOrNull { it.value.length } ?: 0
        val fence = "`".repeat(longest + 1)
        return "$fence $flat $fence"
    }
}
