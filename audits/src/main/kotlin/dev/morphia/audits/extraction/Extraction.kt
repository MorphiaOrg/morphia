package dev.morphia.audits.extraction

import java.nio.file.Files
import java.nio.file.Path
import org.bson.BsonArray
import org.bson.BsonBoolean
import org.bson.BsonDocument
import org.bson.BsonValue

/** An example extraction couldn't write a scenario for, and why. */
data class ExtractionFailure(val page: String, val title: String, val detail: String)

/** What one extraction run wrote, and the examples it couldn't. */
data class ExtractionResult(
    /** Scenario paths, relative to the repository, and their contents. */
    val written: Map<String, String>,
    val failures: List<ExtractionFailure>,
    /** [ExtractionResult]'s inventory: the written examples are now owned by their scenarios. */
    val inventory: ExampleInventory,
)

/**
 * Writes a `scenario.json` for every example of the inventory that has none, with its reviewed
 * override applied. A committed scenario is never rewritten: moving one to a new docs commit is a
 * docs bump, reviewed like any other change.
 */
object Extraction {
    /** The operator families core's tests cover. */
    val FAMILIES =
        setOf("aggregation/expressions", "aggregation/stages", "query/filters", "query/updates")

    fun extract(
        repository: Path,
        inventory: ExampleInventory,
        overrides: ExampleOverrides,
    ): ExtractionResult {
        val problems = Overrides.problems(overrides)
        require(problems.isEmpty()) { problems.joinToString("\n") }
        val byIdentity =
            overrides.overrides.associateBy { Triple(it.page, it.title, it.blocksSha256) }
        val used = mutableSetOf<ExampleOverride>()
        val written = sortedMapOf<String, String>()
        val failures = mutableListOf<ExtractionFailure>()
        val pages =
            inventory.pages.map { page ->
                if (page.context !in FAMILIES) return@map page
                // An unsupported operator's examples get no scenario, and keep none.
                if (page.id in overrides.unsupportedPages) {
                    page.examples
                        .zip(Coverage.exampleKeys(page))
                        .filter { (example, _) -> example.status == ExampleStatus.OWNED }
                        .forEach { (example, key) ->
                            failures +=
                                ExtractionFailure(
                                    page.id,
                                    key.removePrefix("${page.id}/"),
                                    "the operator is unsupported: remove its scenario, ${example.owner}",
                                )
                        }
                    return@map page
                }
                page.copy(
                    examples =
                        page.examples.zip(Coverage.exampleKeys(page)).map examples@{ (example, key)
                            ->
                            val override =
                                byIdentity[
                                    Triple(
                                        page.id,
                                        example.title,
                                        Overrides.identity(example.blocks),
                                    )]
                            override?.let { used += it }
                            fun fail(detail: String): DocumentedExample {
                                failures +=
                                    ExtractionFailure(
                                        page.id,
                                        key.removePrefix("${page.id}/"),
                                        detail,
                                    )
                                return example
                            }
                            if (override?.exclude == true) return@examples example
                            // An override for an example that has a scenario was applied when it
                            // was written; one for an example extraction can't read applies to
                            // nothing.
                            if (example.status != ExampleStatus.UNOWNED) {
                                if (override != null && example.status != ExampleStatus.OWNED) {
                                    fail(
                                        "the override can't apply: the example is ${example.status}"
                                    )
                                }
                                return@examples example
                            }
                            val stem = example.stem ?: return@examples fail("no descriptive name")
                            val path = ScenarioWriter.path(page, stem)
                            if (Files.exists(repository.resolve(path))) {
                                return@examples fail(
                                    "$path exists, but the inventory doesn't match it"
                                )
                            }
                            val documented =
                                try {
                                    Documented.documented(
                                        ScenarioWriter.name(page, stem),
                                        null,
                                        example.blocks,
                                        override?.alternatives == true || example.alternatives,
                                    )
                                } catch (failure: IllegalArgumentException) {
                                    return@examples fail(failure.message!!)
                                }
                            val dataset = dataset(overrides, documented, example)
                            unseeded(documented, dataset, override)?.let {
                                return@examples fail(it)
                            }
                            val text =
                                try {
                                    ScenarioWriter.render(
                                        ScenarioInput(
                                            page,
                                            stem,
                                            example.name ?: example.title,
                                            documented,
                                            dataset,
                                            override,
                                            example.afterEarlierWrite,
                                        )
                                    )
                                } catch (failure: IllegalArgumentException) {
                                    return@examples fail(failure.message!!)
                                }
                            // The runner refuses a stage that reads or writes another database,
                            // since its two behavior runs would share it. The written action is
                            // checked, patches and alternatives included, unless the scenario only
                            // asks the server to accept Morphia's command, which runs once; the
                            // earlier writes run either way.
                            val rendered = BsonDocument.parse(text)
                            val action = rendered.getDocument("action")
                            // As the runner decides it, from the written scenario, patches
                            // included.
                            val acceptsOnly =
                                rendered.getDocument("comparison")["acceptOnly"] ==
                                    BsonBoolean.TRUE &&
                                    "behavior" in rendered.getDocument("skipped", BsonDocument())
                            val actions =
                                if (acceptsOnly) emptyList()
                                else
                                    listOfNotNull(action["pipeline"]) +
                                        action.getArray("alternatives", BsonArray()).mapNotNull {
                                            it.asDocument()["pipeline"]
                                        }
                            (actions +
                                    rendered.getArray("prelude", BsonArray()).mapNotNull {
                                        it.asDocument()["pipeline"]
                                    })
                                .flatMap { it.asArray() }
                                .firstOrNull(::namesADatabase)
                                ?.let {
                                    return@examples fail(
                                        "a stage naming another database: ${it.asDocument().firstKey}"
                                    )
                                }
                            // A page that retitles an example would otherwise get a second
                            // scenario beside the one its test reads.
                            twin(repository, path, text)?.let { existing ->
                                return@examples fail(
                                    "its action is $existing's: the page retitled it, so review its owner in ${DocumentedExamples.REVIEWED}"
                                )
                            }
                            written[path] = text
                            example.copy(
                                status = ExampleStatus.OWNED,
                                owner = ScenarioWriter.name(page, stem),
                                stem = null,
                            )
                        }
                )
            }
        // An override for an example that is no longer on its page, or has changed, is stale.
        (overrides.overrides - used).forEach {
            failures +=
                ExtractionFailure(it.page, it.title, "the override matches no example on the page")
        }
        val documented = inventory.pages.map { it.id }.toSet() + inventory.operators.map { it.page }
        (overrides.unsupportedPages - documented).forEach {
            failures += ExtractionFailure(it, "", "the unsupported operator has no page")
        }
        // A patch on a page with examples that doesn't apply is that page's problem; one whose page
        // has none, or is gone, has nowhere else to say so.
        val withExamples = inventory.pages.map { it.id }.toSet()
        overrides.sourcePatches
            .filter { it.page !in withExamples }
            .forEach {
                failures +=
                    ExtractionFailure(
                        it.page,
                        "",
                        "the source patch of block ${it.blockSha256} names a page with no examples",
                    )
            }
        return ExtractionResult(
            written,
            failures.sortedWith(compareBy({ it.page }, { it.title })),
            withCounts(inventory.copy(pages = pages)),
        )
    }

    /** [inventory] with its `examples.<status>` summary counts brought up to date. */
    private fun withCounts(inventory: ExampleInventory): ExampleInventory {
        val examples = inventory.pages.flatMap { it.examples }
        return inventory.copy(
            summary =
                inventory.summary +
                    ExampleStatus.entries.associate { status ->
                        "examples.${status.name.lowercase()}" to
                            examples.count { it.status == status }
                    }
        )
    }

    /**
     * The sample dataset [example] queries, when it seeds nothing and queries a sample collection:
     * it runs against that dataset, which the tests don't load.
     */
    private fun dataset(
        overrides: ExampleOverrides,
        documented: DocumentedScenario,
        example: DocumentedExample,
    ): String? =
        overrides.sampleDatasets[documented.collection].takeIf {
            example.blocks.none { it.role == BlockRole.DATA }
        }

    /**
     * Why [documented]'s printed results can't come from what its scenario runs: nothing seeds the
     * collection, and it names no sample [dataset]. Null when something does, or when its
     * [override] compares no results.
     */
    private fun unseeded(
        documented: DocumentedScenario,
        dataset: String?,
        override: ExampleOverride?,
    ): String? {
        if (override?.acceptOnly == true) return null
        // An upsert writes what it prints into the empty collection itself, as an earlier insert
        // or upsert the scenario runs first may.
        val seeds =
            documented.writes.orEmpty().any {
                it.getString("kind").value == "insert" ||
                    it.getDocument("options", BsonDocument())["upsert"] == BsonBoolean.TRUE
            }
        val unseeded =
            dataset == null &&
                !seeds &&
                documented.data.values.all { it.isEmpty() } &&
                documented.printed?.isNotEmpty() == true &&
                documented.options?.get("upsert") != BsonBoolean.TRUE
        return if (unseeded) {
            "the page prints results for ${documented.collection}, which nothing seeds"
        } else null
    }

    /** The fields a refresh takes from the page: everything the page documents. */
    private val DOCUMENTED =
        listOf("source", "dataset", "collections", "indexes", "prelude", "action", "expected")

    /**
     * Re-extracts each owned example whose source changed since [committed] recorded it: what a
     * docs bump, or the weekly run against the docs' head, needs so that the tests run against what
     * the page now says. Only the documented fields are replaced; a scenario's title, comparison,
     * requirements and skips are reviewed decisions, and stay.
     */
    fun refresh(
        repository: Path,
        current: ExampleInventory,
        committed: ExampleInventory,
        overrides: ExampleOverrides,
    ): ExtractionResult {
        val byIdentity =
            overrides.overrides.associateBy { Triple(it.page, it.title, it.blocksSha256) }
        val pairs =
            committed.pages.flatMap { page -> page.examples.zip(Coverage.exampleKeys(page)) }
        val before = pairs.associate { (example, key) -> key to example }
        // A retitled example keeps its scenario, so its owner finds it when its key doesn't.
        val byOwner =
            pairs.mapNotNull { (example, _) -> example.owner?.let { it to example } }.toMap()
        val written = sortedMapOf<String, String>()
        val failures = mutableListOf<ExtractionFailure>()
        // An example whose refresh failed keeps its committed entry, so the next run sees its
        // change again and retries it instead of taking the stale scenario as current.
        val restored = mutableMapOf<String, DocumentedExample>()
        current.pages
            .filter { it.context in FAMILIES && it.id !in overrides.unsupportedPages }
            .forEach { page ->
                page.examples.zip(Coverage.exampleKeys(page)).forEach { (example, key) ->
                    val owner = example.owner
                    val was = owner?.let { byOwner[it] } ?: before[key]
                    // Examples that share a title are told apart by their place, as their keys are.
                    val label = key.removePrefix("${page.id}/")
                    // A page edit that leaves the reader nothing to extract would otherwise keep
                    // the
                    // old scenario passing silently.
                    if (
                        example.status == ExampleStatus.OWNED &&
                            example.blocks.isEmpty() &&
                            was?.blocks.orEmpty().isNotEmpty()
                    ) {
                        failures +=
                            ExtractionFailure(
                                page.id,
                                label,
                                "its source changed, and the reader no longer finds the example's code",
                            )
                        restored[key] = was!!
                        return@forEach
                    }
                    if (
                        example.status != ExampleStatus.OWNED ||
                            owner == null ||
                            example.blocks.isEmpty() ||
                            was == null ||
                            (Overrides.identity(was.blocks) == Overrides.identity(example.blocks) &&
                                was.afterEarlierWrite == example.afterEarlierWrite)
                    ) {
                        return@forEach
                    }
                    val path = "core/src/test/resources/dev/morphia/test/$owner/scenario.json"
                    val file = repository.resolve(path)
                    if (!Files.isRegularFile(file)) return@forEach
                    val override =
                        byIdentity[
                            Triple(page.id, example.title, Overrides.identity(example.blocks))]
                    try {
                        val documented =
                            Documented.documented(
                                owner,
                                null,
                                example.blocks,
                                override?.alternatives == true || example.alternatives,
                            )
                        val dataset = dataset(overrides, documented, example)
                        // A refresh to results nothing seeds would fail the test with no hint of
                        // why, as a new scenario's would.
                        unseeded(documented, dataset, override)?.let {
                            throw IllegalArgumentException(it)
                        }
                        val fresh =
                            BsonDocument.parse(
                                ScenarioWriter.render(
                                    ScenarioInput(
                                        page,
                                        owner.substringAfterLast('/'),
                                        example.name ?: example.title,
                                        documented,
                                        dataset,
                                        override,
                                        example.afterEarlierWrite,
                                    )
                                )
                            )
                        val scenario = BsonDocument.parse(Files.readString(file))
                        // A field the page no longer documents, such as a prelude, goes.
                        DOCUMENTED.forEach { field ->
                            fresh[field]?.let { scenario[field] = it } ?: scenario.remove(field)
                        }
                        pageSkips(scenario, fresh)
                        // In the order the writer writes them, so a new field sits in its place.
                        val keys = fresh.keys + (scenario.keys - fresh.keys)
                        val ordered = BsonDocument()
                        keys.filter { it in scenario }.forEach { ordered[it] = scenario[it] }
                        written[path] = ScenarioWriter.text(ordered)
                    } catch (failure: IllegalArgumentException) {
                        failures +=
                            ExtractionFailure(
                                page.id,
                                label,
                                "its source changed, and ${failure.message}",
                            )
                        restored[key] = was
                    }
                }
            }
        val inventory =
            current.copy(
                pages =
                    current.pages.map { page ->
                        page.copy(
                            examples =
                                page.examples.zip(Coverage.exampleKeys(page)).map { (example, key)
                                    ->
                                    restored[key] ?: example
                                }
                        )
                    }
            )
        return ExtractionResult(written, failures, withCounts(inventory))
    }

    /**
     * Brings [scenario]'s skips that the page decides in line with [fresh]'s: a sample dataset the
     * example queries, results it elides, or an earlier write it runs after. They follow the page
     * as the documented fields do, so a page that moves to a sample dataset skips the checks the
     * runner can't make without it. A reviewed skip stays.
     */
    private fun pageSkips(scenario: BsonDocument, fresh: BsonDocument) {
        val skipped = scenario.getDocument("skipped", BsonDocument())
        val wanted = fresh.getDocument("skipped", BsonDocument())
        val before = skipped.clone()
        for (check in listOf("behavior", "published")) {
            val current = skipped[check]
            if (current != null && !ScenarioWriter.pageReason(current)) continue
            // A missing or page-decided skip follows the fresh scenario, whose reasons are the
            // page's or those of a reviewed override written for this version of the example.
            val want = wanted[check]
            if (want == null) skipped.remove(check) else skipped[check] = want
        }
        // The runner refuses a behavior skip without a published one, so a reviewed behavior skip
        // keeps the published skip it had when the page no longer wants it.
        if ("behavior" in skipped && "published" !in skipped) {
            before["published"]?.let { skipped["published"] = it }
        }
        if (skipped == before) return
        if (skipped.isEmpty()) scenario.remove("skipped") else scenario["skipped"] = skipped
    }

    /** The committed scenario in [path]'s operator folder whose action equals [text]'s, if any. */
    private fun twin(repository: Path, path: String, text: String): String? {
        fun action(json: String) =
            BsonDocument.parse(json).getDocument("action").clone().apply { remove("alternatives") }
        val mine = action(text)
        val folder = repository.resolve(path).parent.parent
        if (!Files.isDirectory(folder)) return null
        return Files.list(folder).use { stems ->
            stems
                .map { it.resolve("scenario.json") }
                .filter { Files.isRegularFile(it) }
                .toList()
                .firstOrNull { action(Files.readString(it)) == mine }
                ?.let { BsonDocument.parse(Files.readString(it)).getString("name").value }
        }
    }

    private val NAMESPACED = setOf("\$out", "\$merge", "\$lookup", "\$graphLookup", "\$unionWith")

    /** Whether a stage names another database, by the rule core's `OperatorCaseRunner` applies. */
    private fun namesADatabase(value: BsonValue): Boolean =
        when (value) {
            is BsonDocument ->
                value.entries.any { (key, argument) ->
                    key != "\$literal" &&
                        (key in NAMESPACED &&
                            argument is BsonDocument &&
                            (argument.containsKey("db") ||
                                hasDb(argument["into"]) ||
                                hasDb(argument["from"])) || namesADatabase(argument))
                }
            is BsonArray -> value.any(::namesADatabase)
            else -> false
        }

    private fun hasDb(value: BsonValue?): Boolean = value is BsonDocument && value.containsKey("db")
}
