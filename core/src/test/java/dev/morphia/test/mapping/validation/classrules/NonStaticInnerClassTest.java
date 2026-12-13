package dev.morphia.test.mapping.validation.classrules;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.mapping.MappingException;
import dev.morphia.test.TestBase;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

public class NonStaticInnerClassTest extends TestBase {

    @Test
    public void testInValidInnerClass() {
        assertThrows(MappingException.class, () -> {
            getMapper().map(InValid.class);
        });
    }

    @Test
    public void testValidInnerClass() {
        getMapper().map(Valid.class);
    }

    @Entity
    private static class Valid {
        @Id
        private ObjectId id;
    }

    @Entity
    private class InValid {
        @Id
        private ObjectId id;
    }
}
