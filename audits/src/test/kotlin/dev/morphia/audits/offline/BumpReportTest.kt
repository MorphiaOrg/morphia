package dev.morphia.audits.offline

import dev.morphia.audits.coverage.AuditJson
import dev.morphia.audits.extraction.BlockRole
import dev.morphia.audits.extraction.MissingScenario
import dev.morphia.audits.extraction.SourceBlock
import dev.morphia.audits.publish.BumpRecord
import dev.morphia.audits.publish.BumpReport
import dev.morphia.audits.publish.Finding
import dev.morphia.audits.publish.FindingType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BumpReportTest {
    private val record =
        BumpRecord(
            docs = "d".repeat(40),
            previous = "p".repeat(40),
            base = "b".repeat(40),
            empty = false,
            tests = "failed",
            milestone = "3.0.0",
        )

    private fun missing(key: String, line: String) = MissingScenario(key, line)

    private fun body(
        extraction: String = "",
        before: List<MissingScenario> = emptyList(),
        after: List<MissingScenario> = emptyList(),
        findings: List<Finding> = emptyList(),
    ) =
        BumpReport.body(
            record,
            mapOf("examples.owned" to 3),
            extraction,
            before,
            after,
            findings,
            "https://github.com/o/r/actions/runs/1",
        )

    /**
     * [markdown] with its code spans removed, by CommonMark's rule: a span closes at the next run
     * of backticks of the same length.
     */
    private fun outsideSpans(markdown: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < markdown.length) {
            if (markdown[i] != '`') {
                out.append(markdown[i++])
                continue
            }
            var run = 0
            while (i + run < markdown.length && markdown[i + run] == '`') run++
            val open = i + run
            var j = open
            var close = -1
            while (j < markdown.length) {
                if (markdown[j] == '`') {
                    var k = 0
                    while (j + k < markdown.length && markdown[j + k] == '`') k++
                    if (k == run) {
                        close = j
                        break
                    }
                    j += k
                } else j++
            }
            if (close < 0) {
                out.append(markdown, i, open)
                i = open
            } else i = close + run
        }
        return out.toString()
    }

    @Test
    fun needsAttentionListsNewAndChangedMissingLines() {
        val extraction =
            "Wrote 1 scenarios\nNOT EXTRACTED q/f/gt \"A\": the override matches no example on the page"
        assertEquals(
            listOf(
                "NOT EXTRACTED q/f/gt \"A\": the override matches no example on the page",
                "y",
                "z",
            ),
            BumpReport.needsAttention(
                listOf(missing("a", "x"), missing("c", "same")),
                listOf(missing("a", "y"), missing("b", "z"), missing("c", "same")),
                extraction,
            ),
        )
    }

    @Test
    fun unchangedMissingLinesAreNotListed() {
        val same = listOf(missing("a", "x"))
        assertEquals(
            emptyList<String>(),
            BumpReport.needsAttention(same, same, "Wrote 0 scenarios"),
        )
    }

    @Test
    fun docsTextIsInert() {
        listOf(
                "@octocat Fixes #12",
                "a `tick` @octocat Fixes #12",
                "a``@octocat``b Fixes #12",
                "`@octocat Fixes #12`",
                "``@octocat`` Fixes #12 `",
            )
            .forEach { text ->
                val markdown =
                    body(
                        extraction =
                            "NOT EXTRACTED q/f/gt \"$text\": the override matches no example on the page",
                        after = listOf(missing("k", "q/f/gt \"$text\": UNOWNED")),
                        findings =
                            listOf(
                                Finding(
                                    "NEW_EXAMPLE:k",
                                    FindingType.NEW_EXAMPLE,
                                    "Cover the documented \$gt example \"$text\"",
                                    "",
                                )
                            ),
                    )
                val outside = outsideSpans(markdown)
                assertFalse("@octocat" in outside, "$text\n$markdown")
                assertFalse("#12" in outside, "$text\n$markdown")
            }
    }

    @Test
    fun aMultilineExtractionErrorStaysInert() {
        // An extraction error can carry the docs' own newlines; a continuation line that looks
        // like a count line must not be copied out of its span.
        val markdown =
            body(
                extraction =
                    "Wrote 2 scenarios\nNOT EXTRACTED q/f/gt \"A\": collection c\n" +
                        "Wrote @octocat Fixes #12\nRefreshed 1 scenarios whose source changed"
            )
        val outside = outsideSpans(markdown)
        assertFalse("@octocat" in outside, markdown)
        assertFalse("#12" in outside, markdown)
        assertTrue(
            "Wrote 2 scenarios; Refreshed 1 scenarios whose source changed." in markdown,
            markdown,
        )
    }

    @Test
    fun aMultilineExtractionErrorKeepsItsDetail() {
        val extraction =
            "Wrote 2 scenarios\nNOT EXTRACTED q/f/gt \"A\": first line\n  second line\n" +
                "NOT EXTRACTED q/f/gt \"B\": one line\nRefreshed 1 scenarios whose source changed\n" +
                "5 documented examples have no scenario or exclusion"
        assertEquals(
            listOf(
                "NOT EXTRACTED q/f/gt \"A\": first line second line",
                "NOT EXTRACTED q/f/gt \"B\": one line",
            ),
            BumpReport.needsAttention(emptyList(), emptyList(), extraction),
        )
    }

    @Test
    fun theBodyLinksTheCompareView() {
        val markdown = body()
        assertTrue(
            "https://github.com/mongodb/docs/compare/${"p".repeat(40)}...${"d".repeat(40)}" in
                markdown,
            markdown,
        )
        assertTrue("https://github.com/o/r/actions/runs/1" in markdown, markdown)
    }

    @Test
    fun missingScenariosRoundTrip() {
        val list =
            listOf(
                MissingScenario("a", "line a"),
                MissingScenario(
                    "b",
                    "line b",
                    page = "q/f/gt",
                    title = "T",
                    category = "UNOWNED",
                    detail = "d",
                    blocks = listOf(SourceBlock(BlockRole.ACTION, "db.c.find()", "s".repeat(64))),
                ),
            )
        assertEquals(
            list,
            AuditJson.missingScenarios(AuditJson.write(BumpReport.missingReport(list))),
        )
    }
}
