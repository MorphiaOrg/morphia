package com.example

import dev.morphia.config.MorphiaConfig
import dev.morphia.criteria.PropertyPath
import dev.morphia.mapping.CritterMapper
import dev.morphia.mapping.Mapper
import dev.morphia.mapping.NamingStrategy
import dev.morphia.mapping.ReflectiveMapper
import dev.morphia.mapping.codec.pojo.critter.CritterEntityModel
import java.lang.reflect.Modifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The criteria kapt generated must agree with what each mapper makes of the same classes. */
class ParityTest {
    private val config = MorphiaConfig.load().propertyNaming(NamingStrategy.snakeCase())

    @Test fun reflective() = check(ReflectiveMapper(config))

    @Test fun critter() = check(CritterMapper(config), generated = true)

    private fun check(mapper: Mapper, generated: Boolean = false) {
        assertEquals("addresses.c", city)
        assertEquals("invoices.customer_name", legacy)
        for (type in listOf(Invoice::class.java, Address::class.java, Legacy::class.java)) {
            val criteria = Class.forName(type.name + "Criteria")
            val missing = mutableListOf<String>()
            val model = mapper.mapEntity(type)
            // the critter mapper falls back to reflection when it can't generate a model, which would test reflection twice
            assertEquals(generated, model is CritterEntityModel, type.name)
            for (property in model.properties) {
                val accessor =
                    criteria.methods.firstOrNull {
                        it.name == property.name && it.parameterCount == 0 && Modifier.isStatic(it.modifiers)
                    }
                if (accessor == null) {
                    missing += property.name
                } else {
                    val path = (accessor.invoke(null) as PropertyPath).path()
                    val where = "${type.simpleName}.${property.name}"
                    assertEquals(property.mappedName, path, where)
                    // a reference ends the chain; a mapped type, or a collection of one, continues it
                    val target = property.normalizedType.name + "Criteria$"
                    val expected = !property.isReference && mapper.isMappable(property.normalizedType)
                    assertEquals(expected, accessor.returnType.name.startsWith(target), "$where returns ${accessor.returnType}")
                }
            }
            // only a property whose name is not a legal Java identifier goes without an accessor
            assertEquals(if (type == Invoice::class.java) listOf("default") else emptyList(), missing, type.name)
        }
    }
}
