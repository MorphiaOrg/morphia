package dev.morphia.critter.criteria

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class NamesTest {
    @Test
    fun accessors() {
        assertEquals("city", Names.accessor("city", setOf("city")))
        for (name in
            listOf(
                "path",
                "matched",
                "each",
                "toString",
                "hashCode",
                "getClass",
                "clone",
                "exists",
                "unset",
                "inc",
                "dec",
                "pop",
                "currentDate",
                "default",
                "class",
                "new",
            )) {
            assertEquals(name + "_", Names.accessor(name, setOf(name)), name)
        }
        for (name in listOf("at", "key", "filtered", "child", "equals")) { // these take arguments
            assertEquals(name, Names.accessor(name, setOf(name)), name)
        }
        val e =
            assertThrows(CriteriaException::class.java) {
                Names.accessor("path", setOf("path", "path_"))
            }
        assertEquals(
            "Property 'path' needs the accessor 'path_', which is another property",
            e.message,
        )
    }

    @Test
    fun classNames() {
        assertEquals("InvoiceCriteria", Names.criteriaClass(listOf("Invoice")))
        assertEquals("Outer_InnerCriteria", Names.criteriaClass(listOf("Outer", "Inner")))
    }
}
