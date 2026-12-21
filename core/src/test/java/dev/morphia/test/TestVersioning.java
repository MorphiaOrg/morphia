package dev.morphia.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.mongodb.MongoWriteException;
import com.mongodb.WriteConcern;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.result.UpdateResult;

import dev.morphia.Datastore;
import dev.morphia.DeleteOptions;
import dev.morphia.InsertOneOptions;
import dev.morphia.ModifyOptions;
import dev.morphia.MorphiaBulkWriteException;
import dev.morphia.UpdateOptions;
import dev.morphia.VersionMismatchException;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.IndexOptions;
import dev.morphia.annotations.Indexed;
import dev.morphia.annotations.Version;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.PropertyDiscovery;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.pojo.PropertyModel;
import dev.morphia.mapping.validation.ConstraintViolationException;
import dev.morphia.query.FindOptions;
import dev.morphia.query.Query;
import dev.morphia.query.Sort;
import dev.morphia.query.ValidationException;
import dev.morphia.test.models.TestEntity;
import dev.morphia.test.models.errors.invalidVersion.InvalidVersionUse;
import dev.morphia.test.models.methods.MethodMappedUser;
import dev.morphia.test.models.versioned.AbstractVersionedBase;
import dev.morphia.test.models.versioned.Versioned;
import dev.morphia.test.models.versioned.VersionedChildEntity;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.updates.UpdateOperators.inc;
import static dev.morphia.query.updates.UpdateOperators.set;
import static java.util.Arrays.asList;
import static java.util.List.of;

public class TestVersioning extends TestBase {
    public TestVersioning() {
        super(buildConfig(VersionedChildEntity.class, Primitive.class));
    }

    @Test
    public void testBulkUpdate() {
        final Datastore datastore = getDs();

        Versioned entity = new Versioned();
        entity.setName("Value 1");

        datastore.save(entity);

        entity = datastore.find(Versioned.class).filter(eq("_id", entity.getId())).first();
        Assertions.assertEquals("Value 1", entity.getName());
        Assertions.assertEquals(1, entity.getVersion().longValue());

        entity.setName("Value 2");
        datastore.save(entity);

        entity = datastore.find(Versioned.class).filter(eq("_id", entity.getId())).first();
        Assertions.assertEquals("Value 2", entity.getName());
        Assertions.assertEquals(2, entity.getVersion().longValue());

        Query<Versioned> query = datastore.find(Versioned.class);
        query.filter(eq("id", entity.getId()));
        query.update(set("name", "Value 3"));

        entity = datastore.find(Versioned.class).filter(eq("_id", entity.getId())).first();
        Assertions.assertEquals("Value 3", entity.getName());
        Assertions.assertEquals(3, entity.getVersion().longValue());
    }

    @Test
    public void testCanMapAPackageContainingAVersionedAbstractBaseClass() {
        List<EntityModel> entities = getMapper().getMappedEntities();
        List<Class<?>> list = new ArrayList<>();
        for (EntityModel entityModel : entities) {
            list.add(entityModel.getType());
        }
        Assertions.assertTrue(list.contains(VersionedChildEntity.class));
        Assertions.assertTrue(list.contains(AbstractVersionedBase.class));
    }

    @Test
    public void testAlternateFailures() {
        withTestConfig(buildConfig()
                .applyIndexes(true),
                List.of(Country.class), () -> {
                    Assertions.assertThrows(MongoWriteException.class, () -> {
                        getDs().save(new Country("USA"));
                        getDs().save(new Country("Sweden"));

                        Country first = getDs().find(Country.class)
                                .filter(eq("name", "Sweden"))
                                .first();

                        first.name = "USA";

                        getDs().save(first);
                    });
                });
    }

    @Entity
    private static class Country {
        @Id
        private ObjectId id;
        @Indexed(options = @IndexOptions(unique = true))
        private String name;
        @Version
        private long version;

        public Country(String name) {
            this.name = name;
        }
    }

    @Test
    public void testCanMapAnEntityWithAnAbstractVersionedParent() {
        Mapper mapper = getMapper();

        List<EntityModel> mappedEntities = mapper.getMappedEntities();
        List<Class<?>> list = new ArrayList<>();
        for (EntityModel entityModel : mappedEntities) {
            list.add(entityModel.getType());
        }
        Assertions.assertTrue(list.contains(VersionedChildEntity.class));
        Assertions.assertTrue(list.contains(AbstractVersionedBase.class));
    }

    @Test
    public void testConcurrentModification() {
        Assertions.assertThrows(VersionMismatchException.class, () -> {
            final VersionedType a = new VersionedType();
            Assertions.assertEquals(0, a.version);
            getDs().save(a);
            Assertions.assertEquals(1, a.version);

            Query<VersionedType> query = getDs().find(VersionedType.class)
                    .filter(eq("_id", a.getId()));
            getDs().save(query.iterator().next());

            Assertions.assertEquals(2, query.iterator().next().version);

            getDs().save(a);
        });
    }

    @Test
    public void testFindAndModify() {
        final Datastore datastore = getDs();

        Versioned entity = new Versioned();
        entity.setName("Value 1");

        Query<Versioned> query = datastore.find(Versioned.class);
        query.filter(eq("name", "Value 1"));
        entity = query.modify(new ModifyOptions()
                .returnDocument(ReturnDocument.AFTER)
                .upsert(true),
                set("name", "Value 3"));

        Assertions.assertEquals("Value 3", entity.getName());
        Assertions.assertEquals(1, entity.getVersion().longValue());
        Assertions.assertNotNull(entity.getId());
    }

    @Test
    public void testIncVersionNotOverridingOtherInc() {
        final Versioned version1 = new Versioned();
        version1.setCount(0);
        getDs().save(version1);

        Assertions.assertEquals(Long.valueOf(1), version1.getVersion());
        Assertions.assertEquals(0, version1.getCount());

        Query<Versioned> query = getDs().find(Versioned.class);
        query.filter(eq("_id", version1.getId()));
        query.update(new UpdateOptions().upsert(true), inc("count"));

        final Versioned version2 = getDs().find(Versioned.class)
                .filter(eq("_id", version1.getId()))
                .first();

        Assertions.assertEquals(Long.valueOf(2), version2.getVersion());
        Assertions.assertEquals(1, version2.getCount());
    }

    @Test
    public void testRepeatedOperatorOnVersionedEntity() {
        Versioned entity = new Versioned();
        entity.setName("Value 1");
        getDs().save(entity);

        Query<Versioned> query = getDs().find(Versioned.class).filter(eq("_id", entity.getId()));
        Assertions.assertThrows(ValidationException.class, () -> query.update(set("name", "a"), set("name", "b")));
        Assertions.assertThrows(ValidationException.class, () -> query.modify(inc("version"), inc("version", 2)));
        Assertions.assertThrows(ValidationException.class, () -> query.update(set(entity), set("name", "b")));
        Assertions.assertEquals(1, entity.getVersion());
        Assertions.assertEquals(1, query.first().getVersion());

        // an explicit increment replaces the one Morphia adds
        query.update(inc("version", 5));
        Assertions.assertEquals(6, query.first().getVersion());

        // the entity's own version isn't written, so it doesn't clash with the increment
        query.update(set(entity));
        Assertions.assertEquals(7, query.first().getVersion());

        Versioned merged = getDs().merge(query.first());
        Assertions.assertEquals(8, merged.getVersion());
    }

    @Test
    public void testInittedPrimitive() {
        InittedPrimitive Primitive = new InittedPrimitive();
        getDs().save(Primitive);

        InittedPrimitive first = getDs().find(InittedPrimitive.class)
                .first();

        Assertions.assertEquals(Primitive.hubba, first.hubba);
    }

    @Test
    public void testInittedWrapper() {
        InittedWrapper wrapper = new InittedWrapper();
        getDs().save(wrapper);

        InittedWrapper first = getDs().find(InittedWrapper.class)
                .first();

        Assertions.assertEquals(wrapper.hubba, first.hubba);

        Assertions.assertThrows(VersionMismatchException.class, () -> {
            InittedWrapper hasId = new InittedWrapper();
            hasId.id = new ObjectId();
            getDs().save(hasId);
        });
    }

    @Test
    public void testInvalidVersionUse() {
        withConfig(buildConfig(InvalidVersionUse.class), () -> {
            Assertions.assertThrows(ConstraintViolationException.class, () -> getMapper().getEntityModel(InvalidVersionUse.class));
        });

    }

    @Test
    public void testManuallyIdentified() {
        Assertions.assertThrows(MongoWriteException.class, () -> {

            final NamedVersion entity1 = new NamedVersion();
            final NamedVersion entity2 = new NamedVersion();

            ObjectId id = new ObjectId();
            entity1.setId(id);
            entity2.setId(id);

            getDs().save(entity1);
            getDs().save(entity2);
        });
    }

    @Test
    public void testMerge() {
        Assertions.assertThrows(VersionMismatchException.class, () -> {
            final NamedVersion a = new NamedVersion();
            Assertions.assertNull(a.v);
            getDs().save(a);

            a.text = " foosdfds ";
            final NamedVersion a2 = getDs().find(NamedVersion.class)
                    .filter(eq("_id", a.getId()))
                    .first();
            getDs().save(a2);

            getDs().merge(a);
        });
    }

    @Test
    public void testMergeDetectsConcurrentChangeAtNegativeVersion() {
        NamedVersion entity = new NamedVersion();
        entity.v = -3L;
        entity.text = "original";
        getDs().save(entity);
        Assertions.assertEquals(-2L, entity.v.longValue());

        // another writer changes the document and its version
        getDs().find(NamedVersion.class).filter(eq("_id", entity.getId()))
                .update(set("text", "concurrent"));

        entity.text = "stale";
        Assertions.assertThrows(VersionMismatchException.class, () -> getDs().merge(entity));
        Assertions.assertEquals(-2L, entity.v.longValue(), "the failed merge should restore the version");
        Assertions.assertEquals("concurrent", getDs().find(NamedVersion.class).filter(eq("_id", entity.getId())).first().text);
    }

    @Test
    public void testMethodMapping() {
        withConfig(buildConfig(MethodMappedUser.class).propertyDiscovery(PropertyDiscovery.METHODS), () -> {
            MethodMappedUser user = new MethodMappedUser();
            Assertions.assertEquals(null, user.getVersion());
            getDs().save(user);
            Assertions.assertEquals(Long.valueOf(1L), user.getVersion());
        });
    }

    @Test
    public void testMultiSaves() {
        List<VersionedType> initial = of(new VersionedType(), new VersionedType());

        getDs().save(initial);

        Query<VersionedType> query = getDs().find(VersionedType.class);
        getDs().save(query.iterator().toList());

        List<VersionedType> loaded = query.iterator().toList();

        for (int i = 0, loadedSize = loaded.size(); i < loadedSize; i++) {
            final VersionedType type = loaded.get(i);
            Assertions.assertEquals(initial.get(i).id, type.id);
            Assertions.assertEquals(initial.get(i).version + 1, type.version);
        }

        // a version conflict in a list save is reported per entity, with the first conflict as the cause
        MorphiaBulkWriteException e = Assertions.assertThrows(MorphiaBulkWriteException.class, () -> getDs().save(initial));
        Assertions.assertInstanceOf(VersionMismatchException.class, e.getCause());
        Assertions.assertSame(initial.get(0), e.getFailedEntities().get(0));
        Assertions.assertEquals(List.of(initial.get(1)), e.getUnprocessedEntities());
    }

    @Test
    public void testUnacknowledgedSave() {
        VersionedType entity = new VersionedType();
        getDs().save(entity);

        getDs().save(entity, new InsertOneOptions().writeConcern(WriteConcern.UNACKNOWLEDGED));
    }

    @Test
    public void testPrimitive() {
        Primitive Primitive = new Primitive();
        getDs().save(Primitive);

        Primitive first = getDs().find(Primitive.class)
                .first();

        Assertions.assertEquals(Primitive.hubba, first.hubba);
    }

    @Test
    public void testThrowsExceptionWhenTryingToSaveAnOldVersion() {
        Assertions.assertThrows(VersionMismatchException.class, () -> {
            getDs().find(Versioned.class).delete(new DeleteOptions().multi(true));
            // given
            final Versioned version1 = new Versioned();
            getDs().save(version1);
            final Versioned version2 = getDs().find(Versioned.class).filter(eq("_id", version1.getId())).first();
            getDs().save(version2);

            // when
            getDs().save(version1);
        });
    }

    @Test
    public void testUpdate() {
        Datastore ds = getDs();
        List<VersionedType> initial = of(new VersionedType(), new VersionedType());
        ds.save(initial);

        UpdateResult results = ds.find(VersionedType.class)
                .update(set("text", "some new value"));
        Assertions.assertEquals(1, results.getModifiedCount());
        List<VersionedType> postUpdate = ds.find(VersionedType.class,
                new FindOptions()
                        .sort(Sort.ascending("_id")))
                .filter(eq("text", "some new value"))
                .iterator()
                .toList();

        for (int i = 0, postUpdateSize = postUpdate.size(); i < postUpdateSize; i++) {
            final VersionedType versionedType = postUpdate.get(i);
            Assertions.assertEquals(initial.get(i).version + 1, versionedType.version);
        }
    }

    @Test
    public void testUpdatesToVersionedFileAreReflectedInTheDatastore() {
        final Versioned version1 = new Versioned();
        version1.setName("foo");

        this.getDs().save(version1);

        final Versioned version1Updated = getDs().find(Versioned.class).filter(eq("_id", version1.getId())).first();
        version1Updated.setName("bar");

        this.getDs().merge(version1Updated);

        final Versioned versionedEntityFromDs = this.getDs().find(Versioned.class).filter(eq("_id", version1.getId())).first();
        Assertions.assertEquals(versionedEntityFromDs.getName(), version1Updated.getName());
    }

    @Test
    public void testVersionFieldNameContribution() {
        final PropertyModel mappedFieldByJavaField = getMapper().getEntityModel(NamedVersion.class).getProperty("v");
        Assertions.assertEquals("v", mappedFieldByJavaField.getMappedName());
    }

    @Test
    public void testVersionInHashcode() {
        getMapper().mapPackage("com.example");

        final VersionInHashcode model = new VersionInHashcode();
        model.data = "whatever";
        getDs().save(model);
        Assertions.assertNotNull(model.version);
    }

    @Test
    public void testVersionNumbersIncrementWithEachSave() {
        final Versioned version1 = new Versioned();
        getDs().save(version1);
        Assertions.assertEquals(Long.valueOf(1), version1.getVersion());

        final Versioned version2 = getDs().find(Versioned.class).filter(eq("_id", version1.getId())).first();
        getDs().save(version2);
        Assertions.assertEquals(Long.valueOf(2), version2.getVersion());
    }

    @Test
    public void testVersionedInserts() {
        List<Versioned> list = asList(new Versioned(), new Versioned(), new Versioned(), new Versioned(), new Versioned());
        getDs().insert(list);
        for (Versioned versioned : list) {
            Assertions.assertNotNull(versioned.getVersion());
        }
    }

    @Test
    public void testVersionedUpsert() {
        final Datastore datastore = getDs();
        datastore.find(Versioned.class).delete(new DeleteOptions().multi(true));

        Versioned entity = new Versioned();
        entity.setName("Value 1");

        Query<Versioned> query = datastore.find(Versioned.class);
        query.filter(eq("name", "Value 1"));
        query.update(new UpdateOptions().upsert(true), set("name", "Value 3"));

        entity = datastore.find(Versioned.class).iterator().tryNext();
        Assertions.assertEquals("Value 3", entity.getName());
        Assertions.assertEquals(1, entity.getVersion().longValue());
    }

    @Test
    public void testVersions() {
        final VersionedType a = new VersionedType();
        Assertions.assertEquals(0, a.version);
        getDs().save(a);
        Assertions.assertEquals(1, a.version);
        final long version1 = a.version;

        getDs().save(a);
        Assertions.assertEquals(2, a.version);
        final long version2 = a.version;

        Assertions.assertNotEquals(version2, version1);
    }

    @Test
    public void testWrapper() {
        Wrapper wrapper = new Wrapper();
        getDs().save(wrapper);

        Wrapper first = getDs().find(Wrapper.class)
                .first();

        Assertions.assertEquals(wrapper.hubba, first.hubba);
    }

    private static class InittedPrimitive extends TestEntity {
        @Version
        private long hubba = 18;
        private String name;

        @Override
        public int hashCode() {
            return Objects.hash(name, hubba);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof InittedPrimitive)) {
                return false;
            }
            InittedPrimitive that = (InittedPrimitive) o;
            return hubba == that.hubba &&
                    Objects.equals(name, that.name);
        }
    }

    private static class InittedWrapper extends TestEntity {
        @Version
        private Long hubba = 12L;
        private String name;

        @Override
        public int hashCode() {
            return Objects.hash(name, hubba);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof InittedWrapper)) {
                return false;
            }
            InittedWrapper that = (InittedWrapper) o;
            return Objects.equals(name, that.name) &&
                    Objects.equals(hubba, that.hubba);
        }

    }

    private static class NamedVersion extends TestEntity {
        @Version("v")
        private Long v;

        private String text;

        @Override
        public int hashCode() {
            return Objects.hash(v, text);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof NamedVersion)) {
                return false;
            }
            final NamedVersion that = (NamedVersion) o;
            return Objects.equals(v, that.v) &&
                    Objects.equals(text, that.text);
        }
    }

    private static class Primitive extends TestEntity {
        private String name;
        @Version
        private long hubba;

        @Override
        public int hashCode() {
            return Objects.hash(name, hubba);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Primitive)) {
                return false;
            }
            Primitive primitive = (Primitive) o;
            return hubba == primitive.hubba &&
                    Objects.equals(name, primitive.name);
        }
    }

    @Entity
    private static class VersionInHashcode {
        @Id
        private ObjectId id;
        @Version
        private Long version;

        private String data;

    }

    private static class VersionedType extends TestEntity {
        @Version
        private long version;
        private String text;
    }

    private static class Wrapper extends TestEntity {
        private String name;
        @Version
        private Long hubba;

        @Override
        public int hashCode() {
            return Objects.hash(name, hubba);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Wrapper)) {
                return false;
            }
            Wrapper wrapper = (Wrapper) o;
            return Objects.equals(name, wrapper.name) &&
                    Objects.equals(hubba, wrapper.hubba);
        }
    }
}
