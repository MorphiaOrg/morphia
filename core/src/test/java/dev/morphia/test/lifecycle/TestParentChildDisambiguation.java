package dev.morphia.test.lifecycle;

import java.util.List;
import java.util.Map;

import dev.morphia.UpdateOptions;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.PrePersist;
import dev.morphia.query.filters.Filters;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static dev.morphia.query.updates.UpdateOperators.setOnInsert;

public class TestParentChildDisambiguation extends TestBase {

    @Test
    public void testUpdate() {
        withTestConfig(List.of(Parent.class, Child.class), () -> {
            getDs().find(Parent.class)
                    .filter(Filters.eq("name", "Fred"))
                    .update(new UpdateOptions().multi(true).upsert(true),
                            setOnInsert(Map.of("child", new Child("purple"))),
                            setOnInsert(Map.of("name", "Fred")));
            Parent parent = getDs().find(Parent.class).filter(Filters.eq("name", "Fred")).find().first();

            Assertions.assertNotNull(parent);
            Assertions.assertNotNull(parent.child);
            Assertions.assertEquals("purple", parent.child.color);
        });
    }
}

abstract class MorphiaDurable {
    @Id
    ObjectId id;

    @PrePersist
    public void prePersist(Document document) {
        document.remove("aFieldIDoNotWant");
    }
}

@Entity(value = "parent", useDiscriminator = false)
class Parent extends MorphiaDurable {
    Child child;

    String name;
}

@Entity
class Child {
    String color;

    public Child(String color) {
        this.color = color;
    }
}
