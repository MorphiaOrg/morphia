package dev.morphia.audits.offline

import com.fasterxml.jackson.databind.ObjectMapper
import dev.morphia.audits.extraction.BlockRole
import dev.morphia.audits.extraction.ExampleOverride
import dev.morphia.audits.extraction.ExampleOverrides
import dev.morphia.audits.extraction.Overrides
import dev.morphia.audits.extraction.ScenarioPatch
import dev.morphia.audits.extraction.ScenarioWriter
import dev.morphia.audits.extraction.SourceBlock
import dev.morphia.audits.extraction.UnreadablePage
import dev.morphia.audits.extraction.UnsupportedOperator
import org.bson.BsonDocument
import org.bson.BsonInt64
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class OverridesTest {
    private val json = ObjectMapper()

    private fun override(vararg patches: ScenarioPatch) =
        ExampleOverride(
            "aggregation/expressions/abs",
            "main",
            "0".repeat(64),
            "reason",
            patches = patches.toList(),
        )

    @Test
    fun aPatchReplacesTheValueItWasReviewedAgainst() {
        val scenario = BsonDocument.parse("{collections: {items: [{_id: 1, qty: 5}]}}")
        val from =
            Overrides.digest(
                scenario.getDocument("collections").getArray("items")[0].asDocument()["qty"]!!
            )
        Overrides.patch(
            scenario,
            override(
                ScenarioPatch(
                    "/collections/items/0/qty",
                    from,
                    json.readTree("""{"${'$'}numberLong": "5"}"""),
                )
            ),
        )
        assertEquals(
            BsonInt64(5),
            scenario.getDocument("collections").getArray("items")[0].asDocument()["qty"],
        )
    }

    @Test
    fun aPatchFailsOnceThePageChanges() {
        val scenario = BsonDocument.parse("{collections: {items: [{_id: 1, qty: 6}]}}")
        val reviewed = Overrides.digest(BsonDocument.parse("{v: 5}")["v"]!!)
        val failure =
            assertThrows<IllegalArgumentException> {
                Overrides.patch(
                    scenario,
                    override(
                        ScenarioPatch("/collections/items/0/qty", reviewed, json.readTree("7"))
                    ),
                )
            }
        assertTrue(
            failure.message!!.contains("has changed since the patch was reviewed"),
            failure.message,
        )
    }

    @Test
    fun aPatchToNoValueFails() {
        val failure =
            assertThrows<IllegalArgumentException> {
                Overrides.patch(
                    BsonDocument(),
                    override(ScenarioPatch("/action/pipeline/3", "x", json.readTree("1"))),
                )
            }
        assertTrue(failure.message!!.contains("names no value"), failure.message)
    }

    @Test
    fun theIdentityFollowsTheBlocks() {
        val action = SourceBlock(BlockRole.ACTION, "db.c.find()", "a".repeat(64))
        val data = SourceBlock(BlockRole.DATA, "db.c.insertOne({})", "b".repeat(64))
        assertEquals(
            Overrides.identity(listOf(data, action)),
            Overrides.identity(listOf(data, action)),
        )
        assertNotEquals(
            Overrides.identity(listOf(data, action)),
            Overrides.identity(listOf(action, data)),
        )
    }

    @Test
    fun anExclusionChangesNothingElse() {
        val excluded =
            ExampleOverride(
                "aggregation/stages/out",
                "main",
                "0".repeat(64),
                "reason",
                exclude = true,
                order = "ORDERED",
            )
        assertEquals(
            listOf(
                "aggregation/stages/out \"main\" is excluded, so it can't also change its scenario"
            ),
            Overrides.problems(ExampleOverrides(overrides = listOf(excluded))),
        )
    }

    @Test
    fun aBehaviorSkipSkipsPublished() {
        val skip =
            ExampleOverride(
                "query/filters/eq",
                "main",
                "0".repeat(64),
                "reason",
                skipped = mapOf("behavior" to "why"),
            )
        assertEquals(
            listOf("query/filters/eq \"main\" skips behavior, so it must skip published too"),
            Overrides.problems(ExampleOverrides(overrides = listOf(skip))),
        )
    }

    @Test
    fun aPageNameBecomesItsTestsFolder() {
        assertEquals("maxNArrayElement", ScenarioWriter.folder("maxN-array-element"))
        assertEquals("positionalAll", ScenarioWriter.folder("positional-all"))
        assertEquals("abs", ScenarioWriter.folder("abs"))
    }

    @Test
    fun anUnsupportedOperatorNeedsAReasonAndACoveredPageAndNoExampleOverrides() {
        val overrides =
            ExampleOverrides(
                unsupportedOperators =
                    listOf(
                        UnsupportedOperator("aggregation/expressions/abs", "unsupported"),
                        UnsupportedOperator("aggregation/expressions/abs", " "),
                        UnsupportedOperator("aggregation/variables/now", "unsupported"),
                    ),
                overrides = listOf(override()),
            )
        assertEquals(
            listOf(
                "aggregation/expressions/abs is unsupported more than once",
                "aggregation/expressions/abs is unsupported without a reason",
                "aggregation/variables/now is not an operator page of a covered family",
                "aggregation/expressions/abs \"main\" is an unsupported operator's example, so it has no override",
            ),
            Overrides.problems(overrides),
        )
    }

    @Test
    fun anUnreadablePageNeedsAReasonCodesACoveredPageAndASupportedOperator() {
        val overrides =
            ExampleOverrides(
                unsupportedOperators =
                    listOf(UnsupportedOperator("aggregation/expressions/abs", "unsupported")),
                unreadablePages =
                    listOf(
                        UnreadablePage(
                            "aggregation/stages/score",
                            listOf("GROUP_COUNT_DROP"),
                            "ok",
                        ),
                        UnreadablePage("aggregation/stages/score", listOf("GROUP_COUNT_DROP"), " "),
                        UnreadablePage("aggregation/stages/rankFusion", emptyList(), "covered"),
                        UnreadablePage(
                            "aggregation/stages/changeStreamSplitLargeEvent",
                            listOf("GROUP_COUNT_DROP", "GROUP_COUNT_DROP"),
                            "covered",
                        ),
                        UnreadablePage(
                            "aggregation/stages/scoreFusion",
                            listOf("not a code"),
                            "ok",
                        ),
                        UnreadablePage(
                            "aggregation/variables/now",
                            listOf("MISSING_SECTION"),
                            "ok",
                        ),
                        UnreadablePage(
                            "aggregation/expressions/abs",
                            listOf("MISSING_SECTION"),
                            "ok",
                        ),
                    ),
            )
        assertEquals(
            listOf(
                "aggregation/stages/score is listed as unreadable more than once",
                "aggregation/stages/score is unreadable without a reason",
                "aggregation/stages/rankFusion is unreadable without naming its problems",
                "aggregation/stages/changeStreamSplitLargeEvent names unreadable problem GROUP_COUNT_DROP more than once",
                "aggregation/stages/scoreFusion: unreadable problem not a code is not a code",
                "aggregation/variables/now is not an operator page of a covered family",
                "aggregation/expressions/abs is unsupported, so it needs no unreadable entry",
            ),
            Overrides.problems(overrides),
        )
    }
}
