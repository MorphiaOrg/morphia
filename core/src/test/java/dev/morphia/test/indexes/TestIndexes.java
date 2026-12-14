package dev.morphia.test.indexes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;

import com.mongodb.MongoCommandException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.CollationCaseFirst;
import com.mongodb.client.model.CollationMaxVariable;
import com.mongodb.client.model.CollationStrength;
import com.mongodb.client.model.geojson.Point;
import com.mongodb.client.model.geojson.Position;

import dev.morphia.annotations.Collation;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Field;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Index;
import dev.morphia.annotations.IndexOptions;
import dev.morphia.annotations.Indexed;
import dev.morphia.annotations.Indexes;
import dev.morphia.annotations.Property;
import dev.morphia.annotations.Text;
import dev.morphia.mapping.MapperOptions.PropertyDiscovery;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.test.TestBase;
import dev.morphia.test.indexes.errors.MultipleTextIndexes;
import dev.morphia.test.models.methods.MethodMappedUser;
import dev.morphia.utils.IndexDirection;
import dev.morphia.utils.IndexType;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static com.mongodb.client.model.CollationAlternate.SHIFTED;
import static dev.morphia.test.util.IndexMatcher.hasIndexNamed;
import static dev.morphia.utils.IndexType.DESC;
import static dev.morphia.utils.IndexType.TEXT;
import static java.util.stream.Collectors.toSet;
import static org.bson.Document.parse;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TestIndexes extends TestBase {
    public TestIndexes() {
        super(buildConfig(UniqueIndexOnValue.class)
                .codecProvider(new ZDTCodecProvider())
                .applyIndexes(true));
    }

    @Test
    public void indexTypefromValue() {
        assertEquals(IndexType.ASC, IndexType.fromValue(1));
        assertEquals(IndexType.DESC, IndexType.fromValue(-1));
        assertEquals(IndexType.GEO2D, IndexType.fromValue("2d"));
        assertEquals(IndexType.GEO2DSPHERE, IndexType.fromValue("2dsphere"));
        assertEquals(IndexType.HASHED, IndexType.fromValue("hashed"));
        assertEquals(IndexType.TEXT, IndexType.fromValue("text"));
    }

    @Test
    public void mutipleUniqueIndexed() {
        long value = 7L;

        try {
            final UniqueIndexOnValue entityWithUniqueName = new UniqueIndexOnValue();
            entityWithUniqueName.setValue(value);
            entityWithUniqueName.setUnique(1);
            getDs().save(entityWithUniqueName);

            final UniqueIndexOnValue entityWithSameName = new UniqueIndexOnValue();
            entityWithSameName.setValue(value);
            entityWithSameName.setUnique(2);
            getDs().save(entityWithSameName);

            Assertions.fail("Should have gotten a duplicate key exception");
        } catch (Exception ignored) {
        }

        value = 10L;
        try {
            final UniqueIndexOnValue first = new UniqueIndexOnValue();
            first.setValue(1);
            first.setUnique(value);
            getDs().save(first);

            final UniqueIndexOnValue second = new UniqueIndexOnValue();
            second.setValue(2);
            second.setUnique(value);
            getDs().save(second);

            Assertions.fail("Should have gotten a duplicate key exception");
        } catch (Exception ignored) {
        }
    }

    @Test
    public void shouldErrorWhenCreatingA2dIndexOnGeoJson() {
        assertThrows(MongoCommandException.class, () -> {
            withConfig(buildConfig(Place2D.class)
                    .applyIndexes(false), () -> {
                        Place2D pointB = new Place2D(new Point(new Position(3.1, 7.5)), "Point B");
                        getDs().save(pointB);

                        getDs().applyIndexes();
                    });
        });
    }

    @Test
    public void shouldNotAllowMultipleTextIndexes() {
        assertThrows(MongoCommandException.class, () -> {
            getMapper().map(MultipleTextIndexes.class);
            getDs().ensureIndexes();
        });
    }

    @Test
    public void testCanCreate2dSphereIndexes() {
        List<Document> indexInfo = getIndexInfo(Place.class);
        assertThat(indexInfo.size(), is(2));
        assertThat(indexInfo, hasIndexNamed("location_2dsphere"));
    }

    @Test
    public void testCanCreate2dSphereIndexesOnLegacyCoordinatePairs() {
        List<Document> indexInfo = getIndexInfo(LegacyPlace.class);
        assertThat(indexInfo, hasIndexNamed("location_2dsphere"));
    }

    @Test
    public void testClassIndexInherit() {
        final EntityModel entityModel = getMapper().getEntityModel(Circle.class);
        assertNotNull(entityModel);

        assertNotNull(entityModel.getAnnotation(Indexes.class));

        assertEquals(Set.of("_id_", "radius_1", "description_1", "foo_1"),
                getIndexInfo(Circle.class)
                        .stream()
                        .map(i -> (String) i.get("name"))
                        .collect(toSet()));
    }

    @Test
    public void testExpireAfterClassAnnotation() {
        getDs().save(new ClassAnnotation());

        final List<Document> indexes = getIndexInfo(ClassAnnotation.class);
        assertEquals(2, indexes.size());
        Document index = null;
        for (Document candidateIndex : indexes) {
            if (candidateIndex.containsKey("expireAfterSeconds")) {
                index = candidateIndex;
            }
        }
        assertNotNull(index);
        assertTrue(index.containsKey("expireAfterSeconds"));
        assertEquals(5, ((Number) index.get("expireAfterSeconds")).intValue());
    }

    @Test
    public void testIndexedField() {
        getDs().save(new HasExpiryField());

        final List<Document> indexes = getIndexInfo(HasExpiryField.class);

        assertNotNull(indexes);
        assertEquals(2, indexes.size());
        Document index = null;
        for (Document candidateIndex : indexes) {
            if (candidateIndex.containsKey("expireAfterSeconds")) {
                index = candidateIndex;
            }
        }
        assertNotNull(index);
        assertEquals(5, ((Number) index.get("expireAfterSeconds")).intValue());
    }

    @Test
    public void testIndexedRecursiveEntity() {
        getMapper().getEntityModel(CircularEmbeddedEntity.class);
        getDs().getCollection(CircularEmbeddedEntity.class).drop();
        getDs().ensureIndexes(CircularEmbeddedEntity.class);
        assertThat(getIndexInfo(CircularEmbeddedEntity.class), hasIndexNamed("a_1"));
    }

    @Test
    public void testIndexes() {
        getDs().ensureIndexes(TestWithIndexOption.class);
        List<Document> indexInfo = getIndexInfo(TestWithIndexOption.class);
        assertEquals(2, indexInfo.size());
        assertBackground(indexInfo);
        for (Document document : indexInfo) {
            if (document.get("name").equals("collated")) {
                assertEquals(parse("{ name : { $exists : true } }"),
                        document.get("partialFilterExpression"));
                Document collation = (Document) document.get("collation");
                collation.remove("version");

                Document parse = parse("{ 'locale': 'en_US', "
                        + "'alternate': 'shifted',"
                        + "'backwards': true,"
                        + "'caseFirst': 'upper',"
                        + "'caseLevel': true,"
                        + "'maxVariable': 'space',"
                        + "'normalization': true,"
                        + "'numericOrdering': true,"
                        + "'strength': 5 }");
                assertEquals(parse, collation, collation.toJson());
            }
        }

        getDs().ensureIndexes(TestWithDeprecatedIndex.class);
        assertEquals(2, getIndexInfo(TestWithDeprecatedIndex.class).size());
        assertBackground(getIndexInfo(TestWithDeprecatedIndex.class));

        getDs().ensureIndexes(TestWithHashedIndex.class);
        assertEquals(2, getIndexInfo(TestWithHashedIndex.class).size());
        assertHashed(getIndexInfo(TestWithHashedIndex.class));
    }

    private void assertBackground(List<Document> indexInfo) {
        for (Document document : indexInfo) {
            if (!document.getString("name").equals("_id_")) {
                assertTrue(document.getBoolean("background"));
            }
        }
    }

    private void assertHashed(List<Document> indexInfo) {
        for (Document document : indexInfo) {
            if (!document.getString("name").equals("_id_")) {
                assertEquals("hashed", ((Document) document.get("key")).get("hashedValue"));
            }
        }
    }

    @Test
    public void testInheritedFieldIndex() {
        assertEquals(4, getIndexInfo(Circle.class).size());
    }

    @Test
    public void testMethodMapping() {
        withConfig(buildConfig(MethodMappedUser.class)
                .applyIndexes(true)
                .propertyDiscovery(PropertyDiscovery.METHODS), () -> assertEquals(3, getIndexInfo(MethodMappedUser.class).size()));
    }

    @Test
    public void testMixedIndexes() {
        assertThat(getIndexInfo(Ad2.class), hasIndexNamed("active_1_lastMod_-1"));
        assertThat(getIndexInfo(Ad2.class), hasIndexNamed("lastMod_1"));
    }

    @Test
    public void testNamedIndexEntity() {
        assertThat(getIndexInfo(NamedIndexOnValue.class), hasIndexNamed("value_ascending"));
    }

    @Test
    public void testPolymorphicIndexes() {
        getDs().getMapper().map(Event.class, CustomEvent.class, TaskEvent.class);
        getDs().ensureIndexes(Event.class);
        MongoDatabase database = getDs().getDatabase();
        MongoCollection<Document> collection = database.getCollection(getMapper().getEntityModel(Event.class).getCollectionName());
        List<Document> documents = collection.listIndexes().into(new ArrayList<>());
        assertFalse(documents.isEmpty());
    }

    @Test
    public void testSingleAnnotation() {
        List<Document> indexInfo = getIndexInfo(CompoundTextIndex.class);
        Assertions.assertEquals(2, indexInfo.size());
        boolean found = false;
        for (Document document : indexInfo) {
            if (document.get("name").equals("indexing_test")) {
                found = true;
                Assertions.assertEquals("russian", document.get("default_language"), document.toString());
                Assertions.assertEquals("nativeTongue", document.get("language_override"), document.toString());
                Assertions.assertEquals(1, ((Document) document.get("weights")).get("name"), document.toString());
                Assertions.assertEquals(10, ((Document) document.get("weights")).get("nick"), document.toString());
                Assertions.assertEquals(1, ((Document) document.get("key")).get("age"), document.toString());
            }
        }
        Assertions.assertTrue(found);
    }

    @Test
    public void testTextAnnotation() {
        Class<SingleFieldTextIndex> clazz = SingleFieldTextIndex.class;

        List<Document> indexInfo = getIndexInfo(clazz);
        Assertions.assertEquals(2, indexInfo.size(), indexInfo.toString());
        boolean found = false;
        for (Document document : indexInfo) {
            if (document.get("name").equals("single_annotation")) {
                found = true;
                Assertions.assertEquals("english", document.get("default_language"), document.toString());
                Assertions.assertEquals("nativeTongue", document.get("language_override"), document.toString());
                Assertions.assertEquals(10, ((Document) document.get("weights")).get("nickName"), document.toString());
            }
        }
        Assertions.assertTrue(found, indexInfo.toString());

    }

    @Entity
    @Indexes(@Index(fields = { @Field("active"),
            @Field(value = "lastModified", type = IndexType.DESC) }, options = @IndexOptions(unique = true)))
    private static class Ad2 {
        @Id
        private long id;

        @Indexed
        @Property("lastMod")
        private long lastModified;

        @Indexed
        private boolean active;
    }

    @Entity("circles")
    @Indexes(@Index(fields = @Field("radius")))
    private static class Circle extends Shape {
        private final double radius = 1;

        Circle() {
            description = "Circles are round and can be rolled along the ground.";
        }
    }

    @Entity
    private static class CircularEmbeddedEntity {
        @Id
        private final ObjectId id = new ObjectId();
        private String name;
        @Indexed
        private CircularEmbeddedEntity a;
    }

    @Entity
    @Indexes(@Index(fields = @Field("offerExpiresAt"), options = @IndexOptions(expireAfterSeconds = 5)))
    private static class ClassAnnotation {
        private final Date offerExpiresAt = new Date();
        @Id
        private ObjectId id;
    }

    @Entity
    @Indexes(@Index(fields = { @Field(value = "name", type = TEXT),
            @Field(value = "nick", type = TEXT, weight = 10),
            @Field(value = "age") }, options = @IndexOptions(name = "indexing_test", language = "russian", languageOverride = "nativeTongue")))
    private static class CompoundTextIndex {
        @Id
        private ObjectId id;
        private String name;
        private Integer age;
        @Property("nick")
        private String nickName;
        private String nativeTongue;
    }

    @Entity("event")
    @Indexes({
            @Index(fields = @Field(value = "start", type = IndexType.DESC)),
            @Index(fields = @Field(value = "end", type = IndexType.DESC)),
            @Index(fields = @Field(value = "creationTime", type = IndexType.DESC)),
            @Index(fields = {
                    @Field(value = "category", type = IndexType.DESC),
                    @Field(value = "start", type = IndexType.DESC),
                    @Field(value = "end", type = IndexType.DESC),
                    @Field(value = "_t", type = IndexType.ASC)
            })
    })
    private static abstract class Event {
        @Id
        private ObjectId id;
        String start;
        String end;
        String category;
        Instant creationTime;
    };

    private static class CustomEvent extends Event {
    }

    private static class TaskEvent extends Event {
    }

    @Entity
    @Indexes(@Index(fields = { @Field("actor.actorObject.userId"),
            @Field(value = "actor.actorType", type = DESC) }, options = @IndexOptions(disableValidation = true, partialFilter = "{ 'actor.actorObject.userId': { $exists: true }, 'actor.actorType': { $exists: true } }")))
    private static class FeedEvent {
        @Id
        private ObjectId id;
    }

    @Entity
    private static class HasExpiryField {
        @Indexed(options = @IndexOptions(expireAfterSeconds = 5))
        private final Date offerExpiresAt = new Date();
        @Id
        private ObjectId id;
    }

    @Entity
    private static class InboxEvent {
        @Id
        private ObjectId id;
        private FeedEvent feedEvent;
    }

    @Entity
    private static class LegacyPlace {
        @Id
        private long id;

        @Indexed(IndexDirection.GEO2DSPHERE)
        private double[] location;
    }

    @Entity
    private static class NamedIndexOnValue {
        @Indexed(options = @IndexOptions(name = "value_ascending"))
        private final long value = 4;
        @Id
        private ObjectId id;
    }

    @Entity
    private static class Place {
        @Id
        private long id;

        @Indexed(IndexDirection.GEO2DSPHERE)
        private Object location;
    }

    @Entity
    private static final class Place2D {
        @Id
        private ObjectId id;
        @Indexed(IndexDirection.GEO2D)
        private Point location;
        private String name;

        private Place2D(Point location, String name) {
            this.location = location;
            this.name = name;
        }

        private Place2D() {
        }
    }

    @Entity
    @Indexes(@Index(fields = @Field("description")))
    public abstract static class Shape {
        @Id
        ObjectId id;
        String description;
        @Indexed
        String foo;
    }

    @Entity
    private static class SingleFieldTextIndex {
        @Id
        private ObjectId id;
        private String name;
        @Text(value = 10, options = @IndexOptions(name = "single_annotation", languageOverride = "nativeTongue"))
        private String nickName;

    }

    @Entity(useDiscriminator = false)
    @Indexes({ @Index(options = @IndexOptions(background = true), fields = @Field("name")) })
    private static class TestWithDeprecatedIndex {
        @Id
        private ObjectId id;
        private String name;

    }

    @Entity(useDiscriminator = false)
    @Indexes({ @Index(options = @IndexOptions(), fields = { @Field(value = "hashedValue", type = IndexType.HASHED) }) })
    private static class TestWithHashedIndex {
        @Id
        private ObjectId id;
        private String hashedValue;

    }

    @Entity(useDiscriminator = false)
    @Indexes({
            @Index(options = @IndexOptions(name = "collated", partialFilter = "{ name : { $exists : true } }", collation = @Collation(locale = "en_US", alternate = SHIFTED, backwards = true, caseFirst = CollationCaseFirst.UPPER, caseLevel = true, maxVariable = CollationMaxVariable.SPACE, normalization = true, numericOrdering = true, strength = CollationStrength.IDENTICAL), background = true), fields = {
                    @Field(value = "name") }) })
    private static class TestWithIndexOption {
        @Id
        private ObjectId id;
        private String name;

    }

    @Entity
    private static class UniqueIndexOnValue {
        @Id
        private ObjectId id;

        @Indexed(options = @IndexOptions(name = "l_ascending", unique = true))
        private long value;

        @Indexed(options = @IndexOptions(unique = true))
        private long unique;

        private String name;

        public void setUnique(long value) {
            this.unique = value;
        }

        public void setValue(long value) {
            this.value = value;
        }
    }
}
