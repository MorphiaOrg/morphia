package dev.morphia.test.mapping.codec;

import java.util.BitSet;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.query.filters.Filters;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import static java.util.List.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

public class BitSetCodecTest extends TestBase {
    public BitSetCodecTest() {
        super(buildConfig()
                .packages(of("dev.morphia.test.mapping.codec")));
    }

    @Entity(value = "ClassWithBitSet")
    public static class ClassWithBitSet {
        public @Id Long id;
        public BitSet bits;

        ClassWithBitSet() {
        }

        ClassWithBitSet(long id, BitSet bits) {
            this.id = id;
            this.bits = bits;
        }
    }

    @Test
    public void testBitSetBasicUsage() {
        ClassWithBitSet testClass = new ClassWithBitSet(1L, new BitSet());
        testClass.bits.set(4);
        testClass.bits.set(44);
        getDs().save(testClass);
        getMapper().map(ClassWithBitSet.class);

        ClassWithBitSet found = getDs().find(ClassWithBitSet.class).filter(Filters.eq("id", testClass.id)).first();
        assertEquals(false, found.bits.get(3));
        assertEquals(true, found.bits.get(4));
        assertEquals(false, found.bits.get(5));
        assertEquals(false, found.bits.get(43));
        assertEquals(true, found.bits.get(44));
        assertEquals(false, found.bits.get(45));
    }

    @Test
    public void testBitSetEmptyCase() {
        ClassWithBitSet testClass = new ClassWithBitSet(1, new BitSet());
        getDs().save(testClass);
        getMapper().map(ClassWithBitSet.class);

        ClassWithBitSet found = getDs().find(ClassWithBitSet.class).filter(Filters.eq("id", testClass.id)).first();
        for (int i = 0; i < found.bits.size(); ++i) {
            assertEquals(false, found.bits.get(i));
        }
    }

    @Test
    public void testBitSetNullCase() {
        ClassWithBitSet testClass = new ClassWithBitSet(1, null);
        getDs().save(testClass);
        getMapper().map(ClassWithBitSet.class);

        ClassWithBitSet found = getDs().find(ClassWithBitSet.class).filter(Filters.eq("id", testClass.id)).first();
        assertNotNull(found);
        assertNull(found.bits);
    }

    @Test
    public void testBitSetDecodeLegacyFormat() {
        // create a Document that describe a ClassWithBitSet object with a legacy BitSet in it
        String bitSetInLegacyFormat = "{\"words\": [{\"$numberLong\": \"16\"}, {\"$numberLong\": \"-3\"}], \"wordsInUse\": {\"$numberInt\": \"2\"}, \"sizeIsSticky\":false}";
        String containingObject = "{\"_id\":{\"$numberLong\":\"2\"}, \"_t\":\"" + ClassWithBitSet.class.getName() + "\", \"bits\":"
                + bitSetInLegacyFormat + "}";

        // insert our legacy-style object
        insert("ClassWithBitSet", of(Document.parse(containingObject)));

        // retrieve document, make sure it's still the same
        ClassWithBitSet result = getDs().find(ClassWithBitSet.class).filter(Filters.eq("_id", 2L)).first();
        assertNotNull(result);
        assertEquals(false, result.bits.get(3));
        assertEquals(true, result.bits.get(4));
        assertEquals(false, result.bits.get(5));
        assertEquals(true, result.bits.get(64));
        assertEquals(false, result.bits.get(65));
        assertEquals(true, result.bits.get(66));
    }

}
