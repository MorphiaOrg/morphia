package dev.morphia.critter.criteria

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ContainersTest {
    private val src =
        mapOf(
            "a/Invoice.java" to
                """
                package a; import dev.morphia.annotations.*; import java.util.*;
                @Entity public class Invoice {
                    List<Address> addresses; Set<Address> seen; Address[] old; Map<String, Address> sites;
                    List<String> tags; Map<String, Integer> counts; byte[] blob; int[] numbers;
                    List<List<Address>> grid; Map<String, List<Address>> byRegion;
                    @Reference List<Invoice> related;
                    List raw; ArrayList<Address> concrete; TreeMap<String, Address> sorted;
                }""",
            "a/Address.java" to
                """
                package a; import dev.morphia.annotations.*;
                @Entity public class Address { @Property("c") String city; }""",
            "a/Category.java" to
                """
                package a; import dev.morphia.annotations.*; import java.util.*;
                @Entity public class Category { String name; List<Category> children; }""",
        )

    @Test
    fun chains() {
        val r = compile(src)
        assertTrue(r.success, r.errors.toString())
        val c = "a.InvoiceCriteria"
        assertEquals("addresses", r.path(c, "addresses"))
        assertEquals("addresses.c", r.path(c, "addresses", "city"))
        assertEquals("addresses.0.c", r.path(c, "addresses", step("at", 0), "city"))
        assertEquals("addresses.$.c", r.path(c, "addresses", "matched", "city"))
        assertEquals("addresses.$[].c", r.path(c, "addresses", "each", "city"))
        assertEquals("addresses.$[a].c", r.path(c, "addresses", step("filtered", "a"), "city"))
        assertEquals("sites.hq.c", r.path(c, "sites", step("key", "hq"), "city"))
        assertEquals("tags.0", r.path(c, "tags", step("at", 0)))
        assertEquals("counts.x", r.path(c, "counts", step("key", "x")))
        assertEquals(
            "children.children.name",
            r.path("a.CategoryCriteria", "children", "children", "name"),
        )
    }

    @Test
    fun shapes() {
        val r = compile(src)
        val c = "a.InvoiceCriteria"
        assertEquals("a.AddressCriteria\$ListNode", r.returnType(c, "seen"))
        assertEquals("a.AddressCriteria\$ListNode", r.returnType(c, "old"))
        assertEquals("a.AddressCriteria\$MapNode", r.returnType(c, "sites"))
        assertEquals("dev.morphia.criteria.PropertyPath", r.returnType(c, "blob"))
        assertEquals("dev.morphia.criteria.ListPropertyPath", r.returnType(c, "numbers"))
        assertEquals("dev.morphia.criteria.ListPropertyPath", r.returnType(c, "grid"))
        assertEquals("dev.morphia.criteria.MapPropertyPath", r.returnType(c, "byRegion"))
        assertEquals("dev.morphia.criteria.PropertyPath", r.returnType(c, "related"))
        assertEquals("dev.morphia.criteria.ListPropertyPath", r.returnType(c, "raw"))
        assertEquals("a.AddressCriteria\$ListNode", r.returnType(c, "concrete"))
        assertEquals("a.AddressCriteria\$MapNode", r.returnType(c, "sorted"))
    }

    @Test
    fun elementTypeGeneratedByAnotherProcessor() {
        val generator =
            object : javax.annotation.processing.AbstractProcessor() {
                var done = false

                override fun getSupportedAnnotationTypes() = setOf("*")

                override fun process(
                    a: MutableSet<out javax.lang.model.element.TypeElement>,
                    r: javax.annotation.processing.RoundEnvironment,
                ): Boolean {
                    if (!done) {
                        done = true
                        processingEnv.filer.createSourceFile("a.Late").openWriter().use {
                            it.write(
                                "package a; @dev.morphia.annotations.Entity public class Late { String city; }"
                            )
                        }
                        processingEnv.filer.createSourceFile("a.LateBase").openWriter().use {
                            it.write("package a; public class LateBase { String inherited; }")
                        }
                    }
                    return false
                }
            }
        val r =
            compile(
                mapOf(
                    "a/Early.java" to
                        """
                        package a; import dev.morphia.annotations.*;
                        @Entity public class Early {
                            java.util.List<? extends Late> bounded;
                            @Property(concreteClass = Late.class) Object thing;
                        }""",
                    // each alone in its entity, so that nothing else defers the type
                    "a/Lates.java" to
                        "package a; public class Lates extends java.util.ArrayList<Late> { }",
                    "a/ViaSubclass.java" to
                        "package a; @dev.morphia.annotations.Entity public class ViaSubclass { Lates lates; }",
                    "a/ViaConcrete.java" to
                        """
                        package a; import dev.morphia.annotations.*;
                        @Entity public class ViaConcrete { @Property(concreteClass = Late.class) Object thing; }""",
                    "a/Child.java" to
                        "package a; @dev.morphia.annotations.Entity public class Child extends LateBase { }",
                ),
                processors = listOf(generator),
            )
        assertTrue(r.success, r.errors.toString())
        assertEquals("inherited", r.path("a.ChildCriteria", "inherited"))
        assertEquals("lates.city", r.path("a.ViaSubclassCriteria", "lates", "city"))
        assertEquals("thing.city", r.path("a.ViaConcreteCriteria", "thing", "city"))
        assertEquals("bounded.city", r.path("a.EarlyCriteria", "bounded", "city"))
        assertEquals("thing.city", r.path("a.EarlyCriteria", "thing", "city"))
    }

    @Test
    fun mappedContainerClass() {
        // a collection class is stored as an array even when it is annotated: its fields are not in
        // the document
        val r =
            compile(
                mapOf(
                    "a/Address.java" to
                        "package a; @dev.morphia.annotations.Entity public class Address { String city; }",
                    "a/Addresses.java" to
                        "package a; @dev.morphia.annotations.Entity public class Addresses extends java.util.ArrayList<Address> { int count; }",
                    "a/Invoice.java" to
                        "package a; @dev.morphia.annotations.Entity public class Invoice { java.util.List<Addresses> nested; Addresses direct; }",
                )
            )
        assertTrue(r.success, r.errors.toString())
        assertEquals(
            "dev.morphia.criteria.ListPropertyPath",
            r.returnType("a.InvoiceCriteria", "nested"),
        )
        assertEquals("a.AddressCriteria\$ListNode", r.returnType("a.InvoiceCriteria", "direct"))
    }
}
