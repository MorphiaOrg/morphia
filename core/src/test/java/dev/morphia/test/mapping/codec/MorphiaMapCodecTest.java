package dev.morphia.test.mapping.codec;

import java.util.Map;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.test.TestBase;

import org.bson.BsonNull;
import org.junit.jupiter.api.Test;

import static java.util.List.of;
import static org.junit.jupiter.api.Assertions.*;

public class MorphiaMapCodecTest extends TestBase {

    public MorphiaMapCodecTest() {
        super(buildConfig().packages(of("dev.morphia.test.mapping.codec")));
    }

    @Test
    public void testBasicUsage() {
        var testClass = new SomeClass(1L, "value");
        getDs().save(testClass);

        var found = getDs().aggregate(SomeClass.class).execute(Map.class).toList();
        assertNotNull(found);
        assertEquals(1, found.size());
        var value = found.get(0);
        assertEquals(3, value.size());
        assertEquals("value", value.get("data"));
        assertEquals(1L, value.get("_id"));
        assertEquals(SomeClass.class.getName(), value.get("_t"));
    }

    @Test
    public void testNullCase() {
        var testClass = new SomeClass(1L, BsonNull.VALUE);
        getDs().save(testClass);

        var found = getDs().aggregate(SomeClass.class).execute(Map.class).toList();
        assertNotNull(found);
        assertEquals(1, found.size());
        var value = found.get(0);
        assertEquals(3, value.size());
        assertNull(value.get("data"));
        assertEquals(1L, value.get("_id"));
        assertEquals(SomeClass.class.getName(), value.get("_t"));
    }

    @Entity(value = "SomeClass")
    static class SomeClass {
        public SomeClass(Long id, Object data) {
            this.id = id;
            this.data = data;
        }

        public @Id Long id;
        public Object data;
    }
}