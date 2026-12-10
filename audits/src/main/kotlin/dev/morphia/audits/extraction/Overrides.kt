package dev.morphia.audits.extraction

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.databind.JsonNode
import org.bson.BsonArray
import org.bson.BsonDocument
import org.bson.BsonValue
import org.bson.json.JsonMode
import org.bson.json.JsonWriterSettings

/**
 * A reviewed change to what extraction writes for one example. Its identity is the example's [page]
 * (`<context>/<operator>`), its [title] as the inventory records it, and [blocksSha256], the digest
 * of its source blocks: an override written for one version of an example doesn't silently apply to
 * a changed one. Every override has a [reason] a reviewer can check.
 */
data class ExampleOverride(
    val page: String,
    val title: String,
    val blocksSha256: String,
    val reason: String,
    /** The page is wrong in a way no patch fixes, or the example is out of scope: no scenario. */
    @get:JsonInclude(JsonInclude.Include.NON_DEFAULT) val exclude: Boolean = false,
    /** Edits to the written scenario, each guarded by the digest of the value it replaces. */
    @get:JsonInclude(JsonInclude.Include.NON_EMPTY) val patches: List<ScenarioPatch> = emptyList(),
    /**
     * Checks the scenario skips: `serialization`, `behavior` or `published`, with their reasons.
     */
    @get:JsonInclude(JsonInclude.Include.NON_EMPTY) val skipped: Map<String, String> = emptyMap(),
    /**
     * `ORDERED` when the page's results are in a defined order; scenarios are unordered otherwise.
     */
    @get:JsonInclude(JsonInclude.Include.NON_NULL) val order: String? = null,
    /** Form rules the command check applies, by `FormRules.Rule` name. */
    @get:JsonInclude(JsonInclude.Include.NON_EMPTY) val rules: List<String> = emptyList(),
    /** Whether the action block holds equivalent spellings of one command, as alternatives. */
    @get:JsonInclude(JsonInclude.Include.NON_DEFAULT) val alternatives: Boolean = false,
    /** Top-level result fields the published check ignores, such as server-generated ids. */
    @get:JsonInclude(JsonInclude.Include.NON_EMPTY) val ignore: List<String> = emptyList(),
    /** RFC 6901 pointers, within each result, of arrays the server builds in no defined order. */
    @get:JsonInclude(JsonInclude.Include.NON_EMPTY) val unorderedArrays: List<String> = emptyList(),
    /** The oldest server release that runs the example, such as `7.0.0`. */
    @get:JsonInclude(JsonInclude.Include.NON_NULL) val minimumServer: String? = null,
    /**
     * The scenario's results aren't compared: Morphia's command runs against its data, and the
     * server must accept it. For an example whose results the server can't reproduce, such as a
     * random sample; it skips the behavior and published checks, with their reasons.
     */
    @get:JsonInclude(JsonInclude.Include.NON_DEFAULT) val acceptOnly: Boolean = false,
) {
    /** The page and title, for messages. */
    val label: String
        get() = "$page \"$title\""
}

/**
 * Replaces the value at [pointer], an RFC 6901 pointer into the written scenario
 * (`/collections/inventory/0/qty`, `/action/pipeline/1`, `/expected/printed/0`), with [value] in
 * extended JSON. [fromSha256] is the digest of the extracted value it replaces
 * ([Overrides.digest]), so a page fixed upstream fails extraction instead of being overwritten.
 */
data class ScenarioPatch(val pointer: String, val fromSha256: String, val value: JsonNode)

/**
 * A reviewed correction to one code block on a [page] (`<context>/<operator>`), made before the
 * shell grammar reads it: for page code the grammar rejects but whose intent is plain, such as
 * documents missing the commas between them. [blockSha256] is the digest of the block's text on the
 * page, so a block changed upstream is read as written again, and the patch, unused, fails the
 * audit until it is updated or removed. Either [edits] rewrite the block, or [ignore] leaves it out
 * of every example, as for a block that loads data the example's check doesn't need.
 */
data class SourcePatch(
    val page: String,
    val blockSha256: String,
    val reason: String,
    @get:JsonInclude(JsonInclude.Include.NON_EMPTY) val edits: List<SourceEdit> = emptyList(),
    @get:JsonInclude(JsonInclude.Include.NON_DEFAULT) val ignore: Boolean = false,
) {
    /**
     * [source] with every edit made in order, or null when the patch leaves the block out.
     *
     * @throws IllegalArgumentException when an edit's [SourceEdit.find] isn't in the block
     */
    fun apply(source: String): String? {
        if (ignore) return null
        return edits.fold(source) { text, edit ->
            require(edit.find in text) {
                "$page: the source patch of block $blockSha256 finds no \"${edit.find}\""
            }
            text.replace(edit.find, edit.replace)
        }
    }
}

/** Replaces every occurrence of [find] in a block with [replace]. */
data class SourceEdit(val find: String, val replace: String)

/**
 * An operator Morphia doesn't mean to support, by its [page] (`<context>/<operator>`), with the
 * [reason] a reviewer can check. Its page's examples get no scenario and need no exclusion, its new
 * examples aren't filed, and it isn't reported as missing API.
 */
data class UnsupportedOperator(val page: String, val reason: String)

/**
 * A supported operator's page the reader can't read, reviewed: the page-level [problems] it reports
 * (their codes, such as `GROUP_COUNT_DROP`) don't fail the missing-scenario check, and [reason]
 * says what covers the operator instead, typically a hand-written test in core. Any other problem
 * on the page still fails, and so does an entry whose page no longer reports one of its codes, so
 * the list can't outlive the reader's trouble with the page.
 */
data class UnreadablePage(val page: String, val problems: List<String>, val reason: String)

/**
 * `audits/catalog/example-overrides.json`: every reviewed override, the operators Morphia doesn't
 * mean to support, and the sample datasets an example may query instead of seeding its own data, by
 * collection name.
 */
data class ExampleOverrides(
    val schemaVersion: Int = 1,
    val sampleDatasets: Map<String, String> = emptyMap(),
    @get:JsonInclude(JsonInclude.Include.NON_EMPTY)
    val unsupportedOperators: List<UnsupportedOperator> = emptyList(),
    val overrides: List<ExampleOverride> = emptyList(),
    @get:JsonInclude(JsonInclude.Include.NON_EMPTY)
    val unreadablePages: List<UnreadablePage> = emptyList(),
    @get:JsonInclude(JsonInclude.Include.NON_EMPTY)
    val sourcePatches: List<SourcePatch> = emptyList(),
) {
    /** The pages of [unsupportedOperators]. */
    val unsupportedPages: Set<String>
        get() = unsupportedOperators.map { it.page }.toSet()

    /** The problem codes each of [unreadablePages] may report without failing. */
    val acceptedPageProblems: Map<String, Set<String>>
        get() = unreadablePages.associate { it.page to it.problems.toSet() }
}

object Overrides {
    const val PATH = "audits/catalog/example-overrides.json"

    /** The rule names core's `FormRules.Rule` defines; a test checks the two lists agree. */
    val RULES =
        setOf(
            "COND_ARRAY",
            "EQ_SHORTHAND",
            "REGEX_FORM",
            "FIELD_OPERATORS_AND",
            "SINGLE_ARGUMENT_ARRAY",
            "PROJECT_ID_FIRST",
            "PROJECTION_FLAGS",
            "UNWIND_PATH",
            "REGEX_OPTIONS",
            "NAMED_ARGUMENTS",
            "GEO_COORDINATES",
        )

    private val SKIPS = setOf("serialization", "behavior", "published")
    private val canonical = JsonWriterSettings.builder().outputMode(JsonMode.EXTENDED).build()

    /** The identity digest of an example's source blocks: their roles and digests, in order. */
    fun identity(blocks: List<SourceBlock>): String =
        Documented.sha256(
            blocks.joinToString("\n") { "${it.role}:${it.sha256}" }.toByteArray(Charsets.UTF_8)
        )

    /** The digest a patch's `fromSha256` names: the value's canonical extended JSON. */
    fun digest(value: BsonValue): String =
        Documented.sha256(BsonDocument("v", value).toJson(canonical).toByteArray(Charsets.UTF_8))

    /**
     * The problems with [overrides] on their own: a duplicate identity, a missing reason, an
     * exclusion that also edits, an unknown skip, order or rule, an override of an unsupported
     * operator's example, or an unreadable page that is unsupported, unexplained or names no
     * problem code.
     */
    fun problems(overrides: ExampleOverrides): List<String> {
        val problems = mutableListOf<String>()
        overrides.unsupportedOperators
            .groupingBy { it.page }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { problems += "$it is unsupported more than once" }
        overrides.unsupportedOperators.forEach { operator ->
            if (operator.reason.isBlank())
                problems += "${operator.page} is unsupported without a reason"
            if (Extraction.FAMILIES.none { operator.page.startsWith("$it/") })
                problems += "${operator.page} is not an operator page of a covered family"
        }
        overrides.unreadablePages
            .groupingBy { it.page }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { problems += "$it is listed as unreadable more than once" }
        overrides.unreadablePages.forEach { page ->
            if (page.reason.isBlank()) problems += "${page.page} is unreadable without a reason"
            if (page.problems.isEmpty())
                problems += "${page.page} is unreadable without naming its problems"
            page.problems
                .groupingBy { it }
                .eachCount()
                .filterValues { it > 1 }
                .keys
                .forEach { problems += "${page.page} names unreadable problem $it more than once" }
            page.problems
                .filterNot { Regex("[A-Z][A-Z_]*").matches(it) }
                .forEach { problems += "${page.page}: unreadable problem $it is not a code" }
            if (Extraction.FAMILIES.none { page.page.startsWith("$it/") })
                problems += "${page.page} is not an operator page of a covered family"
            if (page.page in overrides.unsupportedPages)
                problems += "${page.page} is unsupported, so it needs no unreadable entry"
        }
        overrides.sourcePatches
            .groupingBy { it.page to it.blockSha256 }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { (page, sha) ->
                problems += "$page block $sha has more than one source patch"
            }
        overrides.sourcePatches.forEach { patch ->
            val label = "${patch.page} block ${patch.blockSha256}"
            if (patch.reason.isBlank()) problems += "$label: a source patch has no reason"
            if (patch.ignore == patch.edits.isNotEmpty())
                problems += "$label: a source patch either edits the block or ignores it"
            if (patch.edits.any { it.find.isEmpty() || it.find == it.replace })
                problems += "$label: a source edit finds nothing, or changes nothing"
            if (!Regex("[0-9a-f]{64}").matches(patch.blockSha256))
                problems += "$label: the block digest is not a SHA-256"
            if (Extraction.FAMILIES.none { patch.page.startsWith("$it/") })
                problems += "$label: ${patch.page} is not an operator page of a covered family"
            if (patch.page in overrides.unsupportedPages)
                problems += "$label: ${patch.page} is unsupported, so it needs no source patch"
        }
        overrides.overrides
            .filter { it.page in overrides.unsupportedPages }
            .forEach {
                problems +=
                    "${it.label} is an unsupported operator's example, so it has no override"
            }
        overrides.overrides
            .groupingBy { Triple(it.page, it.title, it.blocksSha256) }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { problems += "${it.first} \"${it.second}\" is overridden more than once" }
        overrides.overrides.forEach { override ->
            if (override.reason.isBlank()) problems += "${override.label} has no reason"
            if (
                override.exclude &&
                    override !=
                        ExampleOverride(
                            override.page,
                            override.title,
                            override.blocksSha256,
                            override.reason,
                            exclude = true,
                        )
            ) {
                problems += "${override.label} is excluded, so it can't also change its scenario"
            }
            (override.skipped.keys - SKIPS).forEach {
                problems += "${override.label} skips an unknown check $it"
            }
            if (override.skipped.values.any { it.isBlank() }) {
                problems += "${override.label} skips a check without a reason"
            }
            if (
                override.acceptOnly &&
                    ("behavior" !in override.skipped || "published" !in override.skipped)
            ) {
                problems +=
                    "${override.label} only checks that the server accepts its command, so it must skip behavior and published"
            }
            if ("behavior" in override.skipped && "published" !in override.skipped) {
                problems += "${override.label} skips behavior, so it must skip published too"
            }
            if (override.order != null && override.order != "ORDERED") {
                problems +=
                    "${override.label} has order ${override.order}; only ORDERED is an override"
            }
            (override.rules - RULES).forEach {
                problems += "${override.label} names an unknown rule $it"
            }
            override.unorderedArrays
                .filterNot { it.startsWith("/") }
                .forEach { problems += "${override.label}: unordered array $it is not a pointer" }
            override.minimumServer
                ?.takeUnless { Regex("\\d+\\.\\d+\\.\\d+").matches(it) }
                ?.let { problems += "${override.label}: minimum server $it is not x.y.z" }
        }
        return problems
    }

    /**
     * Applies [override]'s patches to [scenario] in place.
     *
     * @throws IllegalArgumentException when a pointer names no value, or a value has changed since
     *   the patch was reviewed
     */
    fun patch(scenario: BsonDocument, override: ExampleOverride) {
        override.patches.forEach { patch ->
            val tokens =
                patch.pointer.split('/').drop(1).map { it.replace("~1", "/").replace("~0", "~") }
            require(patch.pointer.startsWith("/") && tokens.isNotEmpty()) {
                "${override.label}: ${patch.pointer} is not a pointer"
            }
            var parent: BsonValue = scenario
            tokens.dropLast(1).forEach { token -> parent = child(parent, token, override, patch) }
            val last = tokens.last()
            val current = child(parent, last, override, patch)
            require(digest(current) == patch.fromSha256) {
                "${override.label}: the value at ${patch.pointer} has changed since the patch was reviewed"
            }
            val value = BsonDocument.parse("{\"v\": ${patch.value}}")["v"]!!
            when (parent) {
                is BsonDocument -> (parent as BsonDocument)[last] = value
                is BsonArray -> (parent as BsonArray)[last.toInt()] = value
                else -> throw IllegalStateException("unreachable")
            }
        }
    }

    private fun child(
        value: BsonValue,
        token: String,
        override: ExampleOverride,
        patch: ScenarioPatch,
    ): BsonValue =
        when (value) {
            is BsonDocument -> value[token]
            is BsonArray -> token.toIntOrNull()?.takeIf { it in value.indices }?.let { value[it] }
            else -> null
        } ?: throw IllegalArgumentException("${override.label}: ${patch.pointer} names no value")
}
