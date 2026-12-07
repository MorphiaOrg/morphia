package dev.morphia.criteria;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class TestPropertyPath {
    @Test
    public void paths() {
        assertEquals("", new PropertyPath(null).path());
        assertEquals("a", new PropertyPath("a").toString());
        assertEquals("tags.0", new ListPropertyPath("tags").at(0).path());
        assertEquals("tags.$", new ListPropertyPath("tags").matched().path());
        assertEquals("tags.$[]", new ListPropertyPath("tags").each().path());
        assertEquals("tags.$[t]", new ListPropertyPath("tags").filtered("t").path());
        assertEquals("sites.hq", new MapPropertyPath("sites").key("hq").path());
    }

    @Test
    public void child() {
        class Node extends PropertyPath {
            Node(String path) {
                super(path);
            }

            String next(String name) {
                return child(name);
            }
        }
        assertEquals("c", new Node(null).next("c"));
        assertEquals("addresses.c", new Node("addresses").next("c"));
    }

    @Test
    public void rejectsSegmentsThatWouldCorruptThePath() {
        assertThrows(IllegalArgumentException.class, () -> new ListPropertyPath("tags").at(-1));
        assertThrows(IllegalArgumentException.class, () -> new ListPropertyPath("tags").filtered("1x"));
        assertThrows(IllegalArgumentException.class, () -> new ListPropertyPath("tags").filtered(""));
        assertThrows(IllegalArgumentException.class, () -> new MapPropertyPath("sites").key("a.b"));
        assertThrows(IllegalArgumentException.class, () -> new MapPropertyPath("sites").key(""));
        assertThrows(IllegalArgumentException.class, () -> new MapPropertyPath("sites").key("$x"));
        assertThrows(IllegalArgumentException.class, () -> new MapPropertyPath("sites").key("a\u0000b"));
    }
}
