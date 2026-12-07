package dev.morphia.critter.criteria

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.element.TypeElement
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CriteriaProcessorTest {
    @Test
    fun `leaves unmapped classes alone and claims nothing`() {
        val seen = mutableListOf<String>()
        val spy =
            object : AbstractProcessor() {
                override fun getSupportedAnnotationTypes() = setOf("java.lang.Deprecated")

                override fun process(a: MutableSet<out TypeElement>, r: RoundEnvironment): Boolean {
                    a.forEach { seen += it.qualifiedName.toString() }
                    return false
                }
            }
        val result =
            compile(
                mapOf(
                    "a/Plain.java" to "package a; @Deprecated public class Plain { String name; }"
                ),
                processors = listOf(spy),
            )
        assertTrue(result.success, result.errors.toString())
        assertTrue(result.generated.isEmpty())
        assertEquals(listOf("java.lang.Deprecated"), seen)
    }
}
