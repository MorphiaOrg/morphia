package dev.morphia.audits.extraction

import dev.morphia.audits.published.PublishedEncoding
import org.bson.BsonArray
import org.bson.BsonBoolean
import org.bson.BsonDocument
import org.bson.BsonInt32
import org.bson.BsonNull
import org.bson.BsonString
import org.bson.BsonValue
import org.bson.json.JsonMode
import org.bson.json.JsonWriterSettings

/** What a scenario is written from: its page, its example and the example's lowered operation. */
data class ScenarioInput(
    val page: DocumentedPage,
    /** The scenario's folder name, from the example's descriptive name. */
    val stem: String,
    /** The example's title, or its reviewed name when the title is generic. */
    val title: String,
    val documented: DocumentedScenario,
    /** The sample dataset the example queries instead of seeding its own data. */
    val dataset: String? = null,
    val override: ExampleOverride? = null,
    /** Whether the page runs the example after an earlier write the scenario doesn't run. */
    val afterEarlierWrite: Boolean = false,
)

/**
 * Writes one example's `scenario.json`, in the schema the design's appendix lists and core's
 * `OperatorCaseRunner` checks. The page decides everything but what a reviewed override changes.
 */
object ScenarioWriter {
    /**
     * Why an elided page's results aren't checked: they prove only part of what the server returns,
     * and the serialization check holds Morphia to the documented command.
     */
    const val ELIDED =
        "the page elides its printed results with ..., so they prove only part of them"

    /**
     * Why the results of an example the page runs after an earlier write aren't checked, when the
     * scenario can't run that write in its `prelude`: they show the write's effect too. Morphia's
     * command is still held to the documented one, and both run on the same seed.
     */
    const val AFTER_EARLIER_WRITE =
        "the page runs it after an earlier write, which the scenario doesn't run, so its printed results show that write's effect too"

    /** Why the checks of an example that queries the sample [dataset] are skipped. */
    fun datasetReason(dataset: String) =
        "the example queries the $dataset sample dataset, which the tests do not load"

    /** Whether [reason] is a skip the page decides, rather than a reviewed one. */
    fun pageReason(reason: BsonValue): Boolean {
        if (reason !is BsonString) return false
        val (prefix, suffix) = datasetReason("\u0000").split("\u0000")
        val text = reason.value
        return text == ELIDED ||
            text == AFTER_EARLIER_WRITE ||
            (text.startsWith(prefix) &&
                text.endsWith(suffix) &&
                text.length > prefix.length + suffix.length)
    }

    private val settings =
        JsonWriterSettings.builder().outputMode(JsonMode.EXTENDED).indent(true).build()

    /** The scenario's context, from its page's operator family. */
    private val CONTEXTS =
        mapOf(
            "aggregation/expressions" to "EXPRESSION",
            "aggregation/stages" to "STAGE",
            "query/filters" to "FILTER",
            "query/updates" to "UPDATE",
        )

    /**
     * The operator folder of a page, as core's `TemplatedTestBase.prefix()` derives it from the
     * test class: `maxN-array-element` is `TestMaxNArrayElement`, so `maxNArrayElement`.
     */
    fun folder(operator: String): String =
        operator
            .split('-')
            .mapIndexed { index, part ->
                if (index == 0) part else part.replaceFirstChar { it.uppercase() }
            }
            .joinToString("")

    /** The scenario's name: `<context>/<operator folder>/<stem>`, also its folder. */
    fun name(page: DocumentedPage, stem: String): String =
        "${page.context}/${folder(page.operator)}/$stem"

    /** The scenario's path in the repository. */
    fun path(page: DocumentedPage, stem: String): String =
        "core/src/test/resources/dev/morphia/test/${name(page, stem)}/scenario.json"

    fun render(input: ScenarioInput): String {
        val documented = input.documented
        val override = input.override
        val action =
            BsonDocument("kind", BsonString(kind(documented.shape)))
                .append("collection", BsonString(documented.collection))
        when (documented.shape) {
            ActionShape.PIPELINE -> {
                action["pipeline"] = BsonArray(documented.action)
                documented.options?.let { action["options"] = it }
            }
            ActionShape.FIND -> {
                action["filter"] = documented.action[0]
                documented.action.getOrNull(1)?.let { action["projection"] = it }
                documented.options?.let { action["options"] = it }
            }
            ActionShape.UPDATE -> {
                // An update document, or a pipeline of stage documents.
                require(
                    documented.action.size == 2 &&
                        documented.action[1].let { update ->
                            update.isDocument ||
                                update.isArray &&
                                    update.asArray().isNotEmpty() &&
                                    update.asArray().all { it.isDocument }
                        }
                ) {
                    "${name(input.page, input.stem)}: only an update document or pipeline is supported"
                }
                action["filter"] = documented.action[0]
                action["update"] = documented.action[1]
                action["multi"] = BsonBoolean(documented.many)
                documented.options?.let { action["options"] = it }
            }
        }
        // The find the page runs after a write: both sides run it, and its result is the one the
        // page printed.
        documented.read?.let { read ->
            action["read"] =
                BsonDocument("collection", BsonString(read.collection))
                    .append("filter", read.filter)
                    .also { spec ->
                        read.projection?.let { spec["projection"] = it }
                        read.sort?.let { spec["sort"] = it }
                    }
        }
        if (documented.alternatives.isNotEmpty()) {
            action["alternatives"] =
                BsonArray(
                    documented.alternatives.map { values ->
                        when (documented.shape) {
                            ActionShape.PIPELINE -> BsonDocument("pipeline", BsonArray(values))
                            ActionShape.FIND ->
                                BsonDocument("filter", values[0]).also { alternative ->
                                    values.getOrNull(1)?.let { alternative["projection"] = it }
                                }
                            ActionShape.UPDATE ->
                                BsonDocument("filter", values[0]).append("update", values[1])
                        }
                    }
                )
        }
        val collections = BsonDocument()
        documented.data.toSortedMap().forEach { (name, rows) ->
            collections[name] = BsonArray(rows)
        }
        val skipped = BsonDocument()
        input.dataset?.let { dataset ->
            val reason = datasetReason(dataset)
            skipped["behavior"] = BsonString(reason)
            skipped["published"] = BsonString(reason)
        }
        if (documented.elided && "published" !in skipped) skipped["published"] = BsonString(ELIDED)
        // The earlier writes run first when they lower to commands; otherwise the printed results
        // aren't this command's alone.
        val prelude = documented.writes.orEmpty()
        if (input.afterEarlierWrite && prelude.isEmpty() && "published" !in skipped)
            skipped["published"] = BsonString(AFTER_EARLIER_WRITE)
        override?.skipped?.forEach { (check, reason) -> skipped[check] = BsonString(reason) }
        val scenario =
            BsonDocument()
                .append("schemaVersion", BsonInt32(1))
                .append("name", BsonString(name(input.page, input.stem)))
                // The owning test's @DisplayName must equal it.
                .append("title", BsonString(input.title))
                .append("context", BsonString(CONTEXTS.getValue(input.page.context)))
                .append(
                    "source",
                    BsonDocument()
                        .append("repository", BsonString("mongodb/docs"))
                        .append("commit", BsonString(input.page.source.commit))
                        .append("path", BsonString(input.page.source.path))
                        .append("blob", BsonString(input.page.pageBlob)),
                )
                .append("dataset", input.dataset?.let { BsonString(it) } ?: BsonNull.VALUE)
                .append("collections", collections)
                .append(
                    "indexes",
                    BsonArray(
                        documented.indexes.map { index ->
                            BsonDocument("collection", BsonString(index.collection))
                                .append("keys", index.keys)
                                .also { spec -> index.options?.let { spec["options"] = it } }
                        }
                    ),
                )
                .also { scenario ->
                    if (prelude.isNotEmpty()) scenario["prelude"] = BsonArray(prelude)
                }
                .append("action", action)
                .append(
                    "expected",
                    documented.printed?.let { printed ->
                        BsonDocument(
                            "printed",
                            BsonArray(printed.map { PublishedEncoding.encode(it) }),
                        )
                    }
                        ?: BsonDocument(
                            "none",
                            BsonString(
                                if (documented.elided) ELIDED else "the page publishes no result"
                            ),
                        ),
                )
                .append(
                    "comparison",
                    BsonDocument()
                        // The command check proves Morphia sends the documented sort; which order
                        // the server returns ties in is not Morphia's, so results compare as a
                        // multiset unless a review says the page's order is defined.
                        .append("order", BsonString(override?.order ?: "UNORDERED"))
                        .append(
                            "rules",
                            BsonArray(override?.rules.orEmpty().sorted().map { BsonString(it) }),
                        )
                        .append(
                            "ignore",
                            BsonArray(override?.ignore.orEmpty().map { BsonString(it) }),
                        )
                        .also { comparison ->
                            override
                                ?.unorderedArrays
                                ?.takeIf { it.isNotEmpty() }
                                ?.let { paths ->
                                    comparison["unorderedArrays"] =
                                        BsonArray(paths.map { BsonString(it) })
                                }
                        }
                        .append("tolerance", BsonNull.VALUE)
                        .also { comparison ->
                            // The server only has to accept Morphia's command.
                            if (override?.acceptOnly == true)
                                comparison["acceptOnly"] = BsonBoolean.TRUE
                        },
                )
                .append(
                    "requirements",
                    BsonDocument()
                        .append(
                            "minimumServer",
                            override?.minimumServer?.let { BsonString(it) } ?: BsonNull.VALUE,
                        )
                        .append("topology", BsonString("STANDALONE")),
                )
        // Only a scenario with a skipped check carries the key, so a reason is never empty.
        if (!skipped.isEmpty()) scenario["skipped"] = skipped
        override?.let { Overrides.patch(scenario, it) }
        return scenario.toJson(settings) + "\n"
    }

    /** A scenario's text, as [render] writes it. */
    fun text(scenario: BsonDocument): String = scenario.toJson(settings) + "\n"

    private fun kind(shape: ActionShape): String =
        when (shape) {
            ActionShape.PIPELINE -> "aggregate"
            ActionShape.FIND -> "find"
            ActionShape.UPDATE -> "update"
        }
}
