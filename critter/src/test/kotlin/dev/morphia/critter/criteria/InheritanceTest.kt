package dev.morphia.critter.criteria

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InheritanceTest {
    private val src =
        mapOf(
            "a/Base.java" to "package a; public abstract class Base { Long age; String label; }",
            "a/Animal.java" to
                """
                package a; import dev.morphia.annotations.*;
                @Entity public abstract class Animal extends Base { @Id String name; }""",
            "a/Dog.java" to "package a; public class Dog extends Animal { boolean barks; }",
            "a/Box.java" to "package a; public class Box<T> { T value; java.util.List<T> items; }",
            "a/AddressBox.java" to
                """
                package a; import dev.morphia.annotations.*;
                @Entity public class AddressBox extends Box<Address> { }""",
            "a/OpenBox.java" to
                """
                package a; import dev.morphia.annotations.*;
                @Entity public class OpenBox<T> extends Box<T> { java.util.List<? extends Address> bounded; }""",
            "a/Address.java" to
                "package a; @dev.morphia.annotations.Entity public class Address { String city; }",
            "a/Shape.java" to
                "package a; @dev.morphia.annotations.Entity public interface Shape { }",
            "a/Circle.java" to "package a; public class Circle implements Shape { double radius; }",
            "a/Holder.java" to
                """
                package a; import dev.morphia.annotations.*;
                @Entity public class Holder { @Property(concreteClass = Address.class) Object thing; }""",
        )

    @Test
    fun flattening() {
        val r = compile(src)
        assertTrue(r.success, r.errors.toString())
        assertEquals(
            setOf(
                "a.AnimalCriteria",
                "a.DogCriteria",
                "a.AddressBoxCriteria",
                "a.OpenBoxCriteria",
                "a.AddressCriteria",
                "a.ShapeCriteria",
                "a.CircleCriteria",
                "a.HolderCriteria",
            ),
            r.generated.keys,
        )
        assertEquals(
            "radius",
            r.path("a.CircleCriteria", "radius"),
        ) // mapped only through its interface
        assertEquals("age", r.path("a.AnimalCriteria", "age"))
        assertEquals("_id", r.path("a.DogCriteria", "name"))
        assertEquals("label", r.path("a.DogCriteria", "label"))
        assertEquals("barks", r.path("a.DogCriteria", "barks"))
    }

    @Test
    fun generics() {
        val r = compile(src)
        assertEquals("value.city", r.path("a.AddressBoxCriteria", "value", "city"))
        assertEquals("a.AddressCriteria\$ListNode", r.returnType("a.AddressBoxCriteria", "items"))
        assertEquals(
            "dev.morphia.criteria.PropertyPath",
            r.returnType("a.OpenBoxCriteria", "value"),
        )
        assertEquals(
            "dev.morphia.criteria.ListPropertyPath",
            r.returnType("a.OpenBoxCriteria", "items"),
        )
        assertEquals("a.AddressCriteria\$ListNode", r.returnType("a.OpenBoxCriteria", "bounded"))
        assertEquals("thing.city", r.path("a.HolderCriteria", "thing", "city"))
    }

    @Test
    fun redeclaredProperty() {
        // as in both mappers, a field that hides a superclass's field fails the mapping
        val fields =
            compile(
                mapOf(
                    "a/Base.java" to "package a; public class Base { String label; }",
                    "a/Dog.java" to
                        """
                        package a; import dev.morphia.annotations.*;
                        @Entity public class Dog extends Base { @Property("l") String label; }""",
                )
            )
        assertEquals(listOf("Field 'label' in a.Dog shadows a field in a.Base"), fields.errors)

        // under method discovery the subclass's accessors decide
        val methods =
            compile(
                mapOf(
                    "a/Base.java" to
                        "package a; public class Base { public String getLabel() { return null; } public void setLabel(String s) { } }",
                    "a/Dog.java" to
                        """
                        package a; import dev.morphia.annotations.*;
                        @Entity public class Dog extends Base {
                            @Property("l") public String getLabel() { return null; } public void setLabel(String s) { }
                        }""",
                ),
                options = listOf("-Amorphia.propertyDiscovery=methods"),
            )
        assertTrue(methods.success, methods.errors.toString())
        assertEquals("l", methods.path("a.DogCriteria", "label"))
    }

    @Test
    fun rawSuperclass() {
        // the mappers keep a raw superclass's declared types and read its type variables as Object
        val r =
            compile(
                mapOf(
                    "a/Address.java" to
                        "package a; @dev.morphia.annotations.Entity public class Address { String city; }",
                    "a/Base.java" to
                        "package a; public class Base<T extends Address> { T value; java.util.List<T> items; java.util.List<Address> fixed; }",
                    "a/Raw.java" to
                        "package a; @dev.morphia.annotations.Entity public class Raw extends Base { }",
                )
            )
        assertTrue(r.success, r.errors.toString())
        assertEquals("dev.morphia.criteria.PropertyPath", r.returnType("a.RawCriteria", "value"))
        assertEquals(
            "dev.morphia.criteria.ListPropertyPath",
            r.returnType("a.RawCriteria", "items"),
        )
        assertEquals("a.AddressCriteria\$ListNode", r.returnType("a.RawCriteria", "fixed"))
    }

    @Test
    fun concreteClass() {
        val r =
            compile(
                mapOf(
                    "a/Address.java" to
                        "package a; @dev.morphia.annotations.Entity public class Address { String city; }",
                    "a/Holder.java" to
                        """
                        package a; import dev.morphia.annotations.*; import java.util.*;
                        @Entity public class Holder {
                            @Property(concreteClass = ArrayList.class) List<Address> list;
                            @Property(concreteClass = TreeMap.class) Map<String, Address> map;
                        }""",
                    "a/Bean.java" to
                        """
                        package a; import dev.morphia.annotations.*;
                        @Entity public class Bean {
                            @Property(concreteClass = Address.class) public Object getThing() { return null; }
                            @Property("t") public void setThing(Object o) { }
                        }""",
                ),
                options = listOf("-Amorphia.propertyDiscovery=fields"),
            )
        assertTrue(r.success, r.errors.toString())
        assertEquals("a.AddressCriteria\$ListNode", r.returnType("a.HolderCriteria", "list"))
        assertEquals("a.AddressCriteria\$MapNode", r.returnType("a.HolderCriteria", "map"))

        // the setter's @Property replaces the getter's whole, concreteClass included
        val methods =
            compile(
                mapOf(
                    "a/Address.java" to
                        "package a; @dev.morphia.annotations.Entity public class Address { String city; }",
                    "a/Bean.java" to
                        """
                        package a; import dev.morphia.annotations.*;
                        @Entity public class Bean {
                            @Property(concreteClass = Address.class) public Object getThing() { return null; }
                            @Property("t") public void setThing(Object o) { }
                        }""",
                ),
                options = listOf("-Amorphia.propertyDiscovery=methods"),
            )
        assertEquals(
            "dev.morphia.criteria.PropertyPath",
            methods.returnType("a.BeanCriteria", "thing"),
        )
        assertEquals("t", methods.path("a.BeanCriteria", "thing"))
    }
}
