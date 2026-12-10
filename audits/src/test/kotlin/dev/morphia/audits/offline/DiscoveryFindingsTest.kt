package dev.morphia.audits.offline

import dev.morphia.audits.extraction.BlockRole
import dev.morphia.audits.extraction.Documented
import dev.morphia.audits.extraction.DocumentedExample
import dev.morphia.audits.extraction.DocumentedPage
import dev.morphia.audits.extraction.ExampleInventory
import dev.morphia.audits.extraction.ExampleStatus
import dev.morphia.audits.extraction.FormSource
import dev.morphia.audits.extraction.MissingApi
import dev.morphia.audits.extraction.SourceBlock
import dev.morphia.audits.publish.DiscoveryFindings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DiscoveryFindingsTest {
    private fun block(text: String) =
        SourceBlock(BlockRole.ACTION, text, Documented.sha256(text.toByteArray()))

    private fun inventory(vararg examples: DocumentedExample) =
        ExampleInventory(
            sourceRepository = "mongodb/docs",
            commit = "c".repeat(40),
            pages =
                listOf(
                    DocumentedPage(
                        "query/filters",
                        "gt",
                        FormSource(
                            "c".repeat(40),
                            "content/manual/manual/source/reference/operator/query/gt.txt",
                        ),
                        "b".repeat(40),
                        emptyList(),
                        examples.toList(),
                    )
                ),
            skipped = emptyList(),
            summary = emptyMap(),
        )

    private val owned =
        DocumentedExample(
            "Match Quantities",
            ExampleStatus.OWNED,
            owner = "query/filters/gt/matchQuantities",
            blocks = listOf(block("db.c.find({q: {\$gt: 1}})")),
        )
    private val added =
        DocumentedExample(
            "Match Prices",
            ExampleStatus.UNSUPPORTED,
            detail = "SYNTAX",
            blocks = listOf(block("db.c.find({p: {\$gt: 1}})")),
        )

    private val log =
        """
        [ERROR] dev.morphia.test.query.filters.TestGt.testMatchQuantities -- Time elapsed: 0.1 s <<< FAILURE!
        [ERROR] dev.morphia.test.query.filters.TestGt.testMatchPrices -- Time elapsed: 0.1 s <<< ERROR!
        [INFO] Tests run: 3
        """
            .trimIndent()

    private fun findings(
        committed: ExampleInventory,
        current: ExampleInventory,
        missingApi: List<MissingApi> = emptyList(),
        auditLog: String? = null,
        extraction: String? = null,
        unsupported: Set<String> = emptySet(),
    ) =
        DiscoveryFindings.findings(
            committed,
            current,
            missingApi,
            auditLog,
            extraction,
            unsupported,
        )

    @Test
    fun anExampleNewUpstreamIsFiledOnce() {
        val found = findings(inventory(owned), inventory(owned, added))
        assertEquals(listOf("NEW_EXAMPLE:query/filters/gt/Match Prices"), found.map { it.key })
        assertEquals(emptyList<Any>(), findings(inventory(owned, added), inventory(owned, added)))
    }

    @Test
    fun anUnsupportedOperatorsNewExampleIsNotFiled() {
        assertEquals(
            emptyList<Any>(),
            findings(
                inventory(owned),
                inventory(owned, added),
                unsupported = setOf("query/filters/gt"),
            ),
        )
    }

    @Test
    fun anEditUpstreamKeepsTheKey() {
        val edited = added.copy(blocks = listOf(block("db.c.find({p: {\$gt: 2}})")))
        assertEquals(
            findings(inventory(owned), inventory(owned, added)).map { it.key },
            findings(inventory(owned), inventory(owned, edited)).map { it.key },
        )
    }

    @Test
    fun aNewlyExtractedExampleStillNeedsItsTest() {
        val extracted =
            added.copy(status = ExampleStatus.OWNED, owner = "query/filters/gt/matchPrices")
        val found = findings(inventory(owned), inventory(owned, extracted)).single()
        assertEquals("NEW_EXAMPLE:query/filters/gt/Match Prices", found.key)
        assertTrue(found.body.contains("write its test"), found.body)
    }

    @Test
    fun examplesSharingATitleKeepDistinctKeys() {
        val twin = added.copy(blocks = listOf(block("db.c.find({p: {\$gt: 3}})")))
        val keys = findings(inventory(), inventory(added, twin)).map { it.key }
        assertEquals(
            listOf(
                "NEW_EXAMPLE:query/filters/gt/Match Prices",
                "NEW_EXAMPLE:query/filters/gt/Match Prices#2",
            ),
            keys,
        )
    }

    @Test
    fun eachFailingTestIsItsOwnFinding() {
        assertEquals(
            listOf(
                "FAILING_AUDIT:dev.morphia.test.query.filters.TestGt.testMatchPrices",
                "FAILING_AUDIT:dev.morphia.test.query.filters.TestGt.testMatchQuantities",
            ),
            findings(inventory(owned), inventory(owned), auditLog = log).map { it.key },
        )
    }

    @Test
    fun aBuildThatRunsNoTestIsAFinding() {
        assertEquals(
            listOf("FAILING_AUDIT:build"),
            findings(
                    inventory(owned),
                    inventory(owned),
                    auditLog = "[DISCOVERY] critter: the operator tests exited non-zero",
                )
                .map { it.key },
        )
    }

    @Test
    fun aStaleOverrideIsAFinding() {
        val extraction =
            """
            Wrote 0 scenarios
            NOT EXTRACTED query/filters/gt "Match Prices": its source changed, and find modifiers
            NOT EXTRACTED query/filters/gt "Match Prices": its source changed, and data syntax
            NOT EXTRACTED query/filters/gt "Match Prices": the override matches no example on the page
            NOT EXTRACTED query/filters/gt "Other": find modifiers
            """
                .trimIndent()
        assertEquals(
            listOf(
                "FAILING_AUDIT:extraction:refresh:query/filters/gt \"Match Prices\"",
                "FAILING_AUDIT:extraction:stale-override:query/filters/gt \"Match Prices\"",
            ),
            findings(inventory(owned), inventory(owned), extraction = extraction).map { it.key },
        )
    }

    @Test
    fun aBumpCarriesNewExamplesAndExtractionFailures() {
        val extraction =
            "NOT EXTRACTED query/filters/gt \"Match Quantities\": the override matches no example on the page"
        val found =
            findings(
                inventory(owned),
                inventory(owned, added),
                listOf(MissingApi("query/filters", "\$gte", "query/filters/gte", emptyList())),
                log,
                extraction,
            )
        val carried = found.filter(DiscoveryFindings::carriedByBump).map { it.key }.toSet()
        val kept = found.filterNot(DiscoveryFindings::carriedByBump).map { it.key }.toSet()
        assertEquals(
            setOf(
                "NEW_EXAMPLE:query/filters/gt/Match Prices",
                "FAILING_AUDIT:extraction:stale-override:query/filters/gt \"Match Quantities\"",
            ),
            carried,
        )
        assertEquals(
            setOf(
                "MISSING_API:query/filters/\$gte",
                "FAILING_AUDIT:dev.morphia.test.query.filters.TestGt.testMatchQuantities",
                "FAILING_AUDIT:dev.morphia.test.query.filters.TestGt.testMatchPrices",
            ),
            kept,
        )
    }

    @Test
    fun missingApiHasAStableKey() {
        val found =
            findings(
                inventory(owned),
                inventory(owned),
                listOf(
                    MissingApi(
                        "aggregation/expressions",
                        "\$sigmoid",
                        "aggregation/expressions/sigmoid",
                        listOf("aggregation/expressions/sigmoid/applySigmoid"),
                    )
                ),
            )
        assertEquals(listOf("MISSING_API:aggregation/expressions/\$sigmoid"), found.map { it.key })

        assertTrue(found[0].body.contains("aggregation/expressions/sigmoid/applySigmoid"))
        assertTrue(
            found[0]
                .body
                .contains(
                    "[`\$sigmoid`](https://www.mongodb.com/docs/manual/reference/operator/aggregation/sigmoid/)"
                ),
            found[0].body,
        )
    }

    @Test
    fun aNewExampleLinksItsManualPage() {
        val found = findings(inventory(owned), inventory(owned, added)).single()
        assertTrue(
            found.body.contains(
                "[gt page](https://www.mongodb.com/docs/manual/reference/operator/query/gt/)"
            ),
            found.body,
        )
    }

    @Test
    fun aPageLinksToWhereTheManualKeepsIt() {
        // A window function's page lives apart from the operator pages, under a name of its own.
        val window =
            inventory().let { inventory ->
                inventory.copy(
                    pages =
                        listOf(
                            inventory.pages
                                .single()
                                .copy(
                                    context = "aggregation/expressions",
                                    operator = "avg-window",
                                    source =
                                        FormSource(
                                            "c".repeat(40),
                                            "content/manual/manual/source/reference/mql/window-functions/avg.txt",
                                        ),
                                )
                        )
                )
            }
        assertEquals(
            "https://www.mongodb.com/docs/manual/reference/mql/window-functions/avg/",
            DiscoveryFindings.manual("aggregation/expressions/avg-window", window),
        )
        // An older inventory names the source root alone.
        assertEquals(
            "https://www.mongodb.com/docs/manual/reference/operator/query/gt/",
            DiscoveryFindings.manual(
                "query/filters/gt",
                inventory().let { inventory ->
                    inventory.copy(
                        pages =
                            listOf(
                                inventory.pages
                                    .single()
                                    .copy(
                                        source =
                                            FormSource(
                                                "c".repeat(40),
                                                "source/reference/operator/query/gt.txt",
                                            )
                                    )
                            )
                    )
                },
            ),
        )
        // A page the inventory doesn't hold is linked by its family's directory.
        assertEquals(
            "https://www.mongodb.com/docs/manual/reference/operator/query/lt/",
            DiscoveryFindings.manual("query/filters/lt", window),
        )
    }

    @Test
    fun manualLinksAreLowercasedPerFamily() {
        assertEquals(
            listOf(
                "https://www.mongodb.com/docs/manual/reference/operator/aggregation/rankfusion/",
                "https://www.mongodb.com/docs/manual/reference/operator/aggregation/datetostring/",
                "https://www.mongodb.com/docs/manual/reference/operator/query/elemmatch/",
                "https://www.mongodb.com/docs/manual/reference/operator/update/addtoset/",
            ),
            listOf(
                    "aggregation/stages/rankFusion",
                    "aggregation/expressions/dateToString",
                    "query/filters/elemMatch",
                    "query/updates/addToSet",
                )
                .map(DiscoveryFindings::manual),
        )
    }

    @Test
    fun passingTestsFileNothing() {
        assertEquals(
            emptyList<Any>(),
            findings(
                inventory(owned),
                inventory(owned),
                auditLog = "[INFO] Tests run: 3, Failures: 0",
            ),
        )
    }
}
