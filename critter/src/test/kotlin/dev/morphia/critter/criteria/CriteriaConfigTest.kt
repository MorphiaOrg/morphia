package dev.morphia.critter.criteria

import dev.morphia.mapping.PropertyDiscovery
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

@Suppress("DEPRECATION")
class CriteriaConfigTest {
    private val file = "morphia.property-naming=snakeCase\nmorphia.property-discovery=methods\n"

    private fun resource(text: String?) = { path: String ->
        if (path == "META-INF/morphia-config.properties") text?.byteInputStream() else null
    }

    @Test
    fun defaults() {
        val c = loadCriteriaConfig(emptyMap(), resource(null))
        assertEquals("firstName", c.config.propertyNaming().apply("firstName"))
        assertEquals(PropertyDiscovery.FIELDS, c.config.propertyDiscovery())
        assertEquals("identity", c.naming)
        assertEquals("defaults", c.source)
    }

    @Test
    fun fileThenOptions() {
        val fromFile = loadCriteriaConfig(emptyMap(), resource(file))
        assertEquals("first_name", fromFile.config.propertyNaming().apply("firstName"))
        assertEquals(PropertyDiscovery.METHODS, fromFile.config.propertyDiscovery())
        assertEquals("snakeCase", fromFile.naming)
        assertEquals("META-INF/morphia-config.properties", fromFile.source)

        val both = loadCriteriaConfig(mapOf("morphia.propertyNaming" to "identity"), resource(file))
        assertEquals("firstName", both.config.propertyNaming().apply("firstName"))
        assertEquals(PropertyDiscovery.METHODS, both.config.propertyDiscovery())
        assertEquals("META-INF/morphia-config.properties and processor options", both.source)

        val options =
            loadCriteriaConfig(mapOf("morphia.propertyDiscovery" to "methods"), resource(null))
        assertEquals(PropertyDiscovery.METHODS, options.config.propertyDiscovery())
        assertEquals("processor options", options.source)
    }

    @Test
    fun unloadableStrategy() {
        val e =
            assertThrows(CriteriaException::class.java) {
                loadCriteriaConfig(
                    mapOf("morphia.propertyNaming" to "com.acme.Missing"),
                    resource(null),
                )
            }
        assertEquals(
            "Naming strategy 'com.acme.Missing' is not on the annotation processor path",
            e.message,
        )
    }

    @Test
    fun unknownDiscovery() {
        val e =
            assertThrows(CriteriaException::class.java) {
                loadCriteriaConfig(mapOf("morphia.propertyDiscovery" to "both"), resource(null))
            }
        assertEquals("Property discovery is 'fields' or 'methods', not 'both'", e.message)
    }

    @Test
    fun notANamingStrategy() {
        val e =
            assertThrows(CriteriaException::class.java) {
                loadCriteriaConfig(
                    mapOf("morphia.propertyNaming" to "java.lang.String"),
                    resource(null),
                )
            }
        assertEquals("Naming strategy 'java.lang.String' is not a NamingStrategy", e.message)
    }
}
