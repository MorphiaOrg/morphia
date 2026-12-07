package dev.morphia.critter.criteria

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CriteriaWriterTest {
    private val address =
        """
        package com.acme;
        public final class AddressCriteria {
            public static class Node extends dev.morphia.criteria.PropertyPath { public Node(String p) { super(p); } }
            public static class ListNode extends Node { public ListNode(String p) { super(p); } }
            public static class MapNode extends dev.morphia.criteria.PropertyPath { public MapNode(String p) { super(p); } }
        }"""

    @Test
    fun everyShape() {
        val target = "com.acme.AddressCriteria"
        val model =
            CriteriaClass(
                "com.acme",
                "InvoiceCriteria",
                "com.acme.Invoice",
                listOf(
                    CriteriaProperty("total", "t\"\\", Shape.VALUE, null),
                    CriteriaProperty("tags", "tags", Shape.VALUE_LIST, null),
                    CriteriaProperty("counts", "counts", Shape.VALUE_MAP, null),
                    CriteriaProperty("billing", "billing", Shape.ENTITY, target),
                    CriteriaProperty("addresses", "addresses", Shape.ENTITY_LIST, target),
                    CriteriaProperty("sites", "sites", Shape.ENTITY_MAP, target),
                ),
            )
        val r =
            compile(
                mapOf(
                    "com/acme/InvoiceCriteria.java" to CriteriaWriter.write(model),
                    "com/acme/AddressCriteria.java" to address,
                    "com/acme/Invoice.java" to "package com.acme; public class Invoice {}",
                )
            )
        assertTrue(r.success, r.errors.toString())
        val c = "com.acme.InvoiceCriteria"
        assertEquals("dev.morphia.criteria.PropertyPath", r.returnType(c, "total"))
        assertEquals("dev.morphia.criteria.ListPropertyPath", r.returnType(c, "tags"))
        assertEquals("dev.morphia.criteria.MapPropertyPath", r.returnType(c, "counts"))
        assertEquals("com.acme.AddressCriteria\$Node", r.returnType(c, "billing"))
        assertEquals("com.acme.AddressCriteria\$ListNode", r.returnType(c, "addresses"))
        assertEquals("com.acme.AddressCriteria\$MapNode", r.returnType(c, "sites"))
        assertEquals("t\"\\", r.path(c, "total"))
        assertEquals("addresses", r.path(c, "addresses"))
    }
}
