package dev.morphia.critter.criteria

import dev.morphia.criteria.ListPropertyPath
import java.lang.reflect.Modifier
import javax.lang.model.SourceVersion

/**
 * A problem that stops criteria generation; the processor reports its message as a compiler error.
 */
class CriteriaException(message: String) : RuntimeException(message)

/** How criteria classes and their accessors are named. */
object Names {
    /**
     * No-argument operators a later version may put on the chain; reserved now so that it can't
     * break a property.
     */
    private val OPERATORS = setOf("exists", "unset", "inc", "dec", "pop", "currentDate")

    /**
     * Names a property accessor may not take, besides Java's keywords: the no-argument methods
     * every node has or inherits, read from the classes themselves so that one added to core later
     * is reserved too.
     */
    val RESERVED: Set<String> =
        generateSequence<Class<*>>(ListPropertyPath::class.java) { it.superclass }
            .flatMap { it.declaredMethods.asSequence() }
            .filter {
                it.parameterCount == 0 &&
                    (Modifier.isPublic(it.modifiers) || Modifier.isProtected(it.modifiers))
            }
            .map { it.name }
            .toSet() + OPERATORS

    /**
     * The accessor for a property: its name, or name + "_" when the name is reserved or a keyword.
     */
    fun accessor(property: String, allProperties: Set<String>): String {
        if (!SourceVersion.isIdentifier(property)) {
            // method discovery can produce one: get1st() is the property "1st"
            throw CriteriaException(
                "Property '$property' can't have an accessor: its name is not a Java identifier"
            )
        }
        if (property !in RESERVED && !SourceVersion.isKeyword(property)) {
            return property
        }
        val escaped = property + "_"
        if (escaped in allProperties) {
            throw CriteriaException(
                "Property '$property' needs the accessor '$escaped', which is another property"
            )
        }
        return escaped
    }

    /** Outer.Inner -> "Outer_InnerCriteria". */
    fun criteriaClass(nestedSimpleNames: List<String>): String =
        nestedSimpleNames.joinToString("_") + "Criteria"
}
