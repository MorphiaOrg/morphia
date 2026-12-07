package dev.morphia.critter.criteria

import dev.morphia.config.ManualMorphiaConfig
import dev.morphia.config.MorphiaConfig
import dev.morphia.critter.criteria.fixtures.Customer
import dev.morphia.critter.criteria.fixtures.Keyed
import dev.morphia.critter.criteria.fixtures.Line
import dev.morphia.critter.criteria.fixtures.LineBox
import dev.morphia.critter.criteria.fixtures.Order
import dev.morphia.critter.criteria.fixtures.RawBox
import dev.morphia.critter.criteria.fixtures.RawMidBox
import dev.morphia.critter.criteria.fixtures.Shadowing
import dev.morphia.critter.maven.fixtures.AbstractAnimal
import dev.morphia.critter.maven.fixtures.Cat
import dev.morphia.critter.maven.fixtures.CatStandIn
import dev.morphia.critter.maven.fixtures.Dog
import dev.morphia.critter.maven.fixtures.GetterId
import dev.morphia.critter.maven.fixtures.Named
import dev.morphia.mapping.CritterMapper
import dev.morphia.mapping.Mapper
import dev.morphia.mapping.NamingStrategy
import dev.morphia.mapping.PropertyDiscovery
import dev.morphia.mapping.ReflectiveMapper
import dev.morphia.mapping.codec.pojo.EntityModel
import dev.morphia.mapping.codec.pojo.critter.CritterEntityModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/**
 * The generated criteria must offer exactly the properties the mappers map, under the names they
 * store them by: for every fixture, each mapper's model is compared with the criteria class the
 * processor writes for the same class.
 */
@Suppress("DEPRECATION")
class CriteriaParityTest {
    private val fixtures =
        listOf(
            AbstractAnimal::class.java,
            Cat::class.java,
            CatStandIn::class.java,
            Dog::class.java,
            GetterId::class.java,
            Named::class.java,
            Customer::class.java,
            Line::class.java,
            Order::class.java,
            Keyed::class.java,
            LineBox::class.java,
            RawBox::class.java,
            RawMidBox::class.java,
            Shadowing::class.java,
        )

    @ParameterizedTest
    @CsvSource(
        "identity,FIELDS,reflection",
        "identity,FIELDS,critter",
        "identity,METHODS,reflection",
        "identity,METHODS,critter",
        "snakeCase,FIELDS,reflection",
        "snakeCase,FIELDS,critter",
        "snakeCase,METHODS,reflection",
        "snakeCase,METHODS,critter",
    )
    fun parity(naming: String, discovery: PropertyDiscovery, mapperType: String) {
        val strategy =
            if (naming == "identity") NamingStrategy.identity() else NamingStrategy.snakeCase()
        val config =
            ManualMorphiaConfig.configure().propertyNaming(strategy).propertyDiscovery(discovery)
        val options =
            listOf(
                "-Amorphia.propertyNaming=$naming",
                "-Amorphia.propertyDiscovery=${discovery.name.lowercase()}",
            )

        // a mapper per fixture: what one fixture's mapping does to the mapper must not decide
        // another's
        val models =
            fixtures.associateWith {
                runCatching { mapper(mapperType, config).mapEntity(it) }.getOrNull()
            }
        val accepted = models.filterValues { it != null }.mapValues { it.value!! }
        val rejected = models.filterValues { it == null }.keys
        // the critter mapper falls back to reflection when it can't generate a model, which would
        // compare against reflection twice
        if (mapperType == "critter") {
            val reflective = accepted.filterValues { it !is CritterEntityModel }.keys
            assertTrue(reflective.isEmpty(), "not generated: ${reflective.map { it.simpleName }}")
        }
        // a field that hides a superclass's is a mapping error; an @IdField naming a field names no
        // property as methods
        val expected =
            if (discovery == PropertyDiscovery.FIELDS) Shadowing::class.java else Keyed::class.java
        assertEquals(setOf<Class<*>>(expected), rejected)
        val order = accepted.getValue(Order::class.java).properties.map { it.name }
        assertTrue(
            order.containsAll(listOf("id", "customer", "primary", "lines", "linesByKey", "path")),
            order.toString(),
        )

        // an error stops everything in its round from being written, so each rejected fixture is
        // processed alone
        for (fixture in rejected) {
            assertTrue(
                process(listOf(fixture.name), options).errors.isNotEmpty(),
                "${fixture.name} should be rejected",
            )
        }

        val result = process(accepted.keys.map { it.name }, options)
        assertTrue(result.success, result.errors.toString())
        val mapper = mapper(mapperType, config)
        for ((fixture, model) in accepted) {
            compare(result, fixture, model, mapper)
        }
    }

    private fun compare(
        result: Compilation,
        fixture: Class<*>,
        model: EntityModel,
        mapper: Mapper,
    ) {
        val criteria = fixture.name + "Criteria"
        val names = model.properties.map { it.name }.toSet()
        val statics = result.accessors(criteria)
        assertEquals(names.map { Names.accessor(it, names) }.toSet(), statics, criteria)

        for (property in model.properties) {
            val where = "${fixture.simpleName}.${property.name}"
            val accessor = Names.accessor(property.name, names)
            assertEquals(property.mappedName, result.path(criteria, accessor), where)
            val returned = result.returnType(criteria, accessor)
            val target = property.normalizedType
            val container =
                when {
                    Map::class.java.isAssignableFrom(property.type) -> "MapNode"
                    property.type.isArray ||
                        Collection::class.java.isAssignableFrom(property.type) -> "ListNode"
                    else -> "Node"
                }
            if (property.isReference) {
                assertEquals("dev.morphia.criteria.PropertyPath", returned, where)
            } else if (mapper.isMappable(target)) {
                assertEquals("${target.name}Criteria\$$container", returned, where)
            } else {
                // a plain path, list or map; the corpus has no nested containers, which
                // ContainersTest covers
                val plain =
                    when {
                        container == "MapNode" -> "MapPropertyPath"
                        container == "ListNode" && property.type != ByteArray::class.java ->
                            "ListPropertyPath"
                        else -> "PropertyPath"
                    }
                assertEquals("dev.morphia.criteria.$plain", returned, where)
            }
        }
    }

    private fun mapper(type: String, config: MorphiaConfig): Mapper =
        if (type == "critter") CritterMapper(config) else ReflectiveMapper(config)
}
