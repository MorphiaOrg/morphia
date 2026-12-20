package dev.morphia.test.mapping;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;

import com.mongodb.DBRef;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.model.ReturnDocument;

import dev.morphia.Datastore;
import dev.morphia.DatastoreImpl;
import dev.morphia.Key;
import dev.morphia.ModifyOptions;
import dev.morphia.aggregation.Aggregation;
import dev.morphia.annotations.Embedded;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.IdGetter;
import dev.morphia.annotations.Property;
import dev.morphia.annotations.Reference;
import dev.morphia.mapping.MapperOptions.PropertyDiscovery;
import dev.morphia.mapping.lazy.proxy.ReferenceException;
import dev.morphia.test.models.Author;
import dev.morphia.test.models.Book;
import dev.morphia.test.models.FacebookUser;
import dev.morphia.test.models.TestEntity;
import dev.morphia.test.models.methods.MethodMappedFriend;
import dev.morphia.test.models.methods.MethodMappedUser;
import dev.morphia.transactions.MorphiaSession;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static dev.morphia.Morphia.createDatastore;
import static dev.morphia.aggregation.stages.Lookup.lookup;
import static dev.morphia.aggregation.stages.Unwind.unwind;
import static dev.morphia.mapping.experimental.MorphiaReference.wrap;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.in;
import static dev.morphia.query.updates.UpdateOperators.setOnInsert;
import static java.util.Arrays.asList;
import static java.util.List.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TestReferences extends ProxyTestBase {

    @Test
    public void maps() {
        Ref ref = new Ref("refId");
        getDs().save(ref);
        // create entity B with a reference to A
        Sets sets = new Sets();
        sets.refs = new HashSet<>();
        sets.refs.add(ref);
        getDs().save(sets);

        // this query throws a NullPointerException
        assertNotNull(getDs().find(Sets.class)
                .filter(eq("refs", ref))
                .first());

        final MapOfSet map = new MapOfSet();
        map.strings = new HashMap<>();
        map.strings.put("name", new TreeSet<>(asList("one", "two", "three")));
        getDs().save(map);
        final MapOfSet first = getDs().find(MapOfSet.class).first();
        assertEquals(map, first);
    }

    @Test
    public void testAggregationLookups() {
        final Author author = new Author("Jane Austen");
        getDs().save(author);

        List<Book> books = List.of(
                new Book("Sense and Sensibility", wrap(getDs(), author)),
                new Book("Pride and Prejudice", wrap(getDs(), author)),
                new Book("Mansfield Park", wrap(getDs(), author)),
                new Book("Emma", wrap(getDs(), author)),
                new Book("Northanger Abbey", wrap(getDs(), author)));
        getDs().save(books);

        author.setList(books);
        author.setSet(new HashSet<>(books));
        // Map<String, Book> map = addBookMap(author);

        getDs().save(author);

        Aggregation<Author> aggregation = getDs().aggregate(Author.class)
                .lookup(lookup(Book.class)
                        .as("set")
                        .foreignField("_id")
                        .localField("set"))
                .lookup(lookup(Book.class)
                        .as("list")
                        .foreignField("_id")
                        .localField("list"));

        final Author loaded = aggregation
                //  TODO how to fetch the values from a nested document for cross-referencing?
                //                                   .lookup(Lookup.from(Book.class)
                //                                                 .as("map")
                //                                                 .foreignField("_id")
                //                                                 .localField("map.$"))
                .execute(Author.class)
                .tryNext();

        assertListEquals(author.list, loaded.list);

        assertListEquals(author.set, loaded.set);

        //        validateMap(map, loaded);

        Book foundBook = getDs().aggregate(Book.class)
                .lookup(lookup(Author.class)
                        .as("author")
                        .foreignField("_id")
                        .localField("author"))
                .unwind(unwind("author"))
                .execute(Book.class)
                .next();
        assertTrue(foundBook.author.isResolved());
        assertEquals(author, foundBook.author.get());
    }

    @Test
    public final void testArrays() {
        ArrayOfReferences a = new ArrayOfReferences();
        final Ref ref1 = new Ref();
        final Ref ref2 = new Ref();

        a.refs[0] = ref1;
        a.refs[1] = ref2;

        getDs().save(asList(ref2, ref1, a));

        getDs().find(ArrayOfReferences.class)
                .filter(eq("_id", a.getId()))
                .first();
    }

    @Test
    public void testClassFieldInSession() {
        ClassLoaderHolder holder = new ClassLoaderHolder();
        holder.targetClass = SessionTarget.class;
        getDs().save(holder);

        try (MorphiaSession session = getDs().startSession()) {
            ClassLoaderHolder loaded = session.find(ClassLoaderHolder.class).first();
            assertNotNull(loaded);
            assertEquals(SessionTarget.class, loaded.targetClass);
        }
    }

    @Test
    public void testLazyReferenceInSession() {
        checkForProxyTypes();
        SessionTarget target = new SessionTarget();
        target.name = "target";
        getDs().save(target);

        LazyReferenceHolder holder = new LazyReferenceHolder();
        holder.target = target;
        getDs().save(holder);

        try (MorphiaSession session = getDs().startSession()) {
            LazyReferenceHolder loaded = session.find(LazyReferenceHolder.class).first();
            assertNotNull(loaded);
            assertIsProxy(loaded.target);
            assertEquals("target", loaded.target.getName());
        }
    }

    @Test
    public final void testCallIdGetterWithoutFetching() {
        checkForProxyTypes();

        RootEntity root = new RootEntity();
        final ReferencedEntity reference = new ReferencedEntity();
        getDs().save(reference);
        ObjectId id = reference.getId();

        root.r = reference;
        reference.setFoo("bar");
        getDs().save(root);

        root = getDs().find(RootEntity.class)
                .filter(eq("_id", root.getId()))
                .first();

        final ReferencedEntity p = root.r;

        assertIsProxy(p);
        assertNotFetched(p);

        ObjectId idFromProxy = p.getId();
        assertEquals(id, idFromProxy);

        // Since getId() is annotated with @IdGetter, it should not cause the
        // referenced entity to be fetched
        assertNotFetched(p);

        p.getFoo();

        // Calling getFoo() should have caused the referenced entity to be fetched
        assertFetched(p);

    }

    @Test
    public void testComplexIds() {
        ComplexParent parent = new ComplexParent();
        parent.complex = new Complex(new ChildId("Bob", 67), "Kelso");
        parent.list = List.of(new Complex(new ChildId("Turk", 27), "Turk"));
        parent.lazyList = List.of(new Complex(new ChildId("Bippity", 67), "Boppity"));

        getDs().save(parent.complex);
        getDs().save(parent.list);
        getDs().save(parent.lazyList);
        getDs().save(parent);

        ComplexParent loaded = getDs().find(ComplexParent.class)
                .filter(eq("_id", parent.id))
                .first();
        assertEquals(parent, loaded);
    }

    @Test
    public void testDBRefSaves() {
        FacebookUser tom = new FacebookUser(1, "Tom Anderson");
        tom.friends.addAll(List.of(new FacebookUser(2, "Cameron Winklevoss"), new FacebookUser(3, "Tyler Winklevoss")));
        getDs().save(tom.friends);
        getDs().save(tom);

        Document loaded = getDs().getCollection(FacebookUser.class)
                .withDocumentClass(Document.class)
                .find(new Document("_id", 1))
                .first();
        ((List<Object>) loaded.get("friends"))
                .forEach(f -> assertEquals(DBRef.class, f.getClass()));
    }

    @Test
    public void testEqWithNull() {
        getDs().find(Container.class)
                .filter(eq("singleRef", null))
                .iterator();
    }

    @Test
    public void testFetchKeys() {
        List<Complex> list = asList(new Complex(new ChildId("Turk", 27), "Turk"),
                new Complex(new ChildId("JD", 26), "Dorian"),
                new Complex(new ChildId("Carla", 29), "Espinosa"));
        getDs().save(list);

        MongoCursor<Key<Complex>> keys = getDs().find(Complex.class).keys();
        assertTrue(keys.hasNext());
        assertEquals(list.get(0).getId(), keys.next().getId());
        assertEquals(list.get(1).getId(), keys.next().getId());
        assertEquals(list.get(2).getId(), keys.next().getId());
        assertFalse(keys.hasNext());
    }

    @Test
    public void testFindByEntityReference() {
        final Ref ref = new Ref("refId");
        getDs().save(ref);

        final Container container = new Container();
        container.singleRef = ref;
        getDs().save(container);

        assertNotNull(getDs().find(Container.class).filter(eq("singleRef", ref)).first());
    }

    @Test
    public final void testGetKeyWithoutFetching() {
        checkForProxyTypes();

        RootEntity root = new RootEntity();
        final ReferencedEntity reference = new ReferencedEntity();

        root.r = reference;
        reference.setFoo("bar");

        final ObjectId id = getDs().save(reference).getId();
        getDs().save(root);

        RootEntity loaded = getDs().find(RootEntity.class)
                .filter(eq("_id", root.getId()))
                .first();

        final ReferencedEntity p = loaded.r;

        assertIsProxy(p);
        assertNotFetched(p);
        p.getFoo();
        // should be fetched now.
        assertFetched(p);

    }

    @Test
    public void testIdOnly() {
        HasIdOnly tom = new HasIdOnly();
        tom.list.addAll(List.of(new FacebookUser(2, "Cameron Winklevoss"), new FacebookUser(3, "Tyler Winklevoss")));
        getDs().save(tom.list);
        getDs().save(tom);

        Document loaded = getDs().getCollection(HasIdOnly.class)
                .withDocumentClass(Document.class)
                .find(new Document())
                .first();
        ((List<Object>) loaded.get("list"))
                .forEach(f -> assertEquals(Long.class, f.getClass()));
    }

    @Test
    public void testInQueryAgainstReferences() {

        Plan plan1 = getDs().save(new Plan("Trial 1"));
        Plan plan2 = getDs().save(new Plan("Trial 2"));

        getDs().save(new Org("Test Org1", plan1));
        getDs().save(new Org("Test Org2", plan2));

        long count = getDs().find(Org.class).filter(eq("name", "Test Org1")).count();
        assertEquals(1, count);

        count = getDs().find(Org.class).filter(in("plan", of(plan1))).count();
        assertEquals(1, count);

        count = getDs().find(Org.class).filter(in("plan", of(plan1, plan2))).count();
        assertEquals(2, count);
    }

    @Test
    public void testLazyWithParent() {
        DatastoreImpl datastore = getDs();
        datastore.getMapper().map(Entity1.class, Entity2.class, EntityBase.class);

        Entity1 entity1 = new Entity1("entity1");
        datastore.save(List.of(entity1, new Entity2("entity2", entity1)));

        var entities = datastore.find(Entity2.class).iterator().toList();

        assertNotNull(entities.get(0));
        Entity1 reference = entities.get(0).getReference();
        assertNotNull(reference);
        assertEquals("entity1", reference.getName(), "name should cause a fetch");
        assertNotNull(reference.getId(), "ID shouldn't be null");
    }

    @Test
    public void testMethodMapping() {
        withConfig(buildConfig()
                .propertyDiscovery(PropertyDiscovery.METHODS), () -> {

                    getDs().getMapper().map(MethodMappedUser.class);
                    MethodMappedUser user = new MethodMappedUser();
                    MethodMappedFriend friend = new MethodMappedFriend();
                    user.setFriend(friend);
                    user.setFriends(wrap(getDs(), List.of(friend)));

                    getDs().save(List.of(friend, user));

                    MethodMappedUser loaded = getDs().find(MethodMappedUser.class).first();
                    assertFalse(loaded.getFriends().isResolved());
                    assertEquals(friend, loaded.getFriend());
                    assertEquals(friend, loaded.getFriends().get().get(0));
                    assertEquals(user, loaded);
                });
    }

    @Test
    public void testMissingRef() {
        assertThrows(ReferenceException.class, () -> {
            final Source source = new Source();
            source.setTarget(new Target());

            getDs().save(source);

            getDs().find(Source.class).iterator().toList();
        });
    }

    @Test
    public void testMissingRefLazy() {
        assertThrows(ReferenceException.class, () -> {
            final Source e = new Source();
            e.setLazy(new Target());

            getDs().save(e);
            Source source = getDs().find(Source.class).first();
            assertNull(source.getLazy().getFoo());
        });
    }

    @Test
    public void testMissingRefLazyIgnoreMissing() {
        assertThrows(ReferenceException.class, () -> {
            final Source e = new Source();
            e.setIgnoreMissing(new Target());

            getDs().save(e); // does not fail due to pre-initialized Ids

            Source source = getDs().find(Source.class).first();
            source.getIgnoreMissing().getFoo();
        });
    }

    @Test
    public final void testMultiDimArrayPersistence() {
        MultiDimArrayOfReferences a = new MultiDimArrayOfReferences();
        final Ref ref1 = new Ref();
        final Ref ref2 = new Ref();

        a.arrays = new Ref[][][] {
                new Ref[][] {
                        new Ref[] { ref1, ref2 }
                }
        };
        a.lists = List.of(List.of(List.of(ref1), List.of(ref2)));
        getDs().save(asList(ref2, ref1, a));

        assertEquals(a, getDs().find(MultiDimArrayOfReferences.class)
                .filter(eq("_id", a.getId()))
                .first());
    }

    @Test
    public void testMultipleDatabasesSingleThreaded() {
        final DatastoreImpl ds1 = (DatastoreImpl) createDatastore(getMongoClient(), "db1");
        final DatastoreImpl ds2 = (DatastoreImpl) createDatastore(getMongoClient(), "db2");

        final FacebookUser db1Friend = new FacebookUser(3, "DB1 FaceBook Friend");
        ds1.save(db1Friend);
        final FacebookUser db1User = new FacebookUser(1, "DB1 FaceBook User");
        db1User.friends.add(db1Friend);
        ds1.save(db1User);

        final FacebookUser db2Friend = new FacebookUser(4, "DB2 FaceBook Friend");
        ds2.save(db2Friend);
        final FacebookUser db2User = new FacebookUser(2, "DB2 FaceBook User");
        db2User.friends.add(db2Friend);
        ds2.save(db2User);

        testFirstDatastore(ds1);
        testSecondDatastore(ds2);

        for (int i = 1; i <= 4; i++) {
            assertNull(getDs().find(FacebookUser.class).filter(eq("id", i)).first());
        }
        getMongoClient().getDatabase("db1").drop();
        getMongoClient().getDatabase("db2").drop();
    }

    private void testFirstDatastore(Datastore datastore) {
        final FacebookUser user = datastore.find(FacebookUser.class).filter(eq("id", 1)).first();
        assertNotNull(user);
        assertNotNull(datastore.find(FacebookUser.class).filter(eq("id", 3)).first());

        assertEquals(1, user.friends.size(), "Should find 1 friend");
        assertEquals(3, user.friends.get(0).id, "Should find the right friend");

        assertNull(datastore.find(FacebookUser.class).filter(eq("id", 2)).first());
        assertNull(datastore.find(FacebookUser.class).filter(eq("id", 4)).first());
    }

    private void testSecondDatastore(Datastore datastore) {
        assertNull(datastore.find(FacebookUser.class).filter(eq("id", 1)).first());
        assertNull(datastore.find(FacebookUser.class).filter(eq("id", 3)).first());

        final FacebookUser db2FoundUser = datastore.find(FacebookUser.class).filter(eq("id", 2)).first();
        assertNotNull(db2FoundUser);
        assertNotNull(datastore.find(FacebookUser.class).filter(eq("id", 4)).first());
        assertEquals(1, db2FoundUser.friends.size(), "Should find 1 friend");
        assertEquals(4, db2FoundUser.friends.get(0).id, "Should find the right friend");
    }

    @Test
    @Tag("references")
    public void testReference() {
        getMapper().map(CompoundIdEntity.class, CompoundId.class);

        final CompoundIdEntity sibling = new CompoundIdEntity();
        sibling.id = new CompoundId("sibling ID");
        getDs().save(sibling);

        final CompoundIdEntity entity = new CompoundIdEntity();
        entity.id = new CompoundId("entity ID");
        entity.e = "some value";
        entity.sibling = sibling;
        getDs().save(entity);

        assertEquals(entity, getDs().find(entity.getClass()).filter(eq("_id", entity.id)).first());
    }

    @Test
    public void testReferencesWithoutMapping() {
        Child child1 = new Child();
        getDs().save(child1);

        Parent parent1 = new Parent();
        parent1.children.add(child1);
        getDs().save(parent1);

        List<Parent> parentList = getDs().find(Parent.class).iterator().toList();
        assertEquals(1, parentList.size());

        withConfig(buildConfig(), () -> assertEquals(1, getDs().find(Parent.class).iterator().toList().size()));
    }

    @Test
    @Disabled("entity caching needs to be implemented")
    public final void testSameProxy() {
        checkForProxyTypes();

        RootEntity root = new RootEntity();
        final ReferencedEntity reference = new ReferencedEntity();

        root.r = reference;
        root.secondReference = reference;
        reference.setFoo("bar");

        getDs().save(reference);
        getDs().save(root);

        root = getDs().find(RootEntity.class)
                .filter(eq("_id", root.getId()))
                .first();
        assertSame(root.secondReference, root.r);
    }

    @Test
    public void testSetOnInsert() {
        getMapper().map(ParentOnInsert.class, ChildOnInsert.class);
        var child = getDs().save(new ChildOnInsert("Bob"));
        var id = new ObjectId();
        ParentOnInsert parent = getDs().find(ParentOnInsert.class)
                .disableValidation()
                .filter(eq("_id", id))
                .modify(new ModifyOptions()
                        .returnDocument(ReturnDocument.AFTER)
                        .upsert(true),
                        setOnInsert(Map.of("unique", id, "child", child)));

        assertEquals(id.toString(), parent.unique);
        assertEquals(child.name, parent.child.name);
    }

    @Test
    public final void testShortcutInterface() {
        checkForProxyTypes();

        RootEntity root = new RootEntity();
        final ReferencedEntity reference = new ReferencedEntity();
        final ReferencedEntity second = new ReferencedEntity();

        root.r = reference;
        root.secondReference = second;
        reference.setFoo("bar");

        getDs().save(second);
        getDs().save(reference);
        getDs().save(root);

        root = getDs().find(RootEntity.class)
                .filter(eq("_id", root.getId()))
                .first();

        ReferencedEntity referenced = root.r;

        assertIsProxy(referenced);
        assertNotFetched(referenced);
        assertNotFetched(root.secondReference);
        referenced.getFoo();
        // should be fetched now.
        assertFetched(referenced);
        assertNotFetched(root.secondReference);
        root.secondReference.getFoo();
        assertFetched(root.secondReference);

        root = getDs().find(RootEntity.class)
                .filter(eq("_id", root.getId()))
                .first();
        assertNotFetched(root.r);
        assertNotFetched(root.secondReference);
    }

    @Test
    @Disabled
    public void testTypeCacheMemoryLeak() {
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage beforeUsage = memoryBean.getHeapMemoryUsage();

        List<Object> entities = new ArrayList<>();
        List<MultiTypeContainer> containers = new ArrayList<>();
        List<Long> memoryReadings = new ArrayList<>();
        int count = 10_000;

        for (int i = 0; i < count; i++) {
            Object entity;
            MultiTypeContainer container = new MultiTypeContainer();

            switch (i % 4) {
                case 0:
                    Ref ref = new Ref("ref" + i);
                    entity = ref;
                    container.refEntity = ref;
                    break;
                case 1:
                    Target target = new Target();
                    target.setFoo("target" + i);
                    entity = target;
                    container.targetEntity = target;
                    break;
                case 2:
                    Complex complex = new Complex(new ChildId("complex" + i, i), "value" + i);
                    entity = complex;
                    container.complexEntity = complex;
                    break;
                default:
                    ReferencedEntity refEntity = new ReferencedEntity();
                    refEntity.setFoo("referenced" + i);
                    entity = refEntity;
                    container.referencedEntity = refEntity;
                    break;
            }

            entities.add(entity);
            getDs().save(entity);
            containers.add(container);
            getDs().save(container);

            MultiTypeContainer loaded = getDs().find(MultiTypeContainer.class)
                    .filter(eq("_id", container.getId()))
                    .first();

            if (loaded.refEntity != null)
                loaded.refEntity.getId();
            if (loaded.targetEntity != null)
                loaded.targetEntity.getFoo();
            if (loaded.complexEntity != null)
                loaded.complexEntity.getValue();
            if (loaded.referencedEntity != null)
                loaded.referencedEntity.getFoo();

            if (i % 500 == 0) {
                long used = memoryBean.getHeapMemoryUsage().getUsed();
                memoryReadings.add(used);
                System.out.printf("%5d Current memory: %,12d bytes%n", i, used);
            }
        }

        double averageUsage = memoryReadings.stream().mapToLong(Long::longValue).average().orElse(0);
        System.out.printf("Average memory usage: %,15.0f bytes%n", averageUsage);

        for (MultiTypeContainer container : containers) {
            MultiTypeContainer loaded = getDs().find(MultiTypeContainer.class)
                    .filter(eq("_id", container.getId()))
                    .first();

            if (loaded.refEntity != null)
                loaded.refEntity.getId();
            if (loaded.targetEntity != null)
                loaded.targetEntity.getId();
            if (loaded.complexEntity != null)
                loaded.complexEntity.getId();
            if (loaded.referencedEntity != null)
                loaded.referencedEntity.getId();
        }

        System.gc();

        MemoryUsage afterUsage = memoryBean.getHeapMemoryUsage();
        long memoryIncreaseBytes = afterUsage.getUsed() - beforeUsage.getUsed();
        long memoryIncreaseMB = memoryIncreaseBytes / (1024 * 1024);

        System.out.println("Memory increase: " + memoryIncreaseMB + " MB");

        assertTrue(memoryIncreaseMB < 50, "Memory leak detected: " + memoryIncreaseMB + " MB increase");
    }

    private static class ArrayOfReferences extends TestEntity {
        @Reference
        private final Ref[] refs = new Ref[2];
    }

    @Entity(value = "children", useDiscriminator = false)
    private static class Child {
        @Id
        private ObjectId id;

    }

    @Embedded
    public static class ChildId {
        private String name;
        private int age;

        ChildId() {
        }

        public ChildId(String name, int age) {
            this.name = name;
            this.age = age;
        }

        @Override
        public int hashCode() {
            int result = getName() != null ? getName().hashCode() : 0;
            result = 31 * result + getAge();
            return result;
        }

        public String getName() {
            return name;
        }

        int getAge() {
            return age;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof ChildId)) {
                return false;
            }

            final ChildId childId = (ChildId) o;

            if (getAge() != childId.getAge()) {
                return false;
            }
            return getName() != null ? getName().equals(childId.getName()) : childId.getName() == null;

        }
    }

    @Entity("child")
    private static class ChildOnInsert {
        @Id
        private ObjectId id;

        @Property("name")
        private String name;

        public ChildOnInsert(String name) {
            this.name = name;
        }
    }

    @Entity("complex")
    public static class Complex {
        @Id
        private ChildId id;

        private String value;

        public Complex() {
        }

        public Complex(ChildId id, String value) {
            this.id = id;
            this.value = value;
        }

        @Override
        public int hashCode() {
            int result = getId() != null ? getId().hashCode() : 0;
            result = 31 * result + (getValue() != null ? getValue().hashCode() : 0);
            return result;
        }

        public ChildId getId() {
            return id;
        }

        public void setId(ChildId id) {
            this.id = id;
        }

        public String getValue() {
            return value;
        }

        public void setValue(String value) {
            this.value = value;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Complex)) {
                return false;
            }

            final Complex complex = (Complex) o;

            if (getId() != null ? !getId().equals(complex.getId()) : complex.getId() != null) {
                return false;
            }
            return getValue() != null ? getValue().equals(complex.getValue()) : complex.getValue() == null;

        }
    }

    @Entity
    private static class ComplexParent {
        @Id
        private ObjectId id;

        @Reference
        private Complex complex;

        @Reference
        private List<Complex> list;

        @Reference(lazy = true)
        private List<Complex> lazyList;

        public ObjectId getId() {
            return id;
        }

        public void setId(ObjectId id) {
            this.id = id;
        }

        public List<Complex> getList() {
            return list;
        }

        public void setList(List<Complex> list) {
            this.list = list;
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, complex, list, lazyList);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof ComplexParent)) {
                return false;
            }
            ComplexParent that = (ComplexParent) o;
            AtomicBoolean equals = new AtomicBoolean(Objects.equals(id, that.id) &&
                    Objects.equals(complex, that.complex) &&
                    Objects.equals(list, that.list));

            assertEquals(that.lazyList.size(), lazyList.size());
            lazyList.forEach(
                    d -> equals.set(equals.get() && that.lazyList.contains(d)));

            return equals.get();
        }

        Complex getComplex() {
            return complex;
        }

        public void setComplex(Complex complex) {
            this.complex = complex;
        }

        List<Complex> getLazyList() {
            return lazyList;
        }

        public void setLazyList(List<Complex> lazyList) {
            this.lazyList = lazyList;
        }
    }

    @Entity
    private static class CompoundId {
        private final ObjectId id = new ObjectId();
        private String name;

        CompoundId() {
        }

        CompoundId(String n) {
            name = n;
        }

        @Override
        public int hashCode() {
            int result = id.hashCode();
            result = 31 * result + name.hashCode();
            return result;
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof CompoundId)) {
                return false;
            }
            final CompoundId other = ((CompoundId) obj);
            return other.id.equals(id) && other.name.equals(name);
        }

    }

    @Entity
    private static class CompoundIdEntity {
        @Id
        private CompoundId id;
        private String e;
        @Reference
        private CompoundIdEntity sibling;

        @Override
        public int hashCode() {
            int result = id.hashCode();
            result = 31 * result + (e != null ? e.hashCode() : 0);
            result = 31 * result + (sibling != null ? sibling.hashCode() : 0);
            return result;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }

            final CompoundIdEntity that = (CompoundIdEntity) o;

            if (!id.equals(that.id)) {
                return false;
            }
            if (e != null ? !e.equals(that.e) : that.e != null) {
                return false;
            }
            return !(sibling != null ? !sibling.equals(that.sibling) : that.sibling != null);

        }
    }

    @Entity
    private static class Container {
        @Id
        private ObjectId id;

        @Reference(idOnly = true)
        private Ref singleRef;

        @Reference(idOnly = true, lazy = true)
        private Ref lazySingleRef;

        @Reference(idOnly = true)
        private List<Ref> collectionRef;

        @Reference(idOnly = true, lazy = true)
        private List<Ref> lazyCollectionRef;

        @Reference(idOnly = true)
        private LinkedHashMap<Integer, Ref> mapRef;

        @Reference(idOnly = true, lazy = true)
        private LinkedHashMap<Integer, Ref> lazyMapRef;

        /* required by morphia */
        Container() {
        }

        Container(List<Ref> refs) {
            singleRef = refs.get(0);
            lazySingleRef = refs.get(0);
            collectionRef = refs;
            lazyCollectionRef = refs;
            mapRef = new LinkedHashMap<>();
            lazyMapRef = new LinkedHashMap<>();

            for (int i = 0; i < refs.size(); i++) {
                mapRef.put(i, refs.get(i));
                lazyMapRef.put(i, refs.get(i));
            }
        }

        List<Ref> getCollectionRef() {
            return collectionRef;
        }

        ObjectId getId() {
            return id;
        }

        List<Ref> getLazyCollectionRef() {
            return lazyCollectionRef;
        }

        LinkedHashMap<Integer, Ref> getLazyMapRef() {
            return lazyMapRef;
        }

        Ref getLazySingleRef() {
            return lazySingleRef;
        }

        LinkedHashMap<Integer, Ref> getMapRef() {
            return mapRef;
        }

        Ref getSingleRef() {
            return singleRef;
        }
    }

    @Entity
    public static class Entity1 extends EntityBase {
        private String name;

        public Entity1() {
        }

        public Entity1(String name) {
            this.name = name;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }

    @Entity
    public static class Entity2 extends EntityBase {
        private String anotherName;
        @Reference(idOnly = true, lazy = true)
        private Entity1 reference;

        public Entity2() {
        }

        public Entity2(String anotherName, Entity1 reference) {
            this.anotherName = anotherName;
            this.reference = reference;
        }

        public String getAnotherName() {
            return anotherName;
        }

        public void setAnotherName(String anotherName) {
            this.anotherName = anotherName;
        }

        public Entity1 getReference() {
            return reference;
        }

        public void setReference(Entity1 reference) {
            this.reference = reference;
        }
    }

    @Entity
    public static abstract class EntityBase {
        @Id
        protected ObjectId id;

        @IdGetter
        public ObjectId getId() {
            return id;
        }
    }

    @Entity(value = "as", useDiscriminator = false)
    private static class HasIdOnly {
        @Reference(idOnly = true)
        private final List<FacebookUser> list = new ArrayList<>();
        @Id
        private ObjectId id;
        private String name;
    }

    @Entity("cs")
    public static class MapOfSet {
        @Id
        private ObjectId id;

        private Map<String, Set<String>> strings;

        @Override
        public int hashCode() {
            int result = id != null ? id.hashCode() : 0;
            result = 31 * result + (strings != null ? strings.hashCode() : 0);
            return result;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }

            final MapOfSet map = (MapOfSet) o;

            if (id != null ? !id.equals(map.id) : map.id != null) {
                return false;
            }
            return strings != null ? strings.equals(map.strings) : map.strings == null;
        }
    }

    private static class MultiDimArrayOfReferences extends TestEntity {
        @Reference(idOnly = true)
        private Ref[][][] arrays;
        private List<List<List<Ref>>> lists;

        @Override
        public int hashCode() {
            int result = Arrays.deepHashCode(arrays);
            result = 31 * result + (lists != null ? lists.hashCode() : 0);
            return result;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof MultiDimArrayOfReferences)) {
                return false;
            }

            final MultiDimArrayOfReferences that = (MultiDimArrayOfReferences) o;

            if (!Arrays.deepEquals(arrays, that.arrays)) {
                return false;
            }
            return lists != null ? lists.equals(that.lists) : that.lists == null;
        }
    }

    @Entity(useDiscriminator = false)
    private static class Org {
        @Id
        private ObjectId id;
        @Property("name")
        private String name;
        @Reference("plan")
        private Plan plan;

        public Org(String name, Plan plan) {
            this.name = name;
            this.plan = plan;
        }

        public Org() {
        }
    }

    @Entity(value = "parents", useDiscriminator = false)
    private static class Parent {

        @Reference(lazy = true)
        private final List<Child> children = new ArrayList<>();
        @Id
        private ObjectId id;

    }

    @Entity("parent")
    private static class ParentOnInsert {

        @Id
        private ObjectId id;

        @Property("unique")
        private String unique;

        @Reference("child")
        private ChildOnInsert child;

    }

    @Entity(useDiscriminator = false)
    private static class Plan {

        @Id
        private ObjectId id;
        @Property("name")
        private String name;

        public Plan() {
        }

        public Plan(String name) {
            this.name = name;
        }
    }

    @Entity
    public static class Ref {
        @Id
        private String id;

        public Ref() {
        }

        Ref(String id) {
            this.id = id;
        }

        @Override
        public int hashCode() {
            return getId() != null ? getId().hashCode() : 0;
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Ref)) {
                return false;
            }

            final Ref ref = (Ref) o;

            return getId() != null ? getId().equals(ref.getId()) : ref.getId() == null;
        }

        @Override
        public String toString() {
            return String.format("Ref{id='%s'}", id);
        }
    }

    public static class ReferencedEntity extends TestEntity {
        private String foo;

        @Override
        @IdGetter
        public ObjectId getId() {
            return super.getId();
        }

        @Override
        public int hashCode() {
            return getFoo() != null ? getFoo().hashCode() : 0;
        }

        public String getFoo() {
            return foo;
        }

        public void setFoo(String string) {
            foo = string;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof ReferencedEntity)) {
                return false;
            }

            final ReferencedEntity that = (ReferencedEntity) o;

            return getFoo() != null ? getFoo().equals(that.getFoo()) : that.getFoo() == null;
        }
    }

    private static class RootEntity extends TestEntity {
        @Reference(lazy = true)
        private ReferencedEntity r;
        @Reference(lazy = true)
        private ReferencedEntity secondReference;

    }

    @Entity("sets")
    public static class Sets {
        @Id
        private ObjectId id;

        @Reference
        private Set<Ref> refs;
    }

    @Entity
    static class Source {
        @Id
        private final ObjectId id = new ObjectId();
        @Reference
        private Target target;
        @Reference(lazy = true)
        private Target lazy;
        @Reference(lazy = true, ignoreMissing = true)
        private Target ignoreMissing;

        public Target getIgnoreMissing() {
            return ignoreMissing;
        }

        public void setIgnoreMissing(Target ignoreMissing) {
            this.ignoreMissing = ignoreMissing;
        }

        public Target getLazy() {
            return lazy;
        }

        public void setLazy(Target lazy) {
            this.lazy = lazy;
        }

        public Target getTarget() {
            return target;
        }

        public void setTarget(Target target) {
            this.target = target;
        }
    }

    @Entity
    public static class Target {
        @Id
        private ObjectId id = new ObjectId();
        private String foo = "bar";

        public String getFoo() {
            return foo;
        }

        public void setFoo(String foo) {
            this.foo = foo;
        }

        public ObjectId getId() {
            return id;
        }

        public void setId(ObjectId id) {
            this.id = id;
        }

    }

    @Entity
    private static class MultiTypeContainer {
        @Id
        private ObjectId id;

        @Reference(lazy = true)
        private Ref refEntity;

        @Reference(lazy = true)
        private Target targetEntity;

        @Reference(lazy = true)
        private Complex complexEntity;

        @Reference(lazy = true)
        private ReferencedEntity referencedEntity;

        public ObjectId getId() {
            return id;
        }
    }

    @Entity("sessionTargets")
    // Keep this type and getName() public: Byte Buddy's WRAPPER subclass is defined in a child class loader.
    public static class SessionTarget {
        @Id
        private ObjectId id = new ObjectId();
        private String name;

        public String getName() {
            return name;
        }
    }

    @Entity("classLoaderHolders")
    private static class ClassLoaderHolder {
        @Id
        private ObjectId id = new ObjectId();
        private Class<?> targetClass;
    }

    @Entity("lazyReferenceHolders")
    private static class LazyReferenceHolder {
        @Id
        private ObjectId id = new ObjectId();
        @Reference(lazy = true)
        private SessionTarget target;
    }
}
