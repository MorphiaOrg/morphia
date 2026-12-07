package dev.morphia.critter.criteria

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LinkingTest {
    private val money =
        "ext/Money.java" to "package ext; public class Money { public String currency; }"
    private val standIn =
        "a/MoneyStandIn.java" to
            """
            package a; import dev.morphia.annotations.*;
            @ExternalEntity(target = ext.Money.class) public class MoneyStandIn { @Property("cur") String currency; }"""
    private val invoice =
        "a/Invoice.java" to
            "package a; @dev.morphia.annotations.Entity public class Invoice { ext.Money price; java.util.List<ext.Money> fees; }"
    private val address =
        "lib/Address.java" to
            """package lib; import dev.morphia.annotations.*; @Entity public class Address { @Property("c") String city; }"""
    private val billing =
        "a/Invoice.java" to
            "package a; @dev.morphia.annotations.Entity public class Invoice { lib.Address billing; }"

    @Test
    fun standIn() {
        val r = compile(mapOf(money, standIn, invoice))
        assertTrue(r.success, r.errors.toString())
        assertEquals("price.cur", r.path("a.InvoiceCriteria", "price", "currency"))
        assertEquals("fees.cur", r.path("a.InvoiceCriteria", "fees", "currency"))
        assertEquals("cur", r.path("a.MoneyStandInCriteria", "currency"))
        assertEquals(setOf("a.InvoiceCriteria", "a.MoneyStandInCriteria"), r.generated.keys)
    }

    @Test
    fun twoStandIns() {
        val second =
            "a/MoneyStandIn2.java" to
                """
                package a; import dev.morphia.annotations.*;
                @ExternalEntity(target = ext.Money.class) public class MoneyStandIn2 { String currency; }"""
        val r =
            compile(
                mapOf(
                    money,
                    standIn,
                    second,
                    "a/Invoice.java" to
                        "package a; @dev.morphia.annotations.Entity public class Invoice { ext.Money price; }",
                )
            )
        assertTrue(r.success, r.errors.toString())
        assertEquals(
            "dev.morphia.criteria.PropertyPath",
            r.returnType("a.InvoiceCriteria", "price"),
        )
        assertEquals(
            listOf(
                "ext.Money has more than one stand-in (a.MoneyStandIn, a.MoneyStandIn2); " +
                    "'price' of a.Invoice is a plain path"
            ),
            r.warnings,
        )
    }

    @Test
    fun standInIdField() {
        val r =
            compile(
                mapOf(
                    money,
                    "a/MoneyStandIn.java" to
                        """
                        package a; import dev.morphia.annotations.*;
                        @ExternalEntity(target = ext.Money.class) @IdField("missing") public class MoneyStandIn { String currency; }""",
                )
            )
        assertEquals(listOf("@IdField(\"missing\") on ext.Money doesn't name a property"), r.errors)
    }

    @Test
    fun dependencyWithCriteria() {
        val lib = compile(mapOf(address))
        val app = compile(mapOf(billing), classpath = listOf(lib.output))
        assertTrue(app.success, app.errors.toString())
        assertEquals("billing.c", app.path("a.InvoiceCriteria", "billing", "city"))
        assertEquals(setOf("a.InvoiceCriteria"), app.generated.keys)
    }

    @Test
    fun dependencyWithoutCriteria() {
        val lib = compile(mapOf(address), options = listOf("-proc:none"))
        assertTrue(lib.generated.isEmpty())
        val app = compile(mapOf(billing), classpath = listOf(lib.output))
        assertTrue(app.success, app.errors.toString())
        assertEquals(
            "dev.morphia.criteria.PropertyPath",
            app.returnType("a.InvoiceCriteria", "billing"),
        )
    }

    @Test
    fun inheritedFromDependency() {
        val lib =
            compile(
                mapOf(
                    "lib/Audited.java" to
                        """
                        package lib; import dev.morphia.annotations.*;
                        public abstract class Audited { @Property("ts") private java.util.Date created; }"""
                )
            )
        val app =
            compile(
                mapOf(
                    "a/Order.java" to
                        "package a; @dev.morphia.annotations.Entity public class Order extends lib.Audited { }"
                ),
                classpath = listOf(lib.output),
            )
        assertTrue(app.success, app.errors.toString())
        assertEquals("ts", app.path("a.OrderCriteria", "created"))
    }
}
