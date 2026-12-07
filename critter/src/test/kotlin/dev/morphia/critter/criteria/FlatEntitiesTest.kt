package dev.morphia.critter.criteria

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.element.TypeElement
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FlatEntitiesTest {
    private val invoice =
        "com/acme/Invoice.java" to
            """
            package com.acme;
            import dev.morphia.annotations.*;
            @Entity public class Invoice {
                @Id org.bson.types.ObjectId id;
                java.time.LocalDateTime orderDate;
                @Reference Person person;
                com.acme.geo.Address billing;
                Double total;
                String path;
                transient int cached;
                static int COUNT;
            }"""
    private val address =
        "com/acme/geo/Address.java" to
            """
            package com.acme.geo;
            import dev.morphia.annotations.*;
            @Entity public class Address { @Property("c") String city; com.acme.Invoice invoice; }"""
    private val person =
        "com/acme/Person.java" to
            """
            package com.acme;
            import dev.morphia.annotations.*;
            @Entity public class Person { @Id String name; }"""

    @Test
    fun storedNamesAndChains() {
        val r = compile(mapOf(invoice, address, person))
        assertTrue(r.success, r.errors.toString())
        assertEquals("_id", r.path("com.acme.InvoiceCriteria", "id"))
        assertEquals("orderDate", r.path("com.acme.InvoiceCriteria", "orderDate"))
        assertEquals("billing.c", r.path("com.acme.InvoiceCriteria", "billing", "city"))
        assertEquals(
            "billing.invoice.total",
            r.path("com.acme.InvoiceCriteria", "billing", "invoice", "total"),
        )
        assertEquals("c", r.path("com.acme.geo.AddressCriteria", "city"))
        assertEquals("path", r.path("com.acme.InvoiceCriteria", "path_"))
        assertEquals(
            "dev.morphia.criteria.PropertyPath",
            r.returnType("com.acme.InvoiceCriteria", "person"),
        )
        assertFalse(r.generated.getValue("com.acme.InvoiceCriteria").contains("cached"))
        assertFalse(r.generated.getValue("com.acme.InvoiceCriteria").contains("COUNT"))
        assertEquals(
            listOf(
                "Morphia criteria generation is experimental (naming: identity, discovery: fields, from defaults)"
            ),
            r.notes.filter { it.startsWith("Morphia") },
        )
        assertTrue(r.generated.getValue("com.acme.InvoiceCriteria").contains("Experiment.CRITERIA"))
    }

    @Test
    fun namingStrategyAndIdField() {
        val src =
            "a/Thing.java" to
                """
                package a; import dev.morphia.annotations.*;
                @Entity @IdField("legacyKey") public class Thing { String legacyKey; String firstName; }"""
        val r = compile(mapOf(src), options = listOf("-Amorphia.propertyNaming=snakeCase"))
        assertEquals("_id", r.path("a.ThingCriteria", "legacyKey"))
        assertEquals("first_name", r.path("a.ThingCriteria", "firstName"))
    }

    @Test
    fun configFile() {
        val src =
            "a/Thing.java" to
                "package a; @dev.morphia.annotations.Entity public class Thing { String firstName; }"
        val r =
            compile(
                mapOf(src),
                resources =
                    mapOf(
                        "META-INF/morphia-config.properties" to "morphia.property-naming=snakeCase"
                    ),
            )
        assertEquals("first_name", r.path("a.ThingCriteria", "firstName"))
        assertTrue(
            r.notes.any {
                it.endsWith(
                    "(naming: snakeCase, discovery: fields, from META-INF/morphia-config.properties)"
                )
            }
        )

        val bad = compile(mapOf(src), options = listOf("-Amorphia.propertyNaming=com.acme.Missing"))
        assertEquals(
            listOf("Naming strategy 'com.acme.Missing' is not on the annotation processor path"),
            bad.errors,
        )
    }

    @Test
    fun methodDiscovery() {
        val src =
            "a/Bean.java" to
                """
                package a; import dev.morphia.annotations.*;
                @Entity public class Bean {
                    private String hidden;
                    public String getDefault() { return null; } public void setDefault(String s) { }
                }"""
        val r = compile(mapOf(src), options = listOf("-Amorphia.propertyDiscovery=methods"))
        assertEquals("default", r.path("a.BeanCriteria", "default_"))
        assertFalse(r.generated.getValue("a.BeanCriteria").contains("hidden"))
    }

    @Test
    fun emptyEntityAndRounds() {
        // another processor generates a source in round one, forcing a second round
        val generator =
            object : AbstractProcessor() {
                var done = false

                override fun getSupportedAnnotationTypes() = setOf("*")

                override fun process(a: MutableSet<out TypeElement>, r: RoundEnvironment): Boolean {
                    if (!done) {
                        done = true
                        processingEnv.filer.createSourceFile("a.Late").openWriter().use {
                            it.write("package a; class Late {}")
                        }
                    }
                    return false
                }
            }
        val r =
            compile(
                mapOf(
                    "a/Empty.java" to
                        "package a; @dev.morphia.annotations.Entity public class Empty {}"
                ),
                processors = listOf(generator),
            )
        assertTrue(r.success, r.errors.toString())
        assertEquals(setOf("a.EmptyCriteria"), r.generated.keys - "a.Late")
    }

    @Test
    fun errors() {
        val digits =
            compile(
                mapOf(
                    "a/D.java" to
                        """package a; import dev.morphia.annotations.*; @Entity public class D { @Property("0") String zero; }"""
                )
            )
        assertEquals(
            listOf(
                "Property 'zero' of a.D is stored as '0', which MongoDB reads as an array index"
            ),
            digits.errors,
        )

        val clash =
            compile(
                mapOf(
                    "a/Outer.java" to
                        "package a; public class Outer { @dev.morphia.annotations.Entity public static class Inner {} }",
                    "a/Outer_Inner.java" to
                        "package a; @dev.morphia.annotations.Entity public class Outer_Inner {}",
                )
            )
        assertEquals(
            listOf(
                "a.Outer_InnerCriteria would be generated for both a.Outer.Inner and a.Outer_Inner"
            ),
            clash.errors,
        )
        assertTrue(clash.generated.isEmpty())

        val exists =
            compile(
                mapOf(
                    "a/Foo.java" to
                        "package a; @dev.morphia.annotations.Entity public class Foo { String name; }",
                    "a/FooCriteria.java" to "package a; public class FooCriteria {}",
                    "a/Good.java" to
                        "package a; @dev.morphia.annotations.Entity public class Good { String name; }",
                )
            )
        assertEquals(
            listOf("a.FooCriteria already exists; criteria for a.Foo cannot be generated"),
            exists.errors,
        )
        assertTrue(exists.generated.isEmpty(), exists.generated.keys.toString())

        val idField =
            compile(
                mapOf(
                    "a/T.java" to
                        """package a; import dev.morphia.annotations.*; @Entity @IdField("missing") public class T { String name; }"""
                )
            )
        assertEquals(listOf("@IdField(\"missing\") on a.T doesn't name a property"), idField.errors)

        val escaped =
            compile(
                mapOf(
                    "a/E.java" to
                        "package a; @dev.morphia.annotations.Entity public class E { String path; String path_; }"
                )
            )
        assertEquals(
            listOf("Property 'path' needs the accessor 'path_', which is another property"),
            escaped.errors,
        )
    }

    @Test
    fun nestedEntity() {
        val r =
            compile(
                mapOf(
                    "a/Outer.java" to
                        """
                        package a; import dev.morphia.annotations.*;
                        @Entity public class Outer { Inner inner; @Entity public static class Inner { String name; } }"""
                )
            )
        assertTrue(r.success, r.errors.toString())
        assertEquals("inner.name", r.path("a.OuterCriteria", "inner", "name"))
        assertEquals("name", r.path("a.Outer_InnerCriteria", "name"))
    }

    @Test
    fun entityGeneratedByAnotherProcessor() {
        val generator =
            object : AbstractProcessor() {
                var done = false

                override fun getSupportedAnnotationTypes() = setOf("*")

                override fun process(a: MutableSet<out TypeElement>, r: RoundEnvironment): Boolean {
                    if (!done) {
                        done = true
                        processingEnv.filer.createSourceFile("a.Address").openWriter().use {
                            it.write(
                                "package a; @dev.morphia.annotations.Entity public class Address { String city; }"
                            )
                        }
                    }
                    return false
                }
            }
        val r =
            compile(
                mapOf(
                    "a/Invoice.java" to
                        "package a; @dev.morphia.annotations.Entity public class Invoice { Address billing; String total; }"
                ),
                processors = listOf(generator),
            )
        assertTrue(r.success, r.errors.toString())
        assertEquals("billing.city", r.path("a.InvoiceCriteria", "billing", "city"))
    }

    @Test
    fun namesThatNeedCare() {
        val r =
            compile(
                mapOf(
                    "a/Odd.java" to
                        """
                        package a; import dev.morphia.annotations.*;
                        @Entity public class Odd {
                            @Property("line\nbreak\"quote\\") String odd;
                            Level level;
                            @Entity public enum Level { LOW }
                            public String getName() { return null; } public void setName(String s) { }
                        }"""
                )
            )
        assertTrue(r.success, r.errors.toString())
        assertEquals("line\nbreak\"quote\\", r.path("a.OddCriteria", "odd"))
        assertEquals("dev.morphia.criteria.PropertyPath", r.returnType("a.OddCriteria", "level"))
        assertEquals(setOf("a.OddCriteria"), r.generated.keys)

        val methods =
            compile(
                mapOf(
                    "a/M.java" to
                        """
                        package a; import dev.morphia.annotations.*;
                        @Entity public class M {
                            @Property("getter") public String getName() { return null; }
                            @Property("setter") public void setName(String s) { }
                        }"""
                ),
                options = listOf("-Amorphia.propertyDiscovery=methods"),
            )
        assertEquals("setter", methods.path("a.MCriteria", "name"))

        val digit =
            compile(
                mapOf(
                    "a/N.java" to
                        """
                        package a; import dev.morphia.annotations.*;
                        @Entity public class N { public String get1st() { return null; } public void set1st(String s) { } }"""
                ),
                options = listOf("-Amorphia.propertyDiscovery=methods"),
            )
        assertEquals(
            listOf("Property '1st' can't have an accessor: its name is not a Java identifier"),
            digit.errors,
        )
    }

    @Test
    fun entityNamedLikeAJavaLangClass() {
        // generated code names java.lang.String in full: the entity's package has its own String
        val r =
            compile(
                mapOf(
                    "a/String.java" to
                        "package a; @dev.morphia.annotations.Entity public class String { int count; }"
                )
            )
        assertTrue(r.success, r.errors.toString())
        assertEquals("count", r.path("a.StringCriteria", "count"))
    }
}
