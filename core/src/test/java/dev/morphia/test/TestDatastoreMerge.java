package dev.morphia.test;

import com.mongodb.MongoWriteException;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;

import dev.morphia.Datastore;
import dev.morphia.InsertOneOptions;
import dev.morphia.MissingIdException;
import dev.morphia.MorphiaDatastore;
import dev.morphia.UpdateOptions;
import dev.morphia.VersionMismatchException;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.LoadOnly;
import dev.morphia.annotations.Property;
import dev.morphia.annotations.Version;
import dev.morphia.mapping.NotMappableException;
import dev.morphia.query.filters.Filters;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.updates.UpdateOperators.set;

public class TestDatastoreMerge extends TestBase {

    @Test
    public void merge() {
        Datastore ds = getDs();

        Test1 test1 = new Test1();
        test1.name = "foobar";
        ds.save(test1);

        Test2 test2 = ds.find(Test2.class).first();
        Assertions.assertNotNull(test2.id);
        test2.blarg = "barfoo";
        long version = test2.version;
        ds.merge(test2);

        Assertions.assertEquals(test2.version, version + 1);
        test1 = ds.find(Test1.class).filter(eq("_id", test1.id)).first();

        Assertions.assertNotNull(test1.name);
    }

    @Test
    public void testMerge() {
        final Merger te = new Merger();
        te.name = "test1";
        te.foo = "bar";
        te.position = 1;
        getDs().save(te);

        Assertions.assertEquals(1, getDs().find(te.getClass()).count());

        //only update the position field with merge, normally save would override the whole object.
        final Merger te2 = new Merger();
        te2.id = te.id;
        te2.position = 5;
        Merger merge = getDs().merge(te2);

        Assertions.assertEquals(merge.name, te.name);
        Assertions.assertEquals(merge.foo, te.foo);
        Assertions.assertEquals(merge.position, te2.position);
    }

    @Test
    public void testMergeWithUnset() {
        final Merger te = new Merger();
        te.name = "test1";
        te.foo = "bar";
        te.position = 1;
        getDs().save(te);

        Assertions.assertEquals(1, getDs().find(te.getClass()).count());

        //only update the position field with merge, normally save would override the whole object.
        final Merger te2 = new Merger();
        te2.id = te.id;
        te2.position = 5;
        Merger merge = getDs().merge(te2, new InsertOneOptions().unsetMissing(true));

        Assertions.assertNull(merge.name);
        Assertions.assertNull(merge.foo);
        Assertions.assertEquals(merge.id, te2.id);
        Assertions.assertEquals(merge.position, te2.position);
    }

    @Test
    public void testMergeWithUnsetAndLoadOnly() {
        // Saves base entity with a name:
        LoadOnlyEntity entity = new LoadOnlyEntity();
        entity.name = "TestA";
        MorphiaDatastore ds = getDs();
        ds.save(entity);

        // Updates the "load only" value through an update operation:
        ds.find(LoadOnlyEntity.class)
                .filter(Filters.eq("_id", entity.id))
                .update(new UpdateOptions(),
                        set("loadOnlyValue", "My Value"));
        LoadOnlyEntity updatedEntity1 = ds.find(LoadOnlyEntity.class)
                .filter(Filters.eq("_id", entity.id))
                .first();
        Assertions.assertNotNull(updatedEntity1.loadOnlyValue); // PASSES

        // Updates the name value using the datastore's "merge()" method:
        entity.name = "TestB";
        ds.merge(entity, new InsertOneOptions().unsetMissing(true));
        LoadOnlyEntity updatedEntity2 = ds.find(LoadOnlyEntity.class)
                .filter(Filters.eq("_id", entity.id))
                .first();
        Assertions.assertNotNull(updatedEntity2.loadOnlyValue); // FAILS
    }

    @Test
    public void mergeIntoAlternateCollection() {
        for (boolean unsetMissing : new boolean[] { false, true }) {
            getDs().getCollection(Merger.class).drop();
            getDatabase().getCollection("archive").drop();

            Merger mapped = new Merger();
            mapped.id = new ObjectId();
            mapped.name = "mapped";
            mapped.position = 1;
            getDs().insert(mapped);

            Merger archived = new Merger();
            archived.id = mapped.id;
            archived.name = "archived";
            archived.position = 1;
            getDs().insert(archived, new InsertOneOptions().collection("archive"));

            Merger change = new Merger();
            change.id = mapped.id;
            change.name = "archived";
            change.position = 5;
            Merger merged = getDs().merge(change, new InsertOneOptions().collection("archive").unsetMissing(unsetMissing));

            Assertions.assertEquals("archived", merged.name, "unsetMissing=" + unsetMissing);
            Assertions.assertEquals(5, merged.position, "unsetMissing=" + unsetMissing);
            Merger stillMapped = getDs().find(Merger.class).filter(eq("_id", mapped.id)).first();
            Assertions.assertEquals("mapped", stillMapped.name, "unsetMissing=" + unsetMissing);
            Assertions.assertEquals(1, stillMapped.position, "unsetMissing=" + unsetMissing);
        }
    }

    @Test
    public void mergeBypassesDocumentValidation() {
        Merger merger = new Merger();
        merger.name = "valid";
        getDs().save(merger);
        String collection = getDs().getCollection(Merger.class).getNamespace().getCollectionName();
        getDatabase().runCommand(new Document("collMod", collection)
                .append("validator", new Document("name", new Document("$ne", "invalid")))
                .append("validationLevel", "strict"));

        merger.name = "invalid";
        Assertions.assertThrows(MongoWriteException.class, () -> getDs().merge(merger));
        Merger merged = getDs().merge(merger, new InsertOneOptions().bypassDocumentValidation(true));
        Assertions.assertEquals("invalid", merged.name);
    }

    @Test
    public void failedVersionedMergeRestoresVersion() {
        getDs().getCollection(UniqueVersioned.class).createIndex(Indexes.ascending("name"), new IndexOptions().unique(true));
        UniqueVersioned first = new UniqueVersioned();
        first.name = "first";
        getDs().save(first);
        UniqueVersioned second = new UniqueVersioned();
        second.name = "second";
        getDs().save(second);

        long version = second.version;
        second.name = "first";
        Assertions.assertThrows(MongoWriteException.class, () -> getDs().merge(second));
        Assertions.assertEquals(version, second.version);

        second.name = "third";
        UniqueVersioned merged = getDs().merge(second);
        Assertions.assertEquals("third", merged.name);
        Assertions.assertEquals(version + 1, merged.version);
    }

    @Test
    public void mergeWithUnsetBumpsVersion() {
        BoxedVersioned entity = new BoxedVersioned();
        entity.name = "original";
        entity.foo = "bar";
        getDs().save(entity);
        Assertions.assertEquals(1L, entity.version);

        entity.name = "changed";
        entity.foo = null;
        BoxedVersioned merged = getDs().merge(entity, new InsertOneOptions().unsetMissing(true));

        Assertions.assertEquals(2L, entity.version);
        Assertions.assertEquals(2L, merged.version);
        Document stored = getDatabase().getCollection("boxedVersioned").find().first();
        Assertions.assertEquals(new Document("_id", entity.id).append("name", "changed").append("v", 2L), stored);
    }

    @Test
    public void mergeWithUnsetAddsFirstVersion() {
        ObjectId id = new ObjectId();
        getDatabase().getCollection("boxedVersioned").insertOne(new Document("_id", id).append("foo", "bar"));

        BoxedVersioned entity = new BoxedVersioned();
        entity.id = id;
        entity.name = "changed";
        getDs().merge(entity, new InsertOneOptions().unsetMissing(true));

        Assertions.assertEquals(1L, entity.version);
        Document stored = getDatabase().getCollection("boxedVersioned").find().first();
        Assertions.assertEquals(new Document("_id", id).append("name", "changed").append("v", 1), stored);
    }

    @Test
    public void mergeWithUnsetAndStaleVersion() {
        UniqueVersioned entity = new UniqueVersioned();
        entity.name = "original";
        getDs().save(entity);
        UniqueVersioned stale = getDs().find(UniqueVersioned.class).first();
        entity.name = "current";
        getDs().save(entity);

        stale.name = null;
        Assertions.assertThrows(VersionMismatchException.class,
                () -> getDs().merge(stale, new InsertOneOptions().unsetMissing(true)));

        Assertions.assertEquals(1, stale.version);
        UniqueVersioned stored = getDs().find(UniqueVersioned.class).first();
        Assertions.assertEquals("current", stored.name);
        Assertions.assertEquals(2, stored.version);
    }

    @Test
    public void mergeWithUnsetAndOnlyAVersion() {
        VersionOnly entity = new VersionOnly();
        getDs().save(entity);

        VersionOnly merged = getDs().merge(entity, new InsertOneOptions().unsetMissing(true));

        Assertions.assertEquals(2, entity.version);
        Assertions.assertEquals(2, merged.version);
    }

    @Test
    public void mergeUnmappedClass() {
        NotMappableException e = Assertions.assertThrows(NotMappableException.class, () -> getDs().merge(new Unmapped()));
        Assertions.assertTrue(e.getMessage().contains(Unmapped.class.getName()), e.getMessage());
    }

    @Test
    public void mergeNullId() {
        Merger merger = new Merger();
        merger.name = "no id";
        MissingIdException e = Assertions.assertThrows(MissingIdException.class, () -> getDs().merge(merger));
        Assertions.assertTrue(e.getMessage().contains(Merger.class.getName()), e.getMessage());
    }

    @Test
    public void mergeWithoutIdProperty() {
        MissingIdException e = Assertions.assertThrows(MissingIdException.class, () -> getDs().merge(new NoIdProperty()));
        Assertions.assertTrue(e.getMessage().contains(NoIdProperty.class.getName()), e.getMessage());
    }

    private static class Unmapped {
        private ObjectId id = new ObjectId();
    }

    @Entity
    private static class NoIdProperty {
        private String name = "no id property";
    }

    @Entity
    private static class UniqueVersioned {
        @Id
        private ObjectId id;
        private String name;
        @Version
        private long version;
    }

    @Entity(value = "boxedVersioned", useDiscriminator = false)
    private static class BoxedVersioned {
        @Id
        private ObjectId id;
        private String name;
        private String foo;
        @Version
        @Property("v")
        private Long version;
    }

    @Entity
    private static class VersionOnly {
        @Id
        private ObjectId id;
        @Version
        private long version;
    }

    @Entity
    private static class LoadOnlyEntity {
        @Id
        private ObjectId id;

        private String name;
        @LoadOnly
        private String loadOnlyValue;
    }

    @Entity
    private static class Merger {
        @Id
        private ObjectId id;
        private String name;
        private String foo;
        private Integer position;
    }

    @Entity(value = "test", useDiscriminator = false)
    static class Test1 {
        @Id
        ObjectId id;
        String name;
        @Version
        long version;
    }

    @Entity(value = "test", useDiscriminator = false)
    static class Test2 {
        @Id
        ObjectId id;
        String blarg;
        @Version
        long version;
    }
}
