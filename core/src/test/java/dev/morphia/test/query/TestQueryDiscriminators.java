package dev.morphia.test.query;

import java.util.List;
import java.util.stream.Stream;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.query.MorphiaQuery;
import dev.morphia.test.TestBase;
import dev.morphia.test.query.proxies.ProxiedAnimal;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static dev.morphia.query.filters.Filters.eq;

/**
 * Covers the discriminator filter a query adds for its entity type. As in 2.5 (#2833), a type that's alone in its
 * collection gets no filter unless polymorphic queries are enabled.
 */
public class TestQueryDiscriminators extends TestBase {
    @Test
    public void limitsToTheTypeAndItsSubtypesWhenPolymorphic() {
        withConfig(buildConfig(Animal.class, Dog.class, Puppy.class).enablePolymorphicQueries(true), () -> {
            Assertions.assertEquals(in(Animal.class, Dog.class, Puppy.class), queryDocument(Animal.class));
            Assertions.assertEquals(in(Dog.class, Puppy.class), queryDocument(Dog.class));
        });
    }

    @Test
    public void limitsToTheTypeAlone() {
        withConfig(buildConfig(Animal.class, Dog.class, Puppy.class).enablePolymorphicQueries(false), () -> {
            Assertions.assertEquals(in(Animal.class), queryDocument(Animal.class));
        });
    }

    @Test
    public void leavesQueriesByIdOrDiscriminatorAlone() {
        withConfig(buildConfig(Animal.class, Dog.class, Puppy.class).enablePolymorphicQueries(true), () -> {
            ObjectId id = new ObjectId();
            Assertions.assertEquals(new Document("_id", id), document(getDs().find(Animal.class).filter(eq("_id", id))));
            Document byDiscriminator = new Document("_t", discriminator(Dog.class));
            Assertions.assertEquals(byDiscriminator, document(getDs().find(Animal.class, byDiscriminator)));

            // clashing clauses on one field move to $and (#4838), which still counts as selecting by that field
            ObjectId other = new ObjectId();
            Assertions.assertEquals(new Document("$and", List.of(new Document("_id", id), new Document("_id", other))),
                    document(getDs().find(Animal.class).filter(eq("_id", id), eq("_id", other))));
            Assertions.assertEquals(
                    new Document("$and", List.of(byDiscriminator, new Document("_t", discriminator(Puppy.class)))),
                    document(getDs().find(Animal.class, byDiscriminator).disableValidation().filter(eq("_t",
                            discriminator(Puppy.class)))));
        });
    }

    @Test
    public void proxiesQueryAsTheirEntity() {
        withConfig(buildConfig(Animal.class, Dog.class, Puppy.class).enablePolymorphicQueries(false), () -> {
            Assertions.assertEquals(in(Animal.class), queryDocument(ProxiedAnimal.class));
        });
    }

    @Test
    public void addsNothingForTheOnlyTypeInItsCollection() {
        withTestConfig(buildConfig().enablePolymorphicQueries(false), List.of(Solo.class), () -> {
            Assertions.assertEquals(new Document(), queryDocument(Solo.class));
        });
    }

    @Test
    public void findsDocumentsWithoutADiscriminatorWhenTheTypeIsAloneInItsCollection() {
        withTestConfig(buildConfig().enablePolymorphicQueries(false), List.of(Solo.class), () -> {
            getDatabase().getCollection("solos").insertOne(new Document("name", "written elsewhere"));

            Solo found = getDs().find(Solo.class).first();
            Assertions.assertNotNull(found, "a document with no discriminator should still load as the only type mapped there");
            Assertions.assertEquals("written elsewhere", found.name);
        });
    }

    @Test
    public void limitsToTheTypeOnceAnotherSharesItsCollection() {
        withTestConfig(buildConfig().enablePolymorphicQueries(false), List.of(Solo.class), () -> {
            Assertions.assertEquals(new Document(), queryDocument(Solo.class));

            getMapper().map(List.of(SoloTwin.class));
            Assertions.assertEquals(in(Solo.class), queryDocument(Solo.class));
        });
    }

    @Test
    public void polymorphicQueriesLimitEvenTheOnlyType() {
        withTestConfig(buildConfig().enablePolymorphicQueries(true), List.of(Solo.class), () -> {
            Assertions.assertEquals(in(Solo.class), queryDocument(Solo.class));
        });
    }

    @Test
    public void addsNothingWithoutADiscriminator() {
        withTestConfig(List.of(Plain.class), () -> {
            Assertions.assertEquals(new Document(), queryDocument(Plain.class));
        });
    }

    private Document in(Class<?>... types) {
        return new Document("_t", new Document("$in", Stream.of(types).map(this::discriminator).toList()));
    }

    private String discriminator(Class<?> type) {
        return getMapper().getEntityModel(type).discriminator();
    }

    private Document queryDocument(Class<?> type) {
        return document(getDs().find(type));
    }

    private static Document document(dev.morphia.query.Query<?> query) {
        return ((MorphiaQuery<?>) query).toDocument();
    }

    @Entity("animals")
    public static class Animal {
        @Id
        private ObjectId id;
    }

    @Entity("animals")
    public static class Dog extends Animal {
    }

    @Entity("animals")
    public static class Puppy extends Dog {
    }

    @Entity("solos")
    public static class Solo {
        @Id
        private ObjectId id;
        private String name;
    }

    /**
     * Shares {@link Solo}'s collection without being related to it.
     */
    @Entity("solos")
    public static class SoloTwin {
        @Id
        private ObjectId id;
    }

    @Entity(useDiscriminator = false)
    public static class Plain {
        @Id
        private ObjectId id;
    }
}
