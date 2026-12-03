package dev.morphia.audits.offline

import com.fasterxml.jackson.databind.ObjectMapper
import dev.morphia.audits.extraction.BlockRole
import dev.morphia.audits.extraction.Coverage
import dev.morphia.audits.extraction.Documented
import dev.morphia.audits.extraction.DocumentedExample
import dev.morphia.audits.extraction.DocumentedOperator
import dev.morphia.audits.extraction.DocumentedPage
import dev.morphia.audits.extraction.ExampleInventory
import dev.morphia.audits.extraction.ExampleOverride
import dev.morphia.audits.extraction.ExampleOverrides
import dev.morphia.audits.extraction.ExampleStatus
import dev.morphia.audits.extraction.Extraction
import dev.morphia.audits.extraction.ExtractionFailure
import dev.morphia.audits.extraction.ExtractionResult
import dev.morphia.audits.extraction.FormSource
import dev.morphia.audits.extraction.MissingFix
import dev.morphia.audits.extraction.MissingReport
import dev.morphia.audits.extraction.Overrides
import dev.morphia.audits.extraction.ScenarioPatch
import dev.morphia.audits.extraction.ScenarioWriter
import dev.morphia.audits.extraction.SourceBlock
import dev.morphia.audits.extraction.SourceEdit
import dev.morphia.audits.extraction.SourcePatch
import dev.morphia.audits.extraction.UnreadablePage
import dev.morphia.audits.extraction.UnsupportedOperator
import java.nio.file.Files
import java.nio.file.Path
import org.bson.BsonBoolean
import org.bson.BsonDocument
import org.bson.BsonString
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class ExtractionTest {
    @TempDir lateinit var repository: Path

    private fun block(role: BlockRole, text: String) =
        SourceBlock(role, text, Documented.sha256(text.toByteArray()))

    private val blocks =
        listOf(
            block(BlockRole.DATA, "db.items.insertMany([{ _id: 1, qty: 5 }])"),
            block(BlockRole.ACTION, "db.items.find({ qty: { \$gt: 4 } })"),
            block(BlockRole.EXPECTED, "[ { _id: 1, qty: 5 } ]"),
        )

    private fun inventory(
        title: String = "Match Greater Quantities",
        stem: String = "matchGreaterQuantities",
    ) =
        ExampleInventory(
            sourceRepository = "mongodb/docs",
            commit = "a".repeat(40),
            pages =
                listOf(
                    DocumentedPage(
                        "query/filters",
                        "gt",
                        FormSource(
                            "a".repeat(40),
                            "content/manual/manual/source/reference/operator/query/gt.txt",
                        ),
                        "b".repeat(40),
                        emptyList(),
                        listOf(
                            DocumentedExample(
                                title,
                                ExampleStatus.UNOWNED,
                                stem = stem,
                                blocks = blocks,
                            )
                        ),
                    )
                ),
            skipped = emptyList(),
            summary = emptyMap(),
        )

    private val path =
        "core/src/test/resources/dev/morphia/test/query/filters/gt/matchGreaterQuantities/scenario.json"

    @Test
    fun anUnownedExampleGetsItsScenario() {
        val result = Extraction.extract(repository, inventory(), ExampleOverrides())
        assertEquals(emptyList<Any>(), result.failures)
        val scenario = BsonDocument.parse(result.written.getValue(path))
        assertEquals("query/filters/gt/matchGreaterQuantities", scenario.getString("name").value)
        assertEquals("Match Greater Quantities", scenario.getString("title").value)
        assertEquals("FILTER", scenario.getString("context").value)
        assertEquals(
            BsonDocument.parse("{qty: {\$gt: 4}}"),
            scenario.getDocument("action").getDocument("filter"),
        )
        assertEquals("UNORDERED", scenario.getDocument("comparison").getString("order").value)
        assertEquals(ExampleStatus.OWNED, result.inventory.pages[0].examples[0].status)
    }

    @Test
    fun anExampleAfterAnEarlierWriteSkipsOnlyThePublishedCheck() {
        val after =
            inventory().let { inventory ->
                inventory.copy(
                    pages =
                        inventory.pages.map { page ->
                            page.copy(
                                examples = page.examples.map { it.copy(afterEarlierWrite = true) }
                            )
                        }
                )
            }
        val result = Extraction.extract(repository, after, ExampleOverrides())
        assertEquals(emptyList<Any>(), result.failures)
        val scenario = BsonDocument.parse(result.written.getValue(path))
        // Morphia's command and its behavior beside the reference's are still checked.
        assertEquals(
            BsonDocument("published", BsonString(ScenarioWriter.AFTER_EARLIER_WRITE)),
            scenario.getDocument("skipped"),
        )
        assertTrue(scenario.getDocument("expected").containsKey("printed"))
    }

    @Test
    fun anExampleAfterAnEarlierWriteRunsItFirst() {
        val update = "db.items.updateOne({ _id: 1 }, { \$set: { qty: 7 } })"
        val after =
            inventory().let { inventory ->
                inventory.copy(
                    pages =
                        inventory.pages.map { page ->
                            page.copy(
                                examples =
                                    page.examples.map {
                                        it.copy(
                                            afterEarlierWrite = true,
                                            blocks =
                                                listOf(
                                                    blocks[0],
                                                    block(BlockRole.WRITE, update),
                                                    blocks[1],
                                                    block(
                                                        BlockRole.EXPECTED,
                                                        "[ { _id: 1, qty: 7 } ]",
                                                    ),
                                                ),
                                        )
                                    }
                            )
                        }
                )
            }
        val result = Extraction.extract(repository, after, ExampleOverrides())
        assertEquals(emptyList<Any>(), result.failures)
        val scenario = BsonDocument.parse(result.written.getValue(path))
        assertEquals(
            BsonDocument.parse(
                "{kind: 'update', collection: 'items', filter: {_id: 1}, update: {\$set: {qty: 7}}, multi: false}"
            ),
            scenario.getArray("prelude").single(),
        )
        // With the write run first, the page's results are the action's, and they are checked.
        assertTrue("skipped" !in scenario, scenario.toJson())
        // The prelude sits before the action, as the runner reads them.
        val keys = scenario.keys.toList()
        assertEquals(keys.indexOf("indexes") + 1, keys.indexOf("prelude"))
    }

    @Test
    fun onlyAnUpdateWithOperatorsRunsBeforeTheAction() {
        fun writes(write: String) =
            Documented.documented(
                    "prelude",
                    null,
                    listOf(blocks[0], block(BlockRole.WRITE, write), blocks[1]),
                )
                .writes
        assertEquals(1, writes("db.items.updateMany({}, { \$inc: { qty: 1 } })")?.size)
        // A replacement isn't an update the runner runs, so the action runs without it.
        assertNull(writes("db.items.replaceOne({ _id: 1 }, { qty: 2 })"))
    }

    @Test
    fun anOverrideAppliesToItsExample() {
        val override =
            ExampleOverride(
                "query/filters/gt",
                "Match Greater Quantities",
                Overrides.identity(blocks),
                "the page lists the results in _id order, which the sort it doesn't show defines",
                order = "ORDERED",
                minimumServer = "7.0.0",
            )
        val result =
            Extraction.extract(
                repository,
                inventory(),
                ExampleOverrides(overrides = listOf(override)),
            )
        val scenario = BsonDocument.parse(result.written.getValue(path))
        assertEquals("ORDERED", scenario.getDocument("comparison").getString("order").value)
        assertEquals("7.0.0", scenario.getDocument("requirements").getString("minimumServer").value)
    }

    @Test
    fun anAcceptOnlyExampleNeedsNoDataAndComparesNoResults() {
        val unseeded = blocks.drop(1)
        val skipped = mapOf("behavior" to "random", "published" to "random")
        fun extracted(acceptOnly: Boolean) =
            Extraction.extract(
                repository,
                inventory().let { inventory ->
                    inventory.copy(
                        pages =
                            inventory.pages.map { page ->
                                page.copy(
                                    examples = page.examples.map { it.copy(blocks = unseeded) }
                                )
                            }
                    )
                },
                ExampleOverrides(
                    overrides =
                        listOf(
                            ExampleOverride(
                                "query/filters/gt",
                                "Match Greater Quantities",
                                Overrides.identity(unseeded),
                                "the results are random",
                                skipped = skipped,
                                acceptOnly = acceptOnly,
                            )
                        )
                ),
            )
        assertEquals(
            listOf("the page prints results for items, which nothing seeds"),
            extracted(false).failures.map { it.detail },
        )
        val result = extracted(true)
        assertEquals(emptyList<Any>(), result.failures)
        val scenario = BsonDocument.parse(result.written.getValue(path))
        assertEquals(BsonBoolean.TRUE, scenario.getDocument("comparison")["acceptOnly"])
        assertEquals(BsonDocument(), scenario.getDocument("collections"))
    }

    @Test
    fun aSourcePatchForAPageWithNoExamplesIsAFailure() {
        val patch =
            SourcePatch(
                "query/filters/lt",
                "c".repeat(64),
                "the page's documents lack commas",
                edits = listOf(SourceEdit("}", "},")),
            )
        assertEquals(
            listOf(
                ExtractionFailure(
                    "query/filters/lt",
                    "",
                    "the source patch of block ${"c".repeat(64)} names a page with no examples",
                )
            ),
            Extraction.extract(
                    repository,
                    inventory(),
                    ExampleOverrides(sourcePatches = listOf(patch)),
                )
                .failures,
        )
    }

    @Test
    fun anOverrideForAChangedExampleIsStale() {
        val override =
            ExampleOverride(
                "query/filters/gt",
                "Match Greater Quantities",
                "0".repeat(64),
                "reason",
                exclude = true,
            )
        val result =
            Extraction.extract(
                repository,
                inventory(),
                ExampleOverrides(overrides = listOf(override)),
            )
        assertEquals(
            listOf("the override matches no example on the page"),
            result.failures.map { it.detail },
        )
        // The changed example isn't excluded by a stale override, so its scenario is written.
        assertTrue(path in result.written)
    }

    @Test
    fun aRetitledExampleKeepsItsScenario() {
        val first = Extraction.extract(repository, inventory(), ExampleOverrides())
        Files.createDirectories(repository.resolve(path).parent)
        Files.writeString(repository.resolve(path), first.written.getValue(path))
        val retitled =
            Extraction.extract(
                repository,
                inventory("Find Quantities Above Four", "findQuantitiesAboveFour"),
                ExampleOverrides(),
            )
        assertEquals(emptyMap<String, String>(), retitled.written)
        assertTrue(
            retitled.failures.single().detail.contains("the page retitled it"),
            retitled.failures.toString(),
        )
    }

    @Test
    fun aCommittedScenarioIsNeverRewritten() {
        Files.createDirectories(repository.resolve(path).parent)
        Files.writeString(repository.resolve(path), "{}")
        val result = Extraction.extract(repository, inventory(), ExampleOverrides())
        assertEquals(emptyMap<String, String>(), result.written)
        assertTrue(result.failures.single().detail.contains("exists"), result.failures.toString())
    }

    @Test
    fun aPipelineNamingAnotherDatabaseIsRefused() {
        val crossDatabase =
            listOf(
                block(BlockRole.DATA, "db.items.insertMany([{ _id: 1 }])"),
                block(
                    BlockRole.ACTION,
                    "db.items.aggregate([{ \$out: { db: \"reporting\", coll: \"copy\" } }])",
                ),
            )
        val page = inventory().pages[0]
        val result =
            Extraction.extract(
                repository,
                inventory()
                    .copy(
                        pages =
                            listOf(
                                page.copy(
                                    examples = listOf(page.examples[0].copy(blocks = crossDatabase))
                                )
                            )
                    ),
                ExampleOverrides(),
            )
        assertEquals(
            listOf("a stage naming another database: \$out"),
            result.failures.map { it.detail },
        )
        // Only asking the server to accept Morphia's pipeline runs it once, so nothing is shared.
        val accepted =
            Extraction.extract(
                repository,
                inventory()
                    .copy(
                        pages =
                            listOf(
                                page.copy(
                                    examples = listOf(page.examples[0].copy(blocks = crossDatabase))
                                )
                            )
                    ),
                ExampleOverrides(
                    overrides =
                        listOf(
                            ExampleOverride(
                                page.id,
                                page.examples[0].title,
                                Overrides.identity(crossDatabase),
                                "the output goes to another database",
                                skipped = mapOf("behavior" to "shared", "published" to "shared"),
                                acceptOnly = true,
                            )
                        )
                ),
            )
        assertEquals(emptyList<Any>(), accepted.failures)
        assertEquals(1, accepted.written.size)
    }

    @Test
    fun anOverrideOnAnUnreadableExampleIsReported() {
        val page = inventory().pages[0]
        val unsupported =
            page.examples[0].copy(status = ExampleStatus.UNSUPPORTED, detail = "SYNTAX")
        val override =
            ExampleOverride(
                "query/filters/gt",
                unsupported.title,
                Overrides.identity(blocks),
                "reason",
                order = "ORDERED",
            )
        val result =
            Extraction.extract(
                repository,
                inventory().copy(pages = listOf(page.copy(examples = listOf(unsupported)))),
                ExampleOverrides(overrides = listOf(override)),
            )
        assertEquals(
            listOf("the override can't apply: the example is UNSUPPORTED"),
            result.failures.map { it.detail },
        )
    }

    @Test
    fun anOwnedExampleNeedsItsScenario() {
        val page = inventory().pages[0]
        val owned =
            page.examples[0].copy(
                status = ExampleStatus.OWNED,
                owner = "query/filters/gt/matchGreaterQuantities",
            )
        val inventory = inventory().copy(pages = listOf(page.copy(examples = listOf(owned))))
        assertEquals(1, Coverage.missingScenarios(repository, inventory, ExampleOverrides()).size)
        Files.createDirectories(repository.resolve(path).parent)
        Files.writeString(repository.resolve(path), "{}")
        assertEquals(
            emptyList<String>(),
            Coverage.missingScenarios(repository, inventory, ExampleOverrides()),
        )
    }

    @Test
    fun aPatchThatNamesAnotherDatabaseIsRefused() {
        val pipeline =
            listOf(
                block(BlockRole.DATA, "db.items.insertMany([{ _id: 1 }])"),
                block(BlockRole.ACTION, "db.items.aggregate([{ \$out: \"copy\" }])"),
            )
        val page = inventory().pages[0]
        val override =
            ExampleOverride(
                "query/filters/gt",
                page.examples[0].title,
                Overrides.identity(pipeline),
                "reason",
                patches =
                    listOf(
                        ScenarioPatch(
                            "/action/pipeline/0/\$out",
                            Overrides.digest(BsonString("copy")),
                            ObjectMapper().readTree("""{"db": "reporting", "coll": "copy"}"""),
                        )
                    ),
            )
        val result =
            Extraction.extract(
                repository,
                inventory()
                    .copy(
                        pages =
                            listOf(
                                page.copy(
                                    examples = listOf(page.examples[0].copy(blocks = pipeline))
                                )
                            )
                    ),
                ExampleOverrides(overrides = listOf(override)),
            )
        assertEquals(
            listOf("a stage naming another database: \$out"),
            result.failures.map { it.detail },
        )
    }

    @Test
    fun aPageTheReaderCouldNotReadFailsTheAudit() {
        val page =
            inventory()
                .pages[0]
                .copy(
                    examples = emptyList(),
                    problems = listOf("MISSING_SECTION: no examples section"),
                )
        val missing =
            Coverage.missingScenarios(
                repository,
                inventory().copy(pages = listOf(page)),
                ExampleOverrides(),
            )
        assertEquals(
            listOf(
                "query/filters/gt: the reader couldn't read the page: MISSING_SECTION: no examples section"
            ),
            missing,
        )
    }

    @Test
    fun aChangedExampleIsRefreshedAndKeepsItsReviewedFields() {
        val first = Extraction.extract(repository, inventory(), ExampleOverrides())
        val reviewed =
            BsonDocument.parse(first.written.getValue(path)).apply {
                getDocument("comparison")["order"] = BsonString("ORDERED")
            }
        Files.createDirectories(repository.resolve(path).parent)
        Files.writeString(repository.resolve(path), reviewed.toJson())
        val committed = first.inventory
        val page = committed.pages[0]
        val changed =
            listOf(
                block(BlockRole.DATA, "db.items.insertMany([{ _id: 1, qty: 9 }])"),
                block(BlockRole.ACTION, "db.items.find({ qty: { \$gt: 8 } })"),
                block(BlockRole.EXPECTED, "[ { _id: 1, qty: 9 } ]"),
            )
        val current =
            committed.copy(
                pages =
                    listOf(page.copy(examples = listOf(page.examples[0].copy(blocks = changed))))
            )
        val refreshed = Extraction.refresh(repository, current, committed, ExampleOverrides())
        val scenario = BsonDocument.parse(refreshed.written.getValue(path))
        assertEquals(
            BsonDocument.parse("{qty: {\$gt: 8}}"),
            scenario.getDocument("action").getDocument("filter"),
        )
        assertEquals("ORDERED", scenario.getDocument("comparison").getString("order").value)
        // An unchanged example isn't rewritten.
        assertEquals(
            emptyMap<String, String>(),
            Extraction.refresh(repository, committed, committed, ExampleOverrides()).written,
        )
    }

    @Test
    fun aRefreshFollowsWhetherThePageRunsTheExampleAfterAWrite() {
        val first = Extraction.extract(repository, inventory(), ExampleOverrides())
        Files.createDirectories(repository.resolve(path).parent)
        Files.writeString(repository.resolve(path), first.written.getValue(path))
        val before = first.inventory
        fun flagged(inventory: ExampleInventory, after: Boolean) =
            inventory.copy(
                pages =
                    inventory.pages.map { page ->
                        page.copy(
                            examples = page.examples.map { it.copy(afterEarlierWrite = after) }
                        )
                    }
            )
        // The page now writes first: the published check is skipped, with no other change.
        val after = flagged(before, true)
        val skipped =
            BsonDocument.parse(
                Extraction.refresh(repository, after, before, ExampleOverrides())
                    .written
                    .getValue(path)
            )
        assertEquals(
            BsonDocument("published", BsonString(ScenarioWriter.AFTER_EARLIER_WRITE)),
            skipped.getDocument("skipped"),
        )
        // And when the write goes away, the check comes back.
        Files.writeString(repository.resolve(path), skipped.toJson())
        val restored =
            BsonDocument.parse(
                Extraction.refresh(repository, before, after, ExampleOverrides())
                    .written
                    .getValue(path)
            )
        assertTrue("skipped" !in restored, restored.toJson())
        // A reviewed published skip isn't the page's to remove.
        val reviewed = BsonDocument("published", BsonString("a reviewed reason"))
        Files.writeString(
            repository.resolve(path),
            skipped.clone().apply { put("skipped", reviewed) }.toJson(),
        )
        assertEquals(
            reviewed,
            BsonDocument.parse(
                    Extraction.refresh(repository, before, after, ExampleOverrides())
                        .written
                        .getValue(path)
                )
                .getDocument("skipped"),
        )
    }

    /**
     * Commits [inventory]'s scenario as written, then refreshes it to a page whose example queries
     * a `movies` collection it doesn't seed.
     */
    private fun refreshedToUnseeded(
        overrides: ExampleOverrides,
        reviewed: BsonDocument? = null,
        blocks: List<SourceBlock> = unseeded,
    ): ExtractionResult {
        Files.deleteIfExists(repository.resolve(path))
        val first = Extraction.extract(repository, inventory(), ExampleOverrides())
        val written = BsonDocument.parse(first.written.getValue(path))
        reviewed?.let { written["skipped"] = it }
        Files.createDirectories(repository.resolve(path).parent)
        Files.writeString(repository.resolve(path), written.toJson())
        val committed = first.inventory
        val page = committed.pages[0]
        val current =
            committed.copy(
                pages = listOf(page.copy(examples = listOf(page.examples[0].copy(blocks = blocks))))
            )
        return Extraction.refresh(repository, current, committed, overrides)
    }

    @Test
    fun aFailedRefreshKeepsTheCommittedEntry() {
        val result = refreshedToUnseeded(ExampleOverrides())
        assertEquals(1, result.failures.size, result.failures.toString())
        assertTrue(result.written.isEmpty())
        // The inventory still holds the committed blocks, so the next run sees the change again.
        assertEquals(
            inventory().pages[0].examples[0].blocks,
            result.inventory.pages[0].examples[0].blocks,
        )
    }

    @Test
    fun aRefreshThatLosesTheCodeKeepsTheCommittedEntry() {
        val result = refreshedToUnseeded(ExampleOverrides(), blocks = emptyList())
        assertEquals(1, result.failures.size, result.failures.toString())
        assertEquals(
            inventory().pages[0].examples[0].blocks,
            result.inventory.pages[0].examples[0].blocks,
        )
    }

    /** An example that queries a `movies` collection it doesn't seed. */
    private val unseeded =
        listOf(
            block(BlockRole.ACTION, "db.movies.find({ year: { \$gt: 2000 } })"),
            block(BlockRole.EXPECTED, "[ { _id: 1, year: 2001 } ]"),
        )

    @Test
    fun aRefreshToASampleDatasetSkipsTheChecksItNeeds() {
        val overrides = ExampleOverrides(sampleDatasets = mapOf("movies" to "sample_mflix"))
        val reason = ScenarioWriter.datasetReason("sample_mflix")
        val refreshed = BsonDocument.parse(refreshedToUnseeded(overrides).written.getValue(path))
        assertEquals("sample_mflix", refreshed.getString("dataset").value)
        assertEquals(
            BsonDocument("behavior", BsonString(reason)).append("published", BsonString(reason)),
            refreshed.getDocument("skipped"),
        )
        // A reviewed skip isn't the page's to replace.
        val reviewed = BsonDocument("behavior", BsonString("a reviewed reason"))
        val kept =
            BsonDocument.parse(refreshedToUnseeded(overrides, reviewed).written.getValue(path))
        assertEquals(
            BsonDocument("behavior", BsonString("a reviewed reason"))
                .append("published", BsonString(reason)),
            kept.getDocument("skipped"),
        )
    }

    @Test
    fun aReviewedBehaviorSkipKeepsItsPublishedSkip() {
        // A page that left its sample dataset for seeded data would take the dataset's published
        // skip with it, but the runner refuses a behavior skip without a published one.
        val first = Extraction.extract(repository, inventory(), ExampleOverrides())
        val reviewed =
            BsonDocument("behavior", BsonString("a reviewed reason"))
                .append("published", BsonString(ScenarioWriter.datasetReason("sample_mflix")))
        val written = BsonDocument.parse(first.written.getValue(path)).append("skipped", reviewed)
        Files.createDirectories(repository.resolve(path).parent)
        Files.writeString(repository.resolve(path), written.toJson())
        val committed = first.inventory
        val page = committed.pages[0]
        val seeded =
            listOf(
                block(BlockRole.DATA, "db.items.insertMany([{ _id: 1, qty: 9 }])"),
                block(BlockRole.ACTION, "db.items.find({ qty: { \$gt: 8 } })"),
                block(BlockRole.EXPECTED, "[ { _id: 1, qty: 9 } ]"),
            )
        val current =
            committed.copy(
                pages = listOf(page.copy(examples = listOf(page.examples[0].copy(blocks = seeded))))
            )
        val refreshed =
            BsonDocument.parse(
                Extraction.refresh(repository, current, committed, ExampleOverrides())
                    .written
                    .getValue(path)
            )
        assertEquals(reviewed, refreshed.getDocument("skipped"))
    }

    @Test
    fun aNewDatasetSkipTakesAnOverridesReasons() {
        val page = ScenarioWriter.datasetReason("sample_mflix")
        fun refreshedWith(skipped: Map<String, String>): BsonDocument {
            val override =
                ExampleOverride(
                    "query/filters/gt",
                    "Match Greater Quantities",
                    Overrides.identity(unseeded),
                    "the page's results are a sample",
                    skipped = skipped,
                )
            val overrides =
                ExampleOverrides(
                    sampleDatasets = mapOf("movies" to "sample_mflix"),
                    overrides = listOf(override),
                )
            return BsonDocument.parse(refreshedToUnseeded(overrides).written.getValue(path))
                .getDocument("skipped")
        }
        // The page decides the behavior skip; a reviewed override supplies the published one.
        assertEquals(
            BsonDocument("behavior", BsonString(page))
                .append("published", BsonString("a reviewed reason")),
            refreshedWith(mapOf("published" to "a reviewed reason")),
        )
        // An override that words both keeps both, so the dataset still skips its behavior check.
        assertEquals(
            BsonDocument("behavior", BsonString("reviewed behavior"))
                .append("published", BsonString("reviewed published")),
            refreshedWith(
                mapOf("behavior" to "reviewed behavior", "published" to "reviewed published")
            ),
        )
    }

    @Test
    fun aRefreshToResultsNothingSeedsIsAFailure() {
        val refreshed = refreshedToUnseeded(ExampleOverrides())
        assertEquals(emptyMap<String, String>(), refreshed.written)
        assertEquals(
            listOf(
                "its source changed, and the page prints results for movies, which nothing seeds"
            ),
            refreshed.failures.map { it.detail },
        )
    }

    @Test
    fun onlyTheWritersOwnReasonsAreThePages() {
        assertTrue(ScenarioWriter.pageReason(BsonString(ScenarioWriter.ELIDED)))
        assertTrue(ScenarioWriter.pageReason(BsonString(ScenarioWriter.AFTER_EARLIER_WRITE)))
        assertTrue(
            ScenarioWriter.pageReason(BsonString(ScenarioWriter.datasetReason("sample_mflix")))
        )
        assertTrue(!ScenarioWriter.pageReason(BsonString(ScenarioWriter.datasetReason(""))))
        assertTrue(!ScenarioWriter.pageReason(BsonString("a reviewed reason")))
    }

    @Test
    fun anExampleWhoseCodeVanishedIsAFailure() {
        val committed = Extraction.extract(repository, inventory(), ExampleOverrides()).inventory
        val page = committed.pages[0]
        val current =
            committed.copy(
                pages =
                    listOf(
                        page.copy(examples = listOf(page.examples[0].copy(blocks = emptyList())))
                    )
            )
        val refreshed = Extraction.refresh(repository, current, committed, ExampleOverrides())
        assertEquals(
            listOf("its source changed, and the reader no longer finds the example's code"),
            refreshed.failures.map { it.detail },
        )
    }

    @Test
    fun aRetitledExampleIsRefreshedByItsOwner() {
        val first = Extraction.extract(repository, inventory(), ExampleOverrides())
        Files.createDirectories(repository.resolve(path).parent)
        Files.writeString(repository.resolve(path), first.written.getValue(path))
        val committed = first.inventory
        val page = committed.pages[0]
        val changed =
            listOf(
                block(BlockRole.DATA, "db.items.insertMany([{ _id: 1, qty: 9 }])"),
                block(BlockRole.ACTION, "db.items.find({ qty: { \$gt: 8 } })"),
            )
        val current =
            committed.copy(
                pages =
                    listOf(
                        page.copy(
                            examples =
                                listOf(
                                    page.examples[0].copy(
                                        title = "Match Larger Quantities",
                                        blocks = changed,
                                    )
                                )
                        )
                    )
            )
        val refreshed = Extraction.refresh(repository, current, committed, ExampleOverrides())
        assertTrue(path in refreshed.written, refreshed.toString())
    }

    @Test
    fun siblingsWithOneTitleFailSeparately() {
        val unreadable =
            listOf(block(BlockRole.ACTION, "db.items.find({ qty: 1 }).hint({ qty: 1 })"))
        val page = inventory().pages[0]
        val siblings =
            listOf(
                page.examples[0].copy(title = "main", stem = "first", blocks = unreadable),
                page.examples[0].copy(title = "main", stem = "second", blocks = unreadable),
            )
        val result =
            Extraction.extract(
                repository,
                inventory().copy(pages = listOf(page.copy(examples = siblings))),
                ExampleOverrides(),
            )
        assertEquals(listOf("main", "main#2"), result.failures.map { it.title })
    }

    @Test
    fun theMissingReportGroupsEachExampleByWhatItWaitsOn() {
        val unseeded = blocks.drop(1)
        val page =
            inventory()
                .pages[0]
                .copy(
                    problems = listOf("GROUP_COUNT_DROP: Observed 0 reference groups"),
                    examples =
                        listOf(
                            DocumentedExample(
                                "Unseeded",
                                ExampleStatus.UNOWNED,
                                stem = "unseeded",
                                blocks = unseeded,
                            ),
                            DocumentedExample(
                                "Unread",
                                ExampleStatus.UNSUPPORTED,
                                stem = "unread",
                                detail = "SYNTAX",
                                blocks = blocks,
                            ),
                            DocumentedExample(
                                "main",
                                ExampleStatus.UNNAMED,
                                detail = "a generic title needs a reviewed name",
                            ),
                        ),
                )
        val groups =
            MissingReport.groups(
                repository,
                inventory().copy(pages = listOf(page)),
                ExampleOverrides(),
            )
        assertEquals(
            setOf("PAGE GROUP_COUNT_DROP", "EXAMPLE UNOWNED", "EXAMPLE SYNTAX", "EXAMPLE UNNAMED"),
            groups.map { "${it.scope} ${it.category}" }.toSet(),
        )
        val byCategory = groups.associateBy { it.category }
        // An unowned example's detail is extraction's reason for refusing it.
        assertEquals(
            "the page prints results for items, which nothing seeds",
            byCategory.getValue("UNOWNED").entries.single().detail,
        )
        assertEquals(MissingFix.REVIEW, byCategory.getValue("UNNAMED").fix)
        val unread = byCategory.getValue("SYNTAX").entries.single()
        assertEquals(Overrides.identity(blocks), unread.blocksSha256)
        assertEquals(blocks, unread.blocks)
        assertEquals(
            "https://github.com/mongodb/docs/blob/${"a".repeat(40)}/content/manual/manual/source/reference/operator/query/gt.txt",
            unread.source,
        )
        val page2 = byCategory.getValue("GROUP_COUNT_DROP").entries.single()
        assertEquals("Observed 0 reference groups", page2.detail)
        assertEquals(null, page2.blocksSha256)
        val markdown = MissingReport.markdown(groups)
        assertTrue(markdown.startsWith("# Missing scenarios: 4"), markdown)
        assertTrue(markdown.contains("### `query/filters/gt/Unread`"), markdown)
        assertTrue(markdown.contains(blocks[1].text), markdown)
    }

    private val unsupported =
        ExampleOverrides(
            unsupportedOperators =
                listOf(UnsupportedOperator("query/filters/gt", "Morphia doesn't support it"))
        )

    @Test
    fun anUnsupportedOperatorsExamplesGetNoScenarioAndAreNotMissing() {
        val result = Extraction.extract(repository, inventory(), unsupported)
        assertEquals(emptyList<Any>(), result.failures)
        assertEquals(emptyMap<String, String>(), result.written)
        val unreadable =
            inventory().pages[0].copy(problems = listOf("MISSING_SECTION: no examples section"))
        assertEquals(
            emptyList<String>(),
            Coverage.missingScenarios(
                repository,
                inventory().copy(pages = listOf(unreadable)),
                unsupported,
            ),
        )
    }

    private fun unreadable(vararg problems: String) =
        inventory()
            .copy(
                pages =
                    listOf(
                        inventory()
                            .pages[0]
                            .copy(problems = problems.toList(), examples = emptyList())
                    )
            )

    private fun accepting(vararg codes: String) =
        ExampleOverrides(
            unreadablePages =
                listOf(UnreadablePage("query/filters/gt", codes.toList(), "TestGt covers it"))
        )

    @Test
    fun anUnreadablePagesAcceptedProblemsAreNotMissing() {
        val inventory =
            unreadable(
                "GROUP_COUNT_DROP: Observed 0 reference groups",
                "UNRESOLVED_LANGUAGE: Input language/tab is missing",
            )
        assertEquals(
            emptyList<String>(),
            Coverage.missingScenarios(
                repository,
                inventory,
                accepting("GROUP_COUNT_DROP", "UNRESOLVED_LANGUAGE"),
            ),
        )
        // a problem the entry doesn't name still fails
        assertEquals(
            listOf("UNRESOLVED_LANGUAGE"),
            Coverage.missing(repository, inventory, accepting("GROUP_COUNT_DROP")).map {
                it.category
            },
        )
    }

    @Test
    fun anUnreadablePageThatNoLongerReportsItsProblemFails() {
        val inventory = unreadable("GROUP_COUNT_DROP: Observed 0 reference groups")
        val overrides = accepting("GROUP_COUNT_DROP", "UNRESOLVED_LANGUAGE")
        val missing = Coverage.missing(repository, inventory, overrides)
        assertEquals(listOf(Coverage.STALE_UNREADABLE_PAGE), missing.map { it.category })
        assertEquals("UNRESOLVED_LANGUAGE", missing.single().detail)
        val group = MissingReport.groups(repository, inventory, overrides).single()
        assertEquals("PAGE", group.scope)
        assertEquals(MissingFix.REVIEW, group.fix)
        assertTrue(group.meaning!!.contains("unreadablePages"), group.meaning)
        // an entry for a page that has left the inventory fails too, saying so
        val gone =
            Coverage.missing(
                repository,
                inventory.copy(pages = emptyList()),
                accepting("GROUP_COUNT_DROP"),
            )
        assertEquals(listOf(Coverage.STALE_UNREADABLE_PAGE), gone.map { it.category })
        assertTrue(
            gone.single().line.endsWith("the page isn't in the inventory"),
            gone.single().line,
        )
    }

    @Test
    fun anUnsupportedOperatorKeepsNoScenario() {
        val page = inventory().pages[0]
        val owned =
            page.examples[0].copy(
                status = ExampleStatus.OWNED,
                owner = "query/filters/gt/matchGreaterQuantities",
            )
        val result =
            Extraction.extract(
                repository,
                inventory().copy(pages = listOf(page.copy(examples = listOf(owned)))),
                unsupported,
            )
        assertEquals(
            listOf(
                "the operator is unsupported: remove its scenario, query/filters/gt/matchGreaterQuantities"
            ),
            result.failures.map { it.detail },
        )
    }

    @Test
    fun anUnsupportedOperatorWithNoPageIsStale() {
        val result =
            Extraction.extract(
                repository,
                inventory(),
                ExampleOverrides(
                    unsupportedOperators =
                        listOf(
                            UnsupportedOperator("query/filters/lt", "Morphia doesn't support it")
                        )
                ),
            )
        assertEquals(
            listOf("query/filters/lt" to "the unsupported operator has no page"),
            result.failures.map { it.page to it.detail },
        )
        // An operator the inventory documents without examples is still a page.
        val documented =
            inventory()
                .copy(
                    operators =
                        listOf(DocumentedOperator("query/filters", "\$lt", "query/filters/lt"))
                )
        assertEquals(
            emptyList<Any>(),
            Extraction.extract(
                    repository,
                    documented,
                    ExampleOverrides(
                        unsupportedOperators =
                            listOf(
                                UnsupportedOperator(
                                    "query/filters/lt",
                                    "Morphia doesn't support it",
                                )
                            )
                    ),
                )
                .failures,
        )
    }

    @Test
    fun anUnsupportedOperatorsLeftoverScenarioFailsCoverage() {
        val page = inventory().pages[0]
        val owned =
            page.examples[0].copy(
                status = ExampleStatus.OWNED,
                owner = "query/filters/gt/matchGreaterQuantities",
            )
        val inventory = inventory().copy(pages = listOf(page.copy(examples = listOf(owned))))
        // Only a scenario still on disk is left behind.
        assertEquals(
            emptyList<String>(),
            Coverage.missingScenarios(repository, inventory, unsupported),
        )
        Files.createDirectories(repository.resolve(path).parent)
        Files.writeString(repository.resolve(path), "{}")
        assertEquals(
            listOf(Coverage.UNSUPPORTED_OPERATOR_SCENARIO),
            Coverage.missing(repository, inventory, unsupported).map { it.category },
        )
    }
}
