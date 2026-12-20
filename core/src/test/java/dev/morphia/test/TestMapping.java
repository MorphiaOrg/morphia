package dev.morphia.test;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.mongodb.client.model.Filters;

import dev.morphia.Datastore;
import dev.morphia.DatastoreImpl;
import dev.morphia.Morphia;
import dev.morphia.annotations.AlsoLoad;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.LoadOnly;
import dev.morphia.annotations.Name;
import dev.morphia.annotations.Transient;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.MappingException;
import dev.morphia.mapping.NamingStrategy;
import dev.morphia.mapping.NotMappableException;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.pojo.PropertyModel;
import dev.morphia.mapping.experimental.MorphiaReference;
import dev.morphia.mapping.lazy.proxy.ReferenceException;
import dev.morphia.mapping.validation.ConstraintViolationException;
import dev.morphia.query.Query;
import dev.morphia.query.QueryFactory;
import dev.morphia.test.models.Author;
import dev.morphia.test.models.BannedUser;
import dev.morphia.test.models.BlogImage;
import dev.morphia.test.models.Book;
import dev.morphia.test.models.CityPopulation;
import dev.morphia.test.models.Jpg;
import dev.morphia.test.models.MappedInterface;
import dev.morphia.test.models.Png;
import dev.morphia.test.models.State;
import dev.morphia.test.models.TestEntity;
import dev.morphia.test.models.User;
import dev.morphia.test.models.errors.ContainsDocument;
import dev.morphia.test.models.errors.ContainsMapLike;
import dev.morphia.test.models.errors.ContainsXKeyMap;
import dev.morphia.test.models.errors.nonstaticinner.OuterClass.NonStaticInnerClass;
import dev.morphia.test.models.errors.twoIds.TwoIds;
import dev.morphia.test.models.errors.unannotated.UnannotatedEntity;
import dev.morphia.test.models.errors.unannotated.external.ThirdPartyEmbedded;
import dev.morphia.test.models.external.HoldsUnannotated;
import dev.morphia.test.models.external.ThirdPartyEmbeddedProxy;
import dev.morphia.test.models.external.ThirdPartyEntity;
import dev.morphia.test.models.external.ThirdPartyEntityProxy;
import dev.morphia.test.models.geo.GeoCity;
import dev.morphia.test.models.methods.MethodMappedUser;
import dev.morphia.test.models.versioned.AbstractVersionedBase;
import dev.morphia.test.models.versioned.Versioned;
import dev.morphia.test.models.versioned.VersionedChildEntity;
import dev.morphia.test.models.versioned.subversioned.VersionedToo;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static dev.morphia.mapping.MapperOptions.PropertyDiscovery.*;
import static dev.morphia.mapping.MapperOptions.PropertyDiscovery.METHODS;
import static dev.morphia.mapping.experimental.MorphiaReference.wrap;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.exists;
import static java.lang.String.format;
import static java.util.List.of;
import static java.util.stream.Collectors.toList;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

@SuppressWarnings({ "unchecked", "unused" })
public class TestMapping extends TestBase {
    public TestMapping() {
        super(buildConfig()
                .packages(of(MappedInterface.class.getPackageName(),
                        ContainsMapWithEmbeddedInterface.class.getPackageName())));
    }

    public static Object[][] discovery() {
        return new Object[][] {
                new Object[] { buildConfig()
                        .packages(of(ShadowedGrandParent.class.getPackageName()))
                        .propertyDiscovery(FIELDS) },
                new Object[] { buildConfig()
                        .packages(of(ShadowedGrandParent.class.getPackageName()))
                        .propertyDiscovery(METHODS) }
        };
    }

    @ParameterizedTest
    @MethodSource("discovery")
    public void testShadowing(MorphiaConfig config) {
        withConfig(config, () -> {

            var check = new Check();
            check.accept(ShadowedGrandParent.class);
            check.accept(ShadowedChild.class);
            check.accept(ShadowedGrandChild.class);
        });

    }

    @SuppressWarnings("DataFlowIssue")
    private class Check implements Consumer<Class<?>> {
        @Override
        public void accept(Class<?> classType) {
            Class<?> actual = getMapper().getEntityModel(classType).getProperty("shadowed").getType();
            assertEquals(classType, actual,
                    format("Expected the field 'shadowed' to be type '%s' on '%s' but was '%s'", classType.getSimpleName(),
                            classType.getSimpleName(), actual.getSimpleName()));
        }

    }

    @Entity(value = "grandParent")
    public static class ShadowedGrandParent {
        @Id
        private ObjectId id;
        private ShadowedGrandParent shadowed;

        public ObjectId getId() {
            return id;
        }

        public void setId(ObjectId id) {
            this.id = id;
        }

        public ShadowedGrandParent getShadowed() {
            return shadowed;
        }

        public void setShadowed(ShadowedGrandParent shadowed) {
            this.shadowed = shadowed;
        }
    }

    @SuppressWarnings("unused")
    @Entity(value = "child")
    public static class ShadowedChild extends ShadowedGrandParent {
        private ShadowedChild shadowed;

        public ShadowedChild getShadowed() {
            return shadowed;
        }

        public void setShadowed(ShadowedChild shadowed) {
            this.shadowed = shadowed;
        }
    }

    @Entity
    public static class ShadowedGrandChild extends ShadowedChild {
        private ShadowedGrandChild shadowed;

        public ShadowedGrandChild getShadowed() {
            return shadowed;
        }

        public void setShadowed(ShadowedGrandChild shadowed) {
            this.shadowed = shadowed;
        }
    }

    @Test
    public void mapsPackagesWithNoContextClassLoader() {
        // loading config with no context class loader is fixed separately, so build it first
        MorphiaConfig config = buildConfig().packages(of(GeoCity.class.getPackageName()));
        Thread thread = Thread.currentThread();
        ClassLoader original = thread.getContextClassLoader();
        thread.setContextClassLoader(null);
        try {
            Datastore datastore = Morphia.createDatastore(getMongoClient(), config);
            assertTrue(((DatastoreImpl) datastore).getMapper().isMapped(GeoCity.class), "the package scan should find the entity");
        } finally {
            thread.setContextClassLoader(original);
        }
    }

    @Test
    public void childMapping() {
        assertEquals("users", getMapper().getEntityModel(User.class).getCollectionName());
        assertEquals("banned", getMapper().getEntityModel(BannedUser.class).getCollectionName());
    }

    @Test
    public void collectionNaming() {
        withConfig(buildConfig()
                .packages(of(ContainsMapWithEmbeddedInterface.class.getPackageName()))
                .collectionNaming(NamingStrategy.lowerCase()), () -> {
                    assertEquals("containsmapwithembeddedinterface",
                            getMapper().getEntityModel(ContainsMapWithEmbeddedInterface.class).getCollectionName());
                    assertEquals("cil", getMapper().getEntityModel(ContainsIntegerList.class).getCollectionName());
                });
        withConfig(buildConfig()
                .packages(of(ContainsMapWithEmbeddedInterface.class.getPackageName()))
                .collectionNaming(NamingStrategy.kebabCase()), () -> {
                    assertEquals("contains-map-with-embedded-interface",
                            getMapper().getEntityModel(ContainsMapWithEmbeddedInterface.class).getCollectionName());
                    assertEquals("cil", getMapper().getEntityModel(ContainsIntegerList.class).getCollectionName());
                });
    }

    @Test
    public void constructors() {
        ContainsFinalField value = new ContainsFinalField();
        ConstructorBased instance = new ConstructorBased(new ObjectId(), "test instance", wrap(getDs(), value));

        getDs().save(of(value, instance));

        ConstructorBased first = getDs().find(ConstructorBased.class).first();
        assertNotNull(first);
        assertEquals(instance, first);
    }

    @Test
    public final void multipleIds() {
        assertThrows(ConstraintViolationException.class, () -> {
            withConfig(buildConfig()
                    .packages(of(TwoIds.class.getPackageName())),
                    () -> getMapper().getEntityModel(TwoIds.class));
        });
    }

    @Test
    public void propertyNaming() {
        verify(NamingStrategy.identity(), "embeddedValues", "intList");
        verify(NamingStrategy.camelCase(), "embeddedValues", "intList");
        verify(NamingStrategy.kebabCase(), "embedded-values", "int-list");
        verify(NamingStrategy.lowerCase(), "embeddedvalues", "intlist");
        verify(NamingStrategy.snakeCase(), "embedded_values", "int_list");
    }

    @Test
    public void shouldOnlyMapEntitiesInTheGivenPackage() {
        withConfig(buildConfig()
                .packages(of(Versioned.class.getPackageName())), () -> {

                    // then
                    List<EntityModel> list = getMapper().getMappedEntities();
                    Collection<Class<?>> classes = list.stream().map(EntityModel::getType)
                            .collect(Collectors.toList());
                    assertEquals(3, classes.size());
                    assertTrue(classes.contains(AbstractVersionedBase.class));
                    assertTrue(classes.contains(Versioned.class));
                    assertTrue(classes.contains(VersionedChildEntity.class));
                });
    }

    @Test
    public void shouldSupportGenericArrays() {
        assertNotNull(getMapper().getEntityModel(MyEntity.class));
    }

    @Test
    public void subtypes() {
        EntityModel model = getMapper().getEntityModel(MappedInterface.class);
        assertEquals(1, model.getSubtypes().size(), "Should find 1 subtype: " + model);

        model = getMapper().getEntityModel(User.class);
        assertEquals(1, model.getSubtypes().size(), "Should find 1 subtype: " + model);
    }

    @Test
    public void testAlsoLoad() {
        final ContainsIntegerList cil = new ContainsIntegerList();
        cil.intList.add(1);
        getDs().save(cil);
        final ContainsIntegerList cilLoaded = getDs().find(ContainsIntegerList.class)
                .filter(eq("_id", cil.id))
                .first();
        assertNotNull(cilLoaded);
        assertNotNull(cilLoaded.intList);
        assertEquals(cil.intList.size(), cilLoaded.intList.size());
        assertEquals(cil.intList.get(0), cilLoaded.intList.get(0));

        final ContainsIntegerListNew cilNew = getDs().find(ContainsIntegerListNew.class).filter(eq("_id", cil.id)).first();
        assertNotNull(cilNew);
        assertNotNull(cilNew.integers);
        assertEquals(1, cilNew.integers.size());
        assertEquals(1, (int) cil.intList.get(0));
    }

    @Test
    public void testBadMappings() {
        withConfig(buildConfig()
                .packages(of(UnannotatedEntity.class.getPackageName())), () -> assertThrows(NotMappableException.class, () -> {
                    getMapper().getEntityModel(UnannotatedEntity.class);
                    fail("Missing @Entity and @Embedded should have been caught");
                }));
        withConfig(buildConfig()
                .packages(of(ThirdPartyEmbedded.class.getPackageName())), () -> assertThrows(NotMappableException.class, () -> {
                    getMapper().getEntityModel(ThirdPartyEmbedded.class);
                    fail("Missing @Entity and @Embedded should have been caught");
                }));
        withConfig(buildConfig()
                .packages(of(NonStaticInnerClass.class.getPackageName())), () -> assertThrows(MappingException.class, () -> {
                    getMapper().getEntityModel(NonStaticInnerClass.class);
                    fail("Validation: Non-static inner class allowed");
                }));
    }

    @Test
    public void testBasicMapping() {
        Mapper mapper = getDs().getMapper();

        final State state = new State();
        state.state = "NY";
        state.biggest = new CityPopulation("NYC", 8336817L);
        state.smallest = new CityPopulation("Red House", 38L);

        getDs().save(state);

        Query<State> query = getDs().find(State.class)
                .filter(eq("_id", state.id));
        State loaded = query.first();

        assertEquals(state, loaded);

        assertEquals(of("_id", "state", "biggestCity", "smallestCity"), mapper.getEntityModel(State.class)
                .getProperties().stream()
                .map(PropertyModel::getMappedName)
                .collect(toList()));
    }

    @Test
    public void testByteArrayMapping() {
        final ObjectId savedKey = getDs().save(new ContainsByteArray()).id;
        final ContainsByteArray loaded = getDs().find(ContainsByteArray.class)
                .filter(eq("_id", savedKey))
                .first();
        assertEquals(new String((new ContainsByteArray()).bytes), new String(loaded.bytes));
        assertNotNull(loaded.id);
    }

    @Test
    public void testArrayOfNulls() {
        ObjectArray entity = new ObjectArray();
        entity.array = new ContainsCollection[10];
        entity.typedArray = new Integer[10];
        entity.byteArray = new Byte[10];
        getDs().save(entity);
    }

    private static class ObjectArray extends TestEntity {
        private ContainsCollection[] array;
        private Integer[] typedArray;
        private Byte[] byteArray;
    }

    @Test
    public void testCollectionMapping() {
        final ObjectId savedKey = getDs().save(new ContainsCollection()).id;
        final ContainsCollection loaded = getDs().find(ContainsCollection.class)
                .filter(eq("_id", savedKey))
                .first();
        assertEquals((new ContainsCollection()).coll, loaded.coll);
        assertNotNull(loaded.id);
    }

    @Test
    public void testEmbeddedArrayElementHasNoClassname() {
        final ContainsEmbeddedArray cea = new ContainsEmbeddedArray();
        cea.res = new RenamedEmbedded[] { new RenamedEmbedded() };

        final Document document = toDocument(cea);
        List<Document> res = (List<Document>) document.get("res");
        assertFalse(res.get(0).containsKey(getMapper().getConfig().discriminatorKey()));
    }

    @Test
    public void testEmbeddedDocument() {
        withConfig(buildConfig(ContainsDocument.class), () -> {
            getDs().save(new ContainsDocument());
            assertNotNull(getDs().find(ContainsDocument.class).first());
        });
    }

    @Test
    public void testEmbeddedEntity() {
        getDs().save(new ContainsEmbeddedEntity());
        final ContainsEmbeddedEntity ceeLoaded = getDs().find(ContainsEmbeddedEntity.class).first();
        assertNotNull(ceeLoaded);
        assertNotNull(ceeLoaded.id);
        assertNotNull(ceeLoaded.cil);
        assertNull(ceeLoaded.cil.id);

    }

    @Test
    public void testEmbeddedEntityDocumentHasNoClassname() {
        final ContainsEmbeddedEntity cee = new ContainsEmbeddedEntity();
        cee.cil = new ContainsIntegerList();
        cee.cil.intList = Collections.singletonList(1);
        final Document document = toDocument(cee);
        assertFalse(((Document) document.get("cil")).containsKey(getMapper().getConfig().discriminatorKey()));
    }

    @Test
    public void testEnumKeyedMap() {
        final ContainsEnum1KeyMap map = new ContainsEnum1KeyMap();
        map.values.put(Enum1.A, "I'm a");
        map.values.put(Enum1.B, "I'm b");
        map.embeddedValues.put(Enum1.A, "I'm a");
        map.embeddedValues.put(Enum1.B, "I'm b");

        getDs().save(map);

        final ContainsEnum1KeyMap mapLoaded = getDs().find(ContainsEnum1KeyMap.class).filter(eq("_id", map.id)).first();

        assertNotNull(mapLoaded);
        assertEquals(2, mapLoaded.values.size());
        assertNotNull(mapLoaded.values.get(Enum1.A));
        assertNotNull(mapLoaded.values.get(Enum1.B));
        assertEquals(2, mapLoaded.embeddedValues.size());
        assertNotNull(mapLoaded.embeddedValues.get(Enum1.A));
        assertNotNull(mapLoaded.embeddedValues.get(Enum1.B));
    }

    @Test
    public void testExternalClass() {
        assertFalse(getDs().getMapper().isMapped(HoldsUnannotated.class));
        assertFalse(getDs().getMapper().isMapped(ThirdPartyEmbedded.class));
        assertFalse(getDs().getMapper().isMapped(ThirdPartyEntity.class));

        assertThrows(MappingException.class, () -> getDs().getMapper().map(ThirdPartyEntity.class));
        assertThrows(MappingException.class, () -> getDs().getMapper().map(ThirdPartyEmbedded.class));

        getDs().getMapper().mapPackageFromClass(HoldsUnannotated.class);

        assertTrue(getDs().getMapper().isMapped(ThirdPartyEmbedded.class));
        assertTrue(getDs().getMapper().isMapped(ThirdPartyEntity.class));

        HoldsUnannotated holdsUnannotated = new HoldsUnannotated();
        holdsUnannotated.embedded = new ThirdPartyEmbedded();
        holdsUnannotated.embedded.number = 42L;
        holdsUnannotated.embedded.field = "Left";
        getDs().save(holdsUnannotated);

        assertEquals(holdsUnannotated, getDs().find(HoldsUnannotated.class).first());

        withConfig(buildConfig(), () -> {
            assertFalse(getDs().getMapper().map(ThirdPartyEntityProxy.class).isEmpty());
            assertFalse(getDs().getMapper().map(ThirdPartyEmbeddedProxy.class).isEmpty());

            EntityModel model = getDs().getMapper().getEntityModel(ThirdPartyEntity.class);
            assertEquals("extEnt", model.getCollectionName());
            assertEquals("ext", model.getDiscriminator());
            assertEquals("_xt", model.getDiscriminatorKey());
            Entity annotation = model.getAnnotation(Entity.class);
            assertEquals("JOURNALED", annotation.concern());
            assertEquals(123, annotation.cap().count());
            assertEquals(456, annotation.cap().value());

            ThirdPartyEntity entity = new ThirdPartyEntity();
            entity.field = "hi";
            entity.number = 42L;
            getDs().save(entity);

            assertEquals(entity, getDs().find(ThirdPartyEntity.class).first());
        });
    }

    @Test
    public void testExternalClassUsingMethods() {
        withConfig(buildConfig(ThirdPartyEntityProxy.class)
                .propertyDiscovery(METHODS), () -> {
                    List<EntityModel> mappedEntities = getMapper().getMappedEntities();
                    assertFalse(mappedEntities.stream()
                            .map(EntityModel::getType)
                            .anyMatch(type -> type.equals(ThirdPartyEntityProxy.class) || type.equals(ThirdPartyEmbeddedProxy.class)));

                    EntityModel model = mappedEntities.stream()
                            .filter(m -> m.getType().equals(ThirdPartyEntity.class))
                            .findFirst()
                            .orElseThrow(
                                    () -> new MappingException(ThirdPartyEntity.class.getName() + " was not found"));
                    assertEquals("extEnt", model.getCollectionName());
                    assertEquals("ext", model.getDiscriminator());
                    assertEquals("_xt", model.getDiscriminatorKey());
                    Entity annotation = model.getAnnotation(Entity.class);
                    assertEquals("JOURNALED", annotation.concern());
                    assertEquals(123, annotation.cap().count());
                    assertEquals(456, annotation.cap().value());

                    ThirdPartyEntity entity = new ThirdPartyEntity();
                    entity.setField("hi");
                    entity.setNumber(42L);
                    getDs().save(entity);

                    assertEquals(entity, getDs().find(ThirdPartyEntity.class).first());
                });
    }

    @ParameterizedTest
    @MethodSource("queryFactories")
    public void testFieldAsDiscriminator(QueryFactory queryFactory) {
        withConfig(buildConfig()
                .queryFactory(queryFactory)
                .enablePolymorphicQueries(true), () -> {
                    BlogImage png = new Png();
                    png.content = "I'm a png";
                    getDs().save(png);

                    BlogImage jpg = new Jpg();
                    jpg.content = "I'm a jpg";
                    getDs().save(jpg);

                    findFirst(getDs(), Png.class, png);
                    findFirst(getDs(), Jpg.class, jpg);
                    Query<BlogImage> query = getDs().find(BlogImage.class);
                    assertEquals(2, query.count(), query.toString());
                    assertListEquals(query.iterator().toList(), of(jpg, png));
                });

    }

    @Test
    public void testFinalField() {
        final ObjectId savedKey = getDs().save(new ContainsFinalField("blah")).id;
        final ContainsFinalField loaded = getDs().find(ContainsFinalField.class)
                .filter(eq("_id", savedKey))
                .first();
        assertNotNull(loaded);
        assertNotNull(loaded.name);
        assertEquals("blah", loaded.name);
    }

    @Test
    public void testFinalFieldNotPersisted() {
        withConfig(buildConfig(ContainsFinalField.class)
                .ignoreFinals(true), () -> {
                    final ObjectId savedKey = getDs().save(new ContainsFinalField("blah")).id;
                    final Document loaded = getDs().getCollection(ContainsFinalField.class)
                            .withDocumentClass(Document.class)
                            .find(Filters.eq("_id", savedKey))
                            .first();
                    assertNotNull(loaded);
                    assertNull(loaded.get("name"));
                });
    }

    @Test
    public void testFinalIdField() {
        final long savedKey = getDs().save(new HasFinalFieldId(12)).id;
        final HasFinalFieldId loaded = getDs().find(HasFinalFieldId.class)
                .filter(eq("_id", savedKey))
                .first();
        assertNotNull(loaded);
        assertEquals(12, loaded.id);
    }

    @Test
    @Disabled("need to add this feature")
    @SuppressWarnings("unchecked")
    public void testGenericKeyedMap() {
        final ContainsXKeyMap<Integer> map = new ContainsXKeyMap<>();
        map.values.put(1, "I'm 1");
        map.values.put(2, "I'm 2");

        getDs().save(map);

        final ContainsXKeyMap<Integer> mapLoaded = getDs().find(ContainsXKeyMap.class).filter(eq("_id", map.id)).first();

        assertNotNull(mapLoaded);

        Map<?, ?> values = mapLoaded.values;
        assertEquals(2, values.size());
        assertNotNull(values.get(1));
        assertNotNull(values.get(2));
    }

    @Test
    public void testIntKeySetStringMap() {
        final ContainsIntKeySetStringMap map = new ContainsIntKeySetStringMap();
        map.values.put(1, Collections.singleton("I'm 1"));
        map.values.put(2, Collections.singleton("I'm 2"));

        getDs().save(map);

        final ContainsIntKeySetStringMap mapLoaded = getDs().find(ContainsIntKeySetStringMap.class)
                .filter(eq("_id", map.id))
                .first();

        assertNotNull(mapLoaded);
        assertEquals(2, mapLoaded.values.size());
        assertNotNull(mapLoaded.values.get(1));
        assertNotNull(mapLoaded.values.get(2));
        assertEquals(1, mapLoaded.values.get(1).size());

        assertNotNull(getDs().find(ContainsIntKeyMap.class).filter(exists("values.2")));
        assertEquals(0, getDs().find(ContainsIntKeyMap.class).filter(exists("values.2").not()).count());
        assertNotNull(getDs().find(ContainsIntKeyMap.class).filter(exists("values.4").not()));
        assertEquals(0, getDs().find(ContainsIntKeyMap.class).filter(exists("values.4")).count());
    }

    @Test
    public void testIntKeyedMap() {
        final ContainsIntKeyMap map = new ContainsIntKeyMap();
        map.values.put(1, "I'm 1");
        map.values.put(2, "I'm 2");

        getDs().save(map);

        final ContainsIntKeyMap mapLoaded = getDs().find(ContainsIntKeyMap.class)
                .filter(eq("_id", map.id))
                .first();

        assertNotNull(mapLoaded);
        assertEquals(2, mapLoaded.values.size());
        assertNotNull(mapLoaded.values.get(1));
        assertNotNull(mapLoaded.values.get(2));

        assertNotNull(getDs().find(ContainsIntKeyMap.class)
                .filter(exists("values.2")));
        assertEquals(0, getDs().find(ContainsIntKeyMap.class)
                .filter(exists("values.2").not())
                .count());
        assertNotNull(getDs().find(ContainsIntKeyMap.class)
                .filter(exists("values.4").not()));
        assertEquals(0, getDs().find(ContainsIntKeyMap.class)
                .filter(exists("values.4"))
                .count());
    }

    @Test
    public void testIntLists() {
        ContainsIntegerList cil = new ContainsIntegerList();
        getDs().save(cil);
        ContainsIntegerList cilLoaded = getDs().find(ContainsIntegerList.class)
                .filter(eq("_id", cil.id))
                .first();
        assertNotNull(cilLoaded);
        assertNotNull(cilLoaded.intList);
        assertEquals(cil.intList.size(), cilLoaded.intList.size());

        cil = new ContainsIntegerList();
        cil.intList = null;
        getDs().save(cil);
        cilLoaded = getDs().find(ContainsIntegerList.class)
                .filter(eq("_id", cil.id))
                .first();
        assertNotNull(cilLoaded);
        assertNotNull(cilLoaded.intList);
        assertEquals(0, cilLoaded.intList.size());

        cil = new ContainsIntegerList();
        cil.intList.add(1);
        getDs().save(cil);
        cilLoaded = getDs().find(ContainsIntegerList.class)
                .filter(eq("_id", cil.id))
                .first();
        assertNotNull(cilLoaded);
        assertNotNull(cilLoaded.intList);
        assertEquals(1, cilLoaded.intList.size());
        assertEquals(1, (int) cilLoaded.intList.get(0));
    }

    @Test
    public void testLoadOnly() {
        getDs().save(new Normal("value"));
        Normal n = getDs().find(Normal.class).first();
        assertNotNull(n);
        assertNotNull(n.name);
        getDs().delete(n);
        getDs().save(new NormalWithLoadOnly());
        n = getDs().find(Normal.class).first();
        assertNotNull(n);
        assertNull(n.name);
        getDs().delete(n);
        getDs().save(new Normal("value21"));
        final NormalWithLoadOnly notSaved = getDs().find(NormalWithLoadOnly.class).first();
        assertNotNull(notSaved);
        assertNotNull(notSaved.name);
        assertEquals("never", notSaved.name);
    }

    @Test
    public void testLongArrayMapping() {
        getDs().save(new ContainsLongAndStringArray());
        ContainsLongAndStringArray loaded = getDs().find(ContainsLongAndStringArray.class).first();
        assertArrayEquals((new ContainsLongAndStringArray()).longs, loaded.longs);
        assertArrayEquals((new ContainsLongAndStringArray()).strings, loaded.strings);

        final ContainsLongAndStringArray array = new ContainsLongAndStringArray();
        array.strings = new String[] { "a", "B", "c" };
        array.longs = new Long[] { 4L, 5L, 4L };
        getDs().save(array);
        loaded = getDs().find(ContainsLongAndStringArray.class)
                .filter(eq("_id", array.id))
                .first();
        assertArrayEquals(array.longs, loaded.longs);
        assertArrayEquals(array.strings, loaded.strings);

        assertNotNull(loaded.id);
    }

    @Test
    public void testMapAsId() {
        final MapAsId mai = new MapAsId();
        mai.id.put("test", "string");
        assertNotNull(getDs().save(mai));
        assertNotNull(getDs().find(MapAsId.class)
                .filter(eq("_id", new Document("test", "string")))
                .first());
    }

    @Test
    public void testMapLike() {
        final ContainsMapLike ml = new ContainsMapLike();
        ml.m.put("first", "test");
        getDs().save(ml);
        final ContainsMapLike mlLoaded = getDs().find(ContainsMapLike.class).first();
        assertNotNull(mlLoaded);
        assertNotNull(mlLoaded.m);
        assertTrue(mlLoaded.m.containsKey("first"));
    }

    @Test
    public void testMapWithEmbeddedInterface() {
        final ContainsMapWithEmbeddedInterface aMap = new ContainsMapWithEmbeddedInterface();
        final Foo f1 = new Foo1();
        final Foo f2 = new Foo2();

        aMap.embeddedValues.put("first", f1);
        aMap.embeddedValues.put("second", f2);
        getDs().save(aMap);

        final ContainsMapWithEmbeddedInterface mapLoaded = getDs().find(ContainsMapWithEmbeddedInterface.class).first();

        assertNotNull(mapLoaded);
        assertEquals(2, mapLoaded.embeddedValues.size());
        assertTrue(mapLoaded.embeddedValues.get("first") instanceof Foo1);
        assertTrue(mapLoaded.embeddedValues.get("second") instanceof Foo2);

    }

    @Test
    public void testMethodMapping() {
        withConfig(buildConfig(MethodMappedUser.class).propertyDiscovery(METHODS), () -> {
            EntityModel model = getDs().getMapper().getEntityModel(MethodMappedUser.class);
            assertTrue(model.getProperties().size() > 0);
            assertNotNull(model.getVersionProperty(), model.getProperties().toString());
            assertNotNull(model.getProperty("dateJoined"));
            assertNotNull(model.getProperty("joined"));
            assertNotNull(model.getProperty("friend_reference"));
            assertNotNull(model.getProperty("morphia_reference"));
        });

    }

    @Test
    public void testObjectIdKeyedMap() {
        final ContainsObjectIdKeyMap map = new ContainsObjectIdKeyMap();
        final ObjectId o1 = new ObjectId("111111111111111111111111");
        final ObjectId o2 = new ObjectId("222222222222222222222222");
        map.values.put(o1, "I'm 1s");
        map.values.put(o2, "I'm 2s");

        getDs().save(map);

        final ContainsObjectIdKeyMap mapLoaded = getDs().find(ContainsObjectIdKeyMap.class).filter(eq("_id", map.id)).first();

        assertNotNull(mapLoaded);
        assertEquals(2, mapLoaded.values.size());
        assertNotNull(mapLoaded.values.get(o1));
        assertNotNull(mapLoaded.values.get(o2));

        assertNotNull(getDs().find(ContainsIntKeyMap.class).filter(exists("values.111111111111111111111111")));
        assertEquals(0, getDs().find(ContainsIntKeyMap.class).filter(exists("values.111111111111111111111111").not()).count());
        assertNotNull(getDs().find(ContainsIntKeyMap.class).filter(exists("values.4").not()));
        assertEquals(0, getDs().find(ContainsIntKeyMap.class).filter(exists("values.4")).count());
    }

    @Test
    public void testPrimMap() {
        final ContainsPrimitiveMap primMap = new ContainsPrimitiveMap();
        primMap.embeddedValues.put("first", 1L);
        primMap.embeddedValues.put("second", 2L);
        primMap.values.put("first", 1L);
        primMap.values.put("second", 2L);
        getDs().save(primMap);

        final ContainsPrimitiveMap primMapLoaded = getDs().find(ContainsPrimitiveMap.class)
                .filter(eq("_id", primMap.id))
                .first();

        assertNotNull(primMapLoaded);
        assertEquals(2, primMapLoaded.embeddedValues.size());
        assertEquals(2, primMapLoaded.values.size());
    }

    @Test
    public void testPrimMapWithNullValue() {
        final ContainsPrimitiveMap primMap = new ContainsPrimitiveMap();
        primMap.embeddedValues.put("first", null);
        primMap.embeddedValues.put("second", 2L);
        primMap.values.put("first", null);
        primMap.values.put("second", 2L);
        getDs().save(primMap);

        final ContainsPrimitiveMap primMapLoaded = getDs().find(ContainsPrimitiveMap.class)
                .filter(eq("_id", primMap.id))
                .first();

        assertNotNull(primMapLoaded);
        assertEquals(2, primMapLoaded.embeddedValues.size());
        assertEquals(2, primMapLoaded.values.size());
    }

    @Test
    //    @Tag("references")
    @Disabled("entity caching needs to be implemented")
    public void testRecursiveReference() {
        /*
         * getMapper().map(RecursiveParent.class, RecursiveChild.class);
         *
         * final RecursiveParent parent = getDs().save(new RecursiveParent());
         * final RecursiveChild child = getDs().save(new RecursiveChild());
         *
         * final RecursiveParent parentLoaded = getDs().find(RecursiveParent.class)
         * .filter(eq("_id", parent.getId()))
         * .first();
         * final RecursiveChild childLoaded = getDs().find(RecursiveChild.class)
         * .filter(eq("_id", child.getId()))
         * .first();
         *
         * parentLoaded.setChild(childLoaded);
         * childLoaded.setParent(parentLoaded);
         *
         * getDs().save(parentLoaded);
         * getDs().save(childLoaded);
         *
         * final RecursiveParent finalParentLoaded = getDs().find(RecursiveParent.class)
         * .filter(eq("_id", parent.getId()))
         * .first();
         * final RecursiveChild finalChildLoaded = getDs().find(RecursiveChild.class)
         * .filter(eq("_id", child.getId()))
         * .first();
         *
         *
         * assertNotNull(finalParentLoaded.getChild());
         * assertNotNull(finalChildLoaded.getParent());
         */
    }

    @Test
    public void testReferenceWithoutIdValue() {
        assertThrows(ReferenceException.class, () -> {
            final Book book = new Book();
            book.author = wrap(getDs(), new Author());
            getDs().save(book);
        });
    }

    @Test
    public void testSubPackagesMapping() {
        // when
        withConfig(buildConfig()
                .packages(of(Versioned.class.getPackageName() + ".*")), () -> {

                    // then
                    List<EntityModel> list = getMapper().getMappedEntities();
                    assertEquals(4, list.size(), list.toString());
                    Collection<Class<?>> classes = list.stream().map(EntityModel::getType)
                            .collect(Collectors.toList());
                    assertTrue(classes.contains(AbstractVersionedBase.class));
                    assertTrue(classes.contains(Versioned.class));
                    assertTrue(classes.contains(VersionedToo.class));
                    assertTrue(classes.contains(VersionedChildEntity.class));
                });
    }

    @Test
    public void transientFields() {
        final HasTransientFields entity = new HasTransientFields();
        entity.javaTransientString = "should not be persisted";
        entity.morphiaTransientString = "should not be persisted";
        entity.javaTransientInt = -1;
        entity.morphiaTransientInt = -1;

        getDs().save(entity);
        Document document = getDocumentCollection(HasTransientFields.class).find().first();
        String string = toString(document);
        Assertions.assertFalse(document.containsKey("morphiaTransientString"), string);
        Assertions.assertFalse(document.containsKey("morphiaTransientInt"), string);
        Assertions.assertFalse(document.containsKey("javaTransientString"), string);
        Assertions.assertFalse(document.containsKey("javaTransientInt"), string);
    }

    protected void findFirst(Datastore datastore, Class<?> type, BlogImage expected) {
        Query<?> query = datastore.find(type);
        assertEquals(1, query.count(), query.toString());
        assertEquals(expected, query.first(), query.toString());
    }

    private void validateField(List<PropertyModel> fields, String mapped, String java) {
        assertNotNull(fields.stream().filter(f -> f.getMappedName().equals(mapped)
                && f.getName().equals(java)),
                mapped);
    }

    private void verify(NamingStrategy strategy, String embeddedValues, String intList) {
        withConfig(buildConfig(ContainsMapWithEmbeddedInterface.class)
                .propertyNaming(strategy), () -> {

                    List<PropertyModel> fields = getMapper().getEntityModel(ContainsMapWithEmbeddedInterface.class).getProperties();
                    validateField(fields, "_id", "id");
                    validateField(fields, embeddedValues, "embeddedValues");

                    fields = getMapper().getEntityModel(ContainsIntegerList.class).getProperties();
                    validateField(fields, "_id", "id");
                    validateField(fields, intList, "intList");
                });
    }

    private enum Enum1 {
        A,
        B
    }

    @Entity
    private interface Foo {
    }

    @Entity
    private abstract static class BaseEntity {
        @Id
        private ObjectId id;

        public String getId() {
            return id.toString();
        }

        public void setId(String id) {
            this.id = new ObjectId(id);
        }
    }

    @Entity
    private static class ConstructorBased {
        @Id
        private final ObjectId id;
        private final String name;
        private final MorphiaReference<ContainsFinalField> reference;

        public ConstructorBased(@Name("id") ObjectId id,
                @Name("name") String name,
                @Name("reference") MorphiaReference<ContainsFinalField> reference) {
            this.id = id;
            this.name = name;
            this.reference = reference;
        }

        @Override
        public int hashCode() {
            int result = id != null ? id.hashCode() : 0;
            result = 31 * result + (name != null ? name.hashCode() : 0);
            result = 31 * result + (reference != null ? reference.hashCode() : 0);
            return result;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof ConstructorBased)) {
                return false;
            }

            final ConstructorBased that = (ConstructorBased) o;

            if (id != null ? !id.equals(that.id) : that.id != null) {
                return false;
            }
            if (name != null ? !name.equals(that.name) : that.name != null) {
                return false;
            }
            return reference != null ? reference.equals(that.reference) : that.reference == null;
        }
    }

    @Entity
    private static class Containers {
        @Id
        private ObjectId id;

        private List<Float> floatList;
        private List<Byte> byteList;
    }

    @Entity
    private static class ContainsByteArray {
        private final byte[] bytes = "Scott".getBytes();
        @Id
        private ObjectId id;
    }

    @Entity
    private static final class ContainsCollection {
        private final Collection<String> coll = new ArrayList<>();
        @Id
        private ObjectId id;

        private ContainsCollection() {
            coll.add("hi");
            coll.add("Scott");
        }
    }

    @Entity
    private static class ContainsEmbeddedArray {
        @Id
        private final ObjectId id = new ObjectId();
        private RenamedEmbedded[] res;
    }

    @Entity
    private static class ContainsEmbeddedEntity {
        @Id
        private final ObjectId id = new ObjectId();
        private ContainsIntegerList cil = new ContainsIntegerList();
    }

    @Entity
    private static class ContainsEnum1KeyMap {
        private final Map<Enum1, String> values = new HashMap<>();
        private final Map<Enum1, String> embeddedValues = new HashMap<>();
        @Id
        private ObjectId id;
    }

    @Entity
    private static class ContainsFinalField {
        private final String name;
        @Id
        private ObjectId id;

        protected ContainsFinalField() {
            name = "foo";
        }

        ContainsFinalField(String name) {
            this.name = name;
        }
    }

    @Entity
    private static class ContainsIntKeyMap {
        private final Map<Integer, String> values = new HashMap<>();
        @Id
        private ObjectId id;
    }

    @Entity
    private static class ContainsIntKeySetStringMap {
        private final Map<Integer, Set<String>> values = new HashMap<>();
        @Id
        private ObjectId id;
    }

    @Entity(value = "cil", useDiscriminator = false)
    private static class ContainsIntegerList {
        @Id
        private ObjectId id;
        private List<Integer> intList = new ArrayList<>();
    }

    @Entity(value = "cil", useDiscriminator = false)
    private static class ContainsIntegerListNew {
        @AlsoLoad("intList")
        private final List<Integer> integers = new ArrayList<>();
        @Id
        private ObjectId id;
    }

    @Entity
    private static class ContainsLongAndStringArray {
        @Id
        private ObjectId id;
        private Long[] longs = { 0L, 1L, 2L };
        private String[] strings = { "Scott", "Rocks" };
    }

    @Entity
    private static class ContainsMapWithEmbeddedInterface {
        private final Map<String, Foo> embeddedValues = new HashMap<>();
        @Id
        private ObjectId id;
    }

    @Entity
    private static class ContainsObjectIdKeyMap {
        private final Map<ObjectId, String> values = new HashMap<>();
        @Id
        private ObjectId id;

        @Override
        public String toString() {
            return new StringJoiner(", ", ContainsObjectIdKeyMap.class.getSimpleName() + "[", "]")
                    .add("id=" + id)
                    .add("values=" + values)
                    .toString();
        }
    }

    @Entity
    private static class ContainsPrimitiveMap {
        private final Map<String, Long> embeddedValues = new HashMap<>();
        private final Map<String, Long> values = new HashMap<>();
        @Id
        private ObjectId id;
    }

    private static class Foo1 implements Foo {
        private String s;
    }

    private static class Foo2 implements Foo {
        private int i;
    }

    @Entity
    private static class HasFinalFieldId {
        @Id
        private final long id;
        private final String name = "some string";

        protected HasFinalFieldId() {
            id = -1;
        }

        HasFinalFieldId(long id) {
            this.id = id;
        }
    }

    @Entity
    private static class HasTransientFields {
        @Id
        private ObjectId id;

        private transient String javaTransientString;
        private transient int javaTransientInt;
        @Transient
        private String morphiaTransientString;
        @Transient
        private int morphiaTransientInt;

    }

    @Entity
    private static class MapAsId {
        @Id
        private final Map<String, String> id = new HashMap<String, String>();
    }

    @Entity("generic_arrays")
    private static class MyEntity {
        @Id
        private String id;
        private Integer[] integers;
        private Super3<Integer>[] super3s;
    }

    @Entity(value = "Normal", useDiscriminator = false)
    private static class Normal {
        @Id
        private final ObjectId id = new ObjectId();
        private String name;

        Normal(String name) {
            this.name = name;
        }

        protected Normal() {
        }
    }

    @Entity(value = "Normal", useDiscriminator = false)
    private static class NormalWithLoadOnly {
        @Id
        private final ObjectId id = new ObjectId();
        @LoadOnly
        private final String name = "never";
    }

    @Entity(useDiscriminator = false)
    private static class RenamedEmbedded {
        private String name;
    }

    private static class Super1<T extends Object> {
        private T field;
    }

    private static class Super2<T extends Serializable> extends Super1<T> {
    }

    private static class Super3<T extends Number> extends Super2<T> {
    }

}
