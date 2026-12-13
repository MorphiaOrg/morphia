package dev.morphia.test.mapping.lazy;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.morphia.mapping.experimental.MorphiaReference;
import dev.morphia.test.mapping.ProxyTestBase;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static dev.morphia.mapping.experimental.MorphiaReference.wrap;
import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@Tag("references")
public class TestLazyLoadingWithInterfaces extends ProxyTestBase {
    @SuppressWarnings("unchecked")
    @Test
    public void interfaces() {
        getMapper().map(InterfaceA.class, InterfaceB.class, ClassA.class, ClassB1.class, ClassB2.class);

        final ClassB1 b1 = new ClassB1("Sandor Clegane");

        final ClassB2 b2 = new ClassB2(42);

        getDs().save(asList(b1, b2));
        final ClassA a = new ClassA();
        a.b = b1;
        a.reference = MorphiaReference.wrap(getDs(), b2);

        final List<InterfaceB> list = asList(b1, b2);
        final Set<InterfaceB> set = new HashSet<>(list);
        final Map<String, InterfaceB> map = new HashMap<>();
        map.put("key1", b1);
        map.put("key2", b2);

        a.set = wrap(getDs(), set);
        a.list = wrap(getDs(), list);
        a.map = wrap(getDs(), map);

        getDs().save(a);

        final ClassA first = getDs().find(ClassA.class).first();

        assertNotNull(first.b);
        assertEquals(first.b.getId(), b1.getId());

        assertNotNull(first.reference);
        assertEquals(first.reference.get(), b2);

        assertNotNull(first.map);
        assertEquals(first.map.get(), map);

        assertNotNull(first.list);
        assertEquals(first.list.get(), list);

        assertNotNull(first.set);
        assertEquals(first.set.get(), set);
    }

}
