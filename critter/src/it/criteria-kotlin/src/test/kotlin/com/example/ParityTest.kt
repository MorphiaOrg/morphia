package com.example

import dev.morphia.config.MorphiaConfig
import dev.morphia.criteria.PropertyPath
import dev.morphia.mapping.CritterMapper
import dev.morphia.mapping.Mapper
import dev.morphia.mapping.NamingStrategy
import dev.morphia.mapping.ReflectiveMapper
import java.lang.reflect.Modifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The criteria kapt generated must agree with what each mapper makes of the same classes. */
class ParityTest {
    private val config = MorphiaConfig.load().propertyNaming(NamingStrategy.snakeCase())

    @Test fun reflective() = check(ReflectiveMapper(config))

    @Test fun critter() = check(CritterMapper(config))

    private fun check(mapper: Mapper) {
        assertEquals("addresses.c", city)
        assertEquals("invoices.customer_name", legacy)
        for (type in listOf(Invoice::class.java, Address::class.java, Legacy::class.java)) {
            val criteria = Class.forName(type.name + "Criteria")
            val missing = mutableListOf<String>()
            for (property in mapper.mapEntity(type).properties) {
                val accessor =
                    criteria.methods.firstOrNull {
                        it.name == property.name && it.parameterCount == 0 && Modifier.isStatic(it.modifiers)
                    }
                if (accessor == null) {
                    missing += property.name
                } else {
                    val path = (accessor.invoke(null) as PropertyPath).path()
                    assertEquals(property.mappedName, path, "${type.simpleName}.${property.name}")
                }
            }
            // only a property whose name is not a legal Java identifier goes without an accessor
            assertEquals(if (type == Invoice::class.java) listOf("default") else emptyList(), missing, type.name)
        }
    }
}
