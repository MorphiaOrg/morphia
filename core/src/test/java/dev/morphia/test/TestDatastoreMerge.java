/*
  Copyright (C) 2010 Olafur Gauti Gudmundsson
  <p/>
  Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with the License. You may
  obtain a copy of the License at
  <p/>
  http://www.apache.org/licenses/LICENSE-2.0
  <p/>
  Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the specific language governing permissions
  and limitations under the License.
 */

package dev.morphia.test;

import dev.morphia.Datastore;
import dev.morphia.DatastoreImpl;
import dev.morphia.InsertOneOptions;
import dev.morphia.UpdateOptions;
import dev.morphia.VersionMismatchException;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.LoadOnly;
import dev.morphia.annotations.Property;
import dev.morphia.annotations.Version;
import dev.morphia.query.filters.Filters;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.testng.Assert;
import org.testng.annotations.Test;

import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.updates.UpdateOperators.set;
import static org.testng.Assert.assertNotNull;

public class TestDatastoreMerge extends TestBase {

    @Test
    public void merge() {
        Datastore ds = getDs();

        Test1 test1 = new Test1();
        test1.name = "foobar";
        ds.save(test1);

        Test2 test2 = ds.find(Test2.class).first();
        assertNotNull(test2.id);
        test2.blarg = "barfoo";
        long version = test2.version;
        ds.merge(test2);

        Assert.assertEquals(version + 1, test2.version);
        test1 = ds.find(Test1.class).filter(eq("_id", test1.id)).first();

        assertNotNull(test1.name);
    }

    @Test
    public void testMerge() {
        final Merger te = new Merger();
        te.name = "test1";
        te.foo = "bar";
        te.position = 1;
        getDs().save(te);

        Assert.assertEquals(getDs().find(te.getClass()).count(), 1);

        //only update the position field with merge, normally save would override the whole object.
        final Merger te2 = new Merger();
        te2.id = te.id;
        te2.position = 5;
        Merger merge = getDs().merge(te2);

        Assert.assertEquals(te.name, merge.name);
        Assert.assertEquals(te.foo, merge.foo);
        Assert.assertEquals(te2.position, merge.position);
    }

    @Test
    public void testMergeWithUnset() {
        final Merger te = new Merger();
        te.name = "test1";
        te.foo = "bar";
        te.position = 1;
        getDs().save(te);

        Assert.assertEquals(getDs().find(te.getClass()).count(), 1);

        //only update the position field with merge, normally save would override the whole object.
        final Merger te2 = new Merger();
        te2.id = te.id;
        te2.position = 5;
        Merger merge = getDs().merge(te2, new InsertOneOptions().unsetMissing(true));

        Assert.assertNull(merge.name);
        Assert.assertNull(merge.foo);
        Assert.assertEquals(te2.id, merge.id);
        Assert.assertEquals(te2.position, merge.position);
    }

    @Test
    public void testMergeWithUnsetAndLoadOnly() {
        // Saves base entity with a name:
        LoadOnlyEntity entity = new LoadOnlyEntity();
        entity.name = "TestA";
        DatastoreImpl ds = getDs();
        ds.save(entity);

        // Updates the "load only" value through an update operation:
        ds.find(LoadOnlyEntity.class)
                .filter(Filters.eq("_id", entity.id))
                .update(new UpdateOptions(),
                        set("loadOnlyValue", "My Value"));
        LoadOnlyEntity updatedEntity1 = ds.find(LoadOnlyEntity.class)
                .filter(Filters.eq("_id", entity.id))
                .first();
        assertNotNull(updatedEntity1.loadOnlyValue); // PASSES

        // Updates the name value using the datastore's "merge()" method:
        entity.name = "TestB";
        ds.merge(entity, new InsertOneOptions().unsetMissing(true));
        LoadOnlyEntity updatedEntity2 = ds.find(LoadOnlyEntity.class)
                .filter(Filters.eq("_id", entity.id))
                .first();
        assertNotNull(updatedEntity2.loadOnlyValue); // FAILS
    }

    @Test
    public void mergeWithUnsetBumpsVersion() {
        BoxedVersioned entity = new BoxedVersioned();
        entity.name = "original";
        entity.foo = "bar";
        getDs().save(entity);
        Assert.assertEquals(entity.version, Long.valueOf(1L));

        entity.name = "changed";
        entity.foo = null;
        BoxedVersioned merged = getDs().merge(entity, new InsertOneOptions().unsetMissing(true));

        Assert.assertEquals(entity.version, Long.valueOf(2L));
        Assert.assertEquals(merged.version, Long.valueOf(2L));
        Document stored = getDatabase().getCollection("boxedVersioned").find().first();
        Assert.assertEquals(stored, new Document("_id", entity.id).append("name", "changed").append("v", 2L));
    }

    @Test
    public void mergeWithUnsetAddsFirstVersion() {
        ObjectId id = new ObjectId();
        getDatabase().getCollection("boxedVersioned").insertOne(new Document("_id", id).append("foo", "bar"));

        BoxedVersioned entity = new BoxedVersioned();
        entity.id = id;
        entity.name = "changed";
        getDs().merge(entity, new InsertOneOptions().unsetMissing(true));

        Assert.assertEquals(entity.version, Long.valueOf(1L));
        Document stored = getDatabase().getCollection("boxedVersioned").find().first();
        Assert.assertEquals(stored, new Document("_id", id).append("name", "changed").append("v", 1L));
    }

    @Test
    public void mergeWithUnsetAndStaleVersion() {
        Test1 entity = new Test1();
        entity.name = "original";
        getDs().save(entity);
        Test1 stale = getDs().find(Test1.class).first();
        entity.name = "current";
        getDs().save(entity);

        stale.name = null;
        Assert.assertThrows(VersionMismatchException.class,
                () -> getDs().merge(stale, new InsertOneOptions().unsetMissing(true)));

        Assert.assertEquals(stale.version, 1);
        Test1 stored = getDs().find(Test1.class).first();
        Assert.assertEquals(stored.name, "current");
        Assert.assertEquals(stored.version, 2);
    }

    @Test
    public void mergeWithUnsetAndOnlyAVersion() {
        VersionOnly entity = new VersionOnly();
        getDs().save(entity);

        VersionOnly merged = getDs().merge(entity, new InsertOneOptions().unsetMissing(true));

        Assert.assertEquals(entity.version, 2);
        Assert.assertEquals(merged.version, 2);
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
