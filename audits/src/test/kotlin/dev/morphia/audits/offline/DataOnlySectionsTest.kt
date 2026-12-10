package dev.morphia.audits.offline

import dev.morphia.audits.extraction.DocumentedExamples
import dev.morphia.audits.extraction.ExampleStatus
import dev.morphia.audits.extraction.ScenarioPlans
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DataOnlySectionsTest {
    @TempDir lateinit var directory: Path

    @Test
    fun aSectionThatOnlyLoadsDataIsNoExample() {
        val (bundle, document) =
            ParsedPages(directory)
                .apply {
                    operator("densify", "pipeline") {
                        listOf(
                            section(
                                "Examples",
                                // The collection the subsections after it query, as densify's
                                // "Densification with Partitions" creates its coffee.
                                section(
                                    "Coffee Data",
                                    code("db.coffee.insertMany([{v: 1}, {v: 2}])"),
                                    code("db.coffee.createIndex({v: 1})"),
                                    section(
                                        "Read the Coffee",
                                        code("db.coffee.aggregate([])"),
                                        code("[{v: 1}, {v: 2}]"),
                                    ),
                                ),
                                // Sample documents alone, as bucketAuto's examples section shows
                                // its artwork.
                                section("Sample Artwork", code("{ _id: 1, title: \"Dancer\" }")),
                                // Dropping a collection nothing has used yet empties
                                // nothing: the section has nothing to run.
                                section("Drop Items", code("db.items.drop()")),
                                // A command beside a drop keeps the section listed.
                                section(
                                    "Drop After Read",
                                    code("db.items.find({})"),
                                    code("db.items.drop()"),
                                ),
                                // Code the grammar can't read may be the section's command.
                                section(
                                    "Unreadable Read",
                                    code("db.coffee.insertMany([{v: 3}])"),
                                    code("db.coffee.find({\$expr: 1, \$expr: 2})"),
                                ),
                            )
                        )
                    }
                }
                .build()
        val repository = Files.createDirectories(directory.resolve("repository"))
        val inventory =
            DocumentedExamples.capture(
                repository,
                bundle,
                document,
                ScenarioPlans.draft(document, "f".repeat(64)),
            )
        val examples = inventory.pages.single().examples
        assertEquals(
            listOf("Read the Coffee", "Drop After Read", "Unreadable Read"),
            examples.map { it.title },
        )
        assertEquals(ExampleStatus.UNSUPPORTED, examples.last().status)
        assertEquals(
            "DUPLICATE_KEY",
            examples.last().detail?.substringBefore(':'),
            examples.last().toString(),
        )
    }
}
