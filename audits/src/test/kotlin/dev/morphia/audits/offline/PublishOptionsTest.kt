package dev.morphia.audits.offline

import dev.morphia.audits.publish.PublishOptions
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class PublishOptionsTest {
    private val paths = listOf("findings.json", "policy.json", "journal.json", "pom.xml", "o/r")

    @Test
    fun publishFlagsParseInAnyOrder() {
        listOf(
                paths + listOf("--skip-carried", "--publish"),
                paths + listOf("--publish", "--skip-carried"),
            )
            .forEach { args ->
                val options = PublishOptions.parse(args)
                assertEquals(paths, options.paths)
                assertTrue(options.publish)
                assertTrue(options.skipCarried)
            }
        val plain = PublishOptions.parse(paths)
        assertFalse(plain.publish)
        assertFalse(plain.skipCarried)
    }

    @Test
    fun anUnknownOrRepeatedFlagIsRefused() {
        assertThrows<IllegalArgumentException> { PublishOptions.parse(paths + "--bogus") }
        assertThrows<IllegalArgumentException> {
            PublishOptions.parse(paths + listOf("--publish", "--publish"))
        }
        assertThrows<IllegalArgumentException> { PublishOptions.parse(paths.dropLast(1)) }
    }
}
