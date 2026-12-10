package dev.morphia.audits.offline

import dev.morphia.audits.extraction.ScenarioPlans
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class ScenarioPlansTest {
    @TempDir lateinit var directory: Path

    /** A window function's page, as the docs moved `$denseRank` to it, and an accumulator's. */
    private fun pages() =
        ParsedPages(directory).apply {
            pageAt("reference/mql/window-functions/denseRank.txt") {
                node(
                    "root",
                    children = listOf(section("\$denseRank", target("window", "\$denseRank"))),
                )
            }
            pageAt("reference/expression/maxN.txt") {
                node(
                    "root",
                    children =
                        listOf(
                            section(
                                "\$maxN",
                                target("expression", "\$maxN"),
                                section("Examples", code("db.c.aggregate([])")),
                            )
                        ),
                )
            }
        }

    @Test
    fun aPageTakesTheNameItsPlanRuleGivesIt() {
        val (_, document) = pages().build()
        val unplanned = ScenarioPlans.operatorPages(document).associateBy { it.page.id }
        assertEquals(
            "aggregation/expressions/denseRank",
            unplanned.getValue("reference/mql/window-functions/denseRank.txt").id,
        )
        assertEquals(
            "aggregation/expressions/maxN",
            unplanned.getValue("reference/expression/maxN.txt").id,
        )
        // The plan names the moved page as it named the page before the move.
        val draft = ScenarioPlans.draft(document, "f".repeat(64))
        val plan =
            draft.copy(
                pages =
                    draft.pages.map {
                        if (it.page == "reference/expression/maxN.txt")
                            it.copy(id = "aggregation/expressions/maxN-array-element")
                        else it
                    }
            )
        val planned = ScenarioPlans.operatorPages(document, plan).associateBy { it.page.id }
        assertEquals(
            "aggregation/expressions/maxN-array-element",
            planned.getValue("reference/expression/maxN.txt").id,
        )
        assertEquals(
            "window",
            planned.getValue("reference/mql/window-functions/denseRank.txt").kind,
        )
        // A rule can't move a page to another family than its declaration's.
        val wrong =
            plan.copy(
                pages =
                    plan.pages.map {
                        if (it.page == "reference/expression/maxN.txt")
                            it.copy(id = "query/filters/maxN")
                        else it
                    }
            )
        assertThrows<IllegalArgumentException> { ScenarioPlans.operatorPages(document, wrong) }
    }

    @Test
    fun aDraftGivesASharedNameToTheOperatorPage() {
        val (_, document) =
            pages()
                .apply {
                    operator("maxN", "group") {
                        listOf(section("Examples", code("db.c.aggregate([])")))
                    }
                }
                .build()
        val rules = ScenarioPlans.draft(document, "f".repeat(64)).pages
        assertEquals(
            listOf("reference/operator/aggregation/maxN.txt"),
            rules.filter { it.id == "aggregation/expressions/maxN" }.map { it.page },
        )
    }

    @Test
    fun anExamplesSectionWithoutCodeGetsNoRule() {
        val (_, document) =
            pages()
                .apply {
                    operator("where", "query", folder = "query") {
                        listOf(
                            section(
                                "Example",
                                node(
                                    "paragraph",
                                    children = listOf(node("text", text = "See below.")),
                                ),
                            ),
                            section("Examples", code("db.c.find({})")),
                        )
                    }
                    operator("jsonSchema", "query", folder = "query") {
                        listOf(
                            section(
                                "Examples",
                                node(
                                    "paragraph",
                                    children = listOf(node("text", text = "See another page.")),
                                ),
                            )
                        )
                    }
                }
                .build()
        val rules = ScenarioPlans.draft(document, "f".repeat(64)).pages
        assertEquals(emptyList<String>(), rules.filter { it.id == "query/filters/jsonSchema" })
        // A later examples section with code is the one the rule reads.
        assertEquals(listOf("examples"), rules.single { it.id == "query/filters/where" }.sections)
        assertEquals(
            listOf("aggregation/expressions/maxN"),
            rules.map { it.id }.filter { it.endsWith("maxN") },
        )
    }
}
