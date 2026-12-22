package dev.morphia.test;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Consumer;

import com.mongodb.MongoException;
import com.mongodb.client.result.UpdateResult;

import dev.morphia.Datastore;
import dev.morphia.DeleteOptions;
import dev.morphia.ModifyOptions;
import dev.morphia.UpdateOptions;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Indexed;
import dev.morphia.annotations.PreLoad;
import dev.morphia.internal.PathTarget;
import dev.morphia.mapping.Mapper;
import dev.morphia.query.FindOptions;
import dev.morphia.query.Operations;
import dev.morphia.query.Query;
import dev.morphia.query.ValidationException;
import dev.morphia.query.updates.CurrentDateOperator.TypeSpecification;
import dev.morphia.query.updates.UpdateOperator;
import dev.morphia.query.updates.UpdateOperators;
import dev.morphia.test.models.Circle;
import dev.morphia.test.models.FacebookUser;
import dev.morphia.test.models.Grade;
import dev.morphia.test.models.Hotel;
import dev.morphia.test.models.Shape;
import dev.morphia.test.models.Student;
import dev.morphia.test.models.TestEntity;
import dev.morphia.test.models.User;
import dev.morphia.test.models.generics.Child;
import dev.morphia.test.query.TestQuery.CappedPic;
import dev.morphia.test.query.TestQuery.ContainsPic;
import dev.morphia.test.query.TestQuery.Pic;

import org.bson.Document;
import org.bson.RawBsonDocument;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.json.JsonWriterSettings;
import org.bson.types.ObjectId;
import org.hamcrest.CoreMatchers;
import org.hamcrest.MatcherAssert;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static dev.morphia.query.filters.Filters.elemMatch;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.gt;
import static dev.morphia.query.updates.UpdateOperators.addToSet;
import static dev.morphia.query.updates.UpdateOperators.and;
import static dev.morphia.query.updates.UpdateOperators.bit;
import static dev.morphia.query.updates.UpdateOperators.currentDate;
import static dev.morphia.query.updates.UpdateOperators.dec;
import static dev.morphia.query.updates.UpdateOperators.inc;
import static dev.morphia.query.updates.UpdateOperators.max;
import static dev.morphia.query.updates.UpdateOperators.min;
import static dev.morphia.query.updates.UpdateOperators.mul;
import static dev.morphia.query.updates.UpdateOperators.or;
import static dev.morphia.query.updates.UpdateOperators.pop;
import static dev.morphia.query.updates.UpdateOperators.pull;
import static dev.morphia.query.updates.UpdateOperators.pullAll;
import static dev.morphia.query.updates.UpdateOperators.push;
import static dev.morphia.query.updates.UpdateOperators.rename;
import static dev.morphia.query.updates.UpdateOperators.set;
import static dev.morphia.query.updates.UpdateOperators.setOnInsert;
import static dev.morphia.query.updates.UpdateOperators.unset;
import static dev.morphia.query.updates.UpdateOperators.xor;
import static java.lang.String.format;
import static java.time.LocalDate.now;
import static java.util.Arrays.asList;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasItem;

@SuppressWarnings({ "ConstantConditions", "unused" })
public class TestUpdateOperations extends TestBase {

    private static final JsonWriterSettings WRITER_SETTINGS = JsonWriterSettings.builder().indent(true).build();

    public TestUpdateOperations() {
        super(buildConfig(LogHolder.class, CappedPic.class, Shape.class));
    }

    @Test
    public void testSameFieldClauses() {
        var collection = getDatabase().getCollection(getMapper().getEntityModel(User.class).collectionName());
        String elements = "{score: 1, tags: ['a']}, {score: 5, tags: ['a', 'b']}, {score: 9, tags: ['b']}";
        Map<UpdateOperator, String> pulls = Map.of(
                pull("results", gt("score", 5), gt("score", 1)), "{score: 1, tags: ['a']}, {score: 5, tags: ['a', 'b']}",
                pull("results", eq("tags", "a"), eq("tags", "b")), "{score: 1, tags: ['a']}, {score: 9, tags: ['b']}",
                pull("results", eq("score", 5), gt("score", 3)), "{score: 1, tags: ['a']}, {score: 9, tags: ['b']}");
        pulls.forEach((pull, remaining) -> {
            collection.drop();
            collection.insertOne(Document.parse("{results: [" + elements + "]}"));
            getDs().find(User.class).disableValidation().update(pull);
            Assertions.assertEquals(Document.parse("{results: [" + remaining + "]}").get("results"),
                    collection.find().first().get("results"));
        });
    }

    @Test
    public void testPullLiteralDocument() {
        var collection = getDatabase().getCollection(getMapper().getEntityModel(User.class).collectionName());
        String elements = "{x: 1, y: 2}, {y: 2, x: 1}, {x: 1}, {x: 1, y: 2, z: {a: 1, b: 2}}, {$ne: null}, 's', null, 5, [1, 2]";
        // never equal to a pulled document, though $eq would look inside them
        String nested = ", [{x: 1}], [{x: 1}, {$ne: null}]";
        Map<UpdateOperator, String> pulls = new LinkedHashMap<>();
        // a document value is removed only where an element equals it, field order included: #4900
        pulls.put(pull("tags", new Document("$ne", null)),
                "{x: 1, y: 2}, {y: 2, x: 1}, {x: 1}, {x: 1, y: 2, z: {a: 1, b: 2}}, 's', null, 5, [1, 2]" + nested);
        pulls.put(pull("tags", new Document("x", 1).append("y", 2)),
                "{y: 2, x: 1}, {x: 1}, {x: 1, y: 2, z: {a: 1, b: 2}}, {$ne: null}, 's', null, 5, [1, 2]" + nested);
        pulls.put(pull("tags", Map.of("x", 1)),
                "{x: 1, y: 2}, {y: 2, x: 1}, {x: 1, y: 2, z: {a: 1, b: 2}}, {$ne: null}, 's', null, 5, [1, 2]" + nested);
        pulls.put(pull("tags", RawBsonDocument.parse("{x: 1, y: 2, z: {b: 2, a: 1}}")), elements + nested);
        pulls.put(pull("tags", Document.parse("{x: 1, y: 2, z: {a: 1, b: 2}}")),
                "{x: 1, y: 2}, {y: 2, x: 1}, {x: 1}, {$ne: null}, 's', null, 5, [1, 2]" + nested);
        // other values are unchanged
        pulls.put(pull("tags", (Object) null),
                "{x: 1, y: 2}, {y: 2, x: 1}, {x: 1}, {x: 1, y: 2, z: {a: 1, b: 2}}, {$ne: null}, 's', 5, [1, 2]" + nested);
        pulls.put(pull("tags", "s"),
                "{x: 1, y: 2}, {y: 2, x: 1}, {x: 1}, {x: 1, y: 2, z: {a: 1, b: 2}}, {$ne: null}, null, 5, [1, 2]" + nested);
        pulls.put(pull("tags", List.of(1, 2)),
                "{x: 1, y: 2}, {y: 2, x: 1}, {x: 1}, {x: 1, y: 2, z: {a: 1, b: 2}}, {$ne: null}, 's', null, 5" + nested);
        // a condition still goes through a filter
        pulls.put(pull("tags", eq("x", 1)), "{$ne: null}, 's', null, 5, [1, 2]" + nested);
        pulls.forEach((pull, remaining) -> {
            collection.drop();
            collection.insertOne(Document.parse("{tags: [" + elements + nested + "]}"));
            getDs().find(User.class).disableValidation().update(pull);
            Assertions.assertEquals(Document.parse("{tags: [" + remaining + "]}").get("tags"), collection.find().first().get("tags"),
                    String.valueOf(pull.value()));
        });

        // an entity encodes to a document, so it's compared whole too
        getDs().save(new Student(1L, new Grade(80, Map.of("a", "b")), new Grade(90, Map.of("a", "b"))));
        var students = getDatabase().getCollection(getMapper().getEntityModel(Student.class).collectionName());
        Document stored = students.find().first();
        List<Document> grades = new ArrayList<>(stored.getList("grades", Document.class));
        grades.add(new Document(grades.get(0)).append("extra", 1));
        students.updateOne(new Document("_id", 1L), new Document("$set", new Document("grades", grades)));
        getDs().find(Student.class).update(pull("grades", new Grade(80, Map.of("a", "b"))));
        Assertions.assertEquals(grades.subList(1, 3), students.find().first().getList("grades", Document.class));

        // and with other operators in one update
        collection.drop();
        collection.insertOne(Document.parse("{tags: [{x: 1}, {x: 1, y: 2}], results: [{x: 1}, {x: 2}], n: 1}"));
        getDs().find(User.class).disableValidation().update(pull("tags", new Document("x", 1)), pull("results", eq("x", 1)), inc("n"));
        Assertions.assertEquals(Document.parse("{tags: [{x: 1, y: 2}], results: [{x: 2}], n: 2}"),
                collection.find().projection(new Document("_id", 0)).first());
        // a document and a condition on one field are $pullAll and $pull, which the server refuses together
        MongoException e = Assertions.assertThrows(MongoException.class, () -> getDs().find(User.class).disableValidation()
                .update(pull("tags", new Document("x", 1)), pull("tags", eq("y", 2))));
        Assertions.assertTrue(e.getMessage().contains("conflict"), e.getMessage());
    }

    @Test
    public void testPullFieldlessElemMatch() {
        var collection = getDatabase().getCollection(getMapper().getEntityModel(User.class).collectionName());
        Map<UpdateOperator, String> pulls = Map.of(
                pull("grid", elemMatch(gt(4))), "[1, 2], []",
                pull("grid", elemMatch(gt(4)), gt(List.of(6))), "[1, 2], [5], []",
                pull("grid", gt(List.of(6)), elemMatch(gt(4))), "[1, 2], [5], []",
                pull("grid", elemMatch(gt(4)), elemMatch(gt(10)).not()), "[1, 2], [9, 20], []");
        pulls.forEach((pull, remaining) -> {
            collection.drop();
            collection.insertOne(Document.parse("{grid: [[1, 2], [5], [9, 20], []]}"));
            getDs().find(User.class).disableValidation().update(pull);
            Assertions.assertEquals(Document.parse("{grid: [" + remaining + "]}").get("grid"),
                    collection.find().first().get("grid"));
        });

        collection.insertMany(List.of(Document.parse("{grid: [[1, 2], [90]]}"), Document.parse("{grid: [[1, 2]]}")));
        Assertions.assertEquals(1, getDs().find(User.class).disableValidation()
                .filter(elemMatch("grid", elemMatch(gt(50)))).count());

        // a condition holds bare operators or field names, not both
        MongoException e = Assertions.assertThrows(MongoException.class, () -> getDs().find(User.class).disableValidation()
                .update(pull("grid", elemMatch(gt(4)), gt("score", 1))));
        Assertions.assertTrue(e.getMessage().contains("unknown operator: score"), e.getMessage());
    }

    @Test
    public void testRepeatedOperator() {
        // "stars" is stored as "s", so each pair names the same field
        List<List<UpdateOperator>> repeats = List.of(
                List.of(addToSet("stars", 1), addToSet("s", 2)),
                List.of(and("stars", 1), and("s", 2)),
                List.of(bit("stars", 1), bit("s", 2)),
                List.of(currentDate("stars"), currentDate("s").type(TypeSpecification.TIMESTAMP)),
                List.of(inc("stars", 1), inc("s", 2)),
                List.of(inc("stars", 1), dec("s", 2)),
                List.of(max("stars", 1), max("s", 2)),
                List.of(min("stars", 1), min("s", 2)),
                List.of(mul("stars", 1), mul("s", 2)),
                List.of(or("stars", 1), or("s", 2)),
                List.of(pop("stars"), pop("s").removeFirst()),
                List.of(pull("stars", 1), pull("s", 2)),
                List.of(pull("stars", eq("score", 1)), pull("s", eq("score", 5))),
                List.of(pullAll("stars", List.of(1)), pullAll("s", List.of(2))),
                List.of(push("stars", 1), push("s", 2)),
                List.of(rename("stars", "a"), rename("s", "b")),
                List.of(set("stars", 1), set("s", 2)),
                List.of(setOnInsert(Map.of("stars", 1)), setOnInsert(Map.of("s", 2))),
                List.of(unset("stars"), unset("name", "s")),
                List.of(xor("stars", 1), xor("s", 2)));

        Hotel hotel = new Hotel();
        hotel.setName("Ritz");
        hotel.setStars(3);
        getDs().save(hotel);
        Document stored = getDs().getCollection(Hotel.class).withDocumentClass(Document.class).find().first();

        Query<Hotel> query = getDs().find(Hotel.class);
        for (List<UpdateOperator> repeat : repeats) {
            UpdateOperator first = repeat.get(0);
            UpdateOperator second = repeat.get(1);
            assertRepeated(first.operator(), "s", () -> query.update(first, second));
            assertRepeated(first.operator(), "s", () -> query.update(new UpdateOptions().multi(true).upsert(true), first, second));
            assertRepeated(first.operator(), "s", () -> query.modify(first, second));
        }
        // a document is pulled with $pullAll, so that's the operator repeated
        assertRepeated("$pullAll", "s", () -> query.update(pull("stars", new Document("a", 1)), pull("s", new Document("a", 2))));
        assertRepeated("$pullAll", "s", () -> query.update(pull("stars", new Document("a", 1)), pullAll("s", List.of(2))));
        Map<String, Object> bothNames = new LinkedHashMap<>();
        bothNames.put("stars", 1);
        bothNames.put("s", 2);
        assertRepeated("$setOnInsert", "s", () -> query.update(setOnInsert(bothNames)));

        Assertions.assertEquals(stored,
                getDs().getCollection(Hotel.class).withDocumentClass(Document.class).find().first());
        Assertions.assertEquals(1, query.update(inc("stars")).getModifiedCount(), "the query should still work");
        Assertions.assertEquals(4, query.first().getStars());
    }

    @Test
    public void testOperatorsThatDoNotRepeat() {
        Operations operations = new Operations(getDs(), getMapper().getEntityModel(Hotel.class), List.of(
                set("name", "Ritz"), inc("stars"), set("address.street", "Main"), max("stars", 2),
                unset("type", "type"), unset("tags"), and("a", 1), or("b", 2)), false);
        Assertions.assertEquals(Document.parse("{$set: {name: 'Ritz', 'addr.address_street': 'Main'}, $inc: {s: 1}, "
                + "$max: {s: 2}, $unset: {type: '', tags: ''}, $bit: {a: {and: 1}, b: {or: 2}}}"),
                operations.toDocument(getDs()));
    }

    @Test
    public void testDifferentBitOperationsOnOneField() {
        Hotel hotel = new Hotel();
        hotel.setStars(12);
        getDs().save(hotel);

        Query<Hotel> query = getDs().find(Hotel.class);
        query.update(and("stars", 10), or("s", 1), xor("stars", 3));
        Assertions.assertEquals((12 & 10 | 1) ^ 3, query.first().getStars());
        query.update(or("stars", 5), and("stars", 6));
        Assertions.assertEquals((10 | 5) & 6, query.first().getStars());
        assertRepeated("$bit", "s", () -> query.update(and("stars", 10), or("s", 1), and("stars", 3)));
    }

    @Test
    public void testSetEntityWithSetField() {
        Hotel hotel = new Hotel();
        hotel.setName("Ritz");
        hotel.setStars(3);
        getDs().save(hotel);

        Query<Hotel> query = getDs().find(Hotel.class);
        assertRepeated("$set", "s", () -> query.update(set(hotel), set("stars", 5)));
        assertRepeated("$set", "s", () -> query.update(set("stars", 5), set(hotel)));

        // the entity has no start date, so there's nothing to lose
        Date date = new Date(0);
        query.update(set(hotel), set("startDate", date));
        Assertions.assertEquals(date, query.first().getStartDate());
    }

    private static void assertRepeated(String operator, String field, Executable update) {
        ValidationException e = Assertions.assertThrows(ValidationException.class, update, operator);
        assertThat(e.getMessage(), CoreMatchers.startsWith(format("The update repeats %s on '%s'.", operator, field)));
    }

    @Test
    public void retainsClassName() {
        final MapsOfStuff mapsOfStuff = new MapsOfStuff();

        final Stuff1 stuff1 = new Stuff1();
        stuff1.foo = "narf";
        mapsOfStuff.map.put("k1", stuff1);

        final Stuff2 stuff2 = new Stuff2();
        stuff2.bar = "blarg";
        mapsOfStuff.map.put("k2", stuff2);

        getDs().save(mapsOfStuff);

        final Query<MapsOfStuff> query = getDs().find(MapsOfStuff.class);
        query.update(set("map.k2", stuff1));

        // fails due to type now missing
        getDs().find(MapsOfStuff.class).iterator()
                .next();
    }

    @Test
    public void testUpdateWithDocumentConversion() {
        getDs().find(Hotel.class).filter(eq("_id", ObjectId.get()))
                .disableValidation()
                .update(
                        set("last_updated", LocalDateTime.now()),
                        push("logs", List.of(Map.of("1", 1L))),
                        push("user_detail", List.of(new FacebookUser())));
    }

    @Test
    public void shouldUpdateAnArrayElement() {
        // given
        ObjectId parentId = new ObjectId();
        String childName = "Bob";
        String updatedLastName = "updatedLastName";

        Parent parent = new Parent();
        parent.id = parentId;
        parent.children.add(new Child("Anthony", "Child"));
        parent.children.add(new Child(childName, "originalLastName"));
        getDs().save(parent);

        // when
        Query<Parent> query = getDs().find(Parent.class)
                .filter(eq("_id", parentId),
                        eq("children.first", childName));
        UpdateResult updateResult = query.update(set("children.$.last", updatedLastName));

        // then
        assertThat(updateResult.getModifiedCount(), is(1L));
        assertThat(getDs().find(Parent.class)
                .filter(eq("id", parentId)).iterator()
                .next().children, hasItem(new Child(childName, updatedLastName)));
    }

    @Test
    public void testInsertWithRef() {
        final Pic pic = new Pic();
        pic.setName("fist");
        final ObjectId picKey = getDs().save(pic).getId();

        Query<ContainsPic> query = getDs().find(ContainsPic.class)
                .filter(eq("name", "first"),
                        eq("pic", picKey));
        assertInserted(query.update(new UpdateOptions().upsert(true), set("name", "A")));
        MatcherAssert.assertThat(getDs().find(ContainsPic.class).count(), is(1L));
        getDs().find(ContainsPic.class).delete(new DeleteOptions().multi(true));

        query = getDs().find(ContainsPic.class)
                .filter(eq("name", "first"),
                        eq("pic", pic));
        assertInserted(query.update(new UpdateOptions().upsert(true), set("name", "second")));
        MatcherAssert.assertThat(getDs().find(ContainsPic.class).count(), is(1L));

        //test reading the object.
        final ContainsPic cp = getDs().find(ContainsPic.class).first();
        assertThat(cp, is(notNullValue()));
        MatcherAssert.assertThat(cp.getName(), is("second"));
        MatcherAssert.assertThat(cp.getPic(), is(notNullValue()));
        MatcherAssert.assertThat(cp.getPic().getName(), is(notNullValue()));
        MatcherAssert.assertThat(cp.getPic().getName(), is("fist"));
    }

    @Test
    public void testInsertUpdate() {
        assertInserted(getDs().find(Circle.class)
                .filter(eq("radius", 0))
                .update(new UpdateOptions().upsert(true), inc("radius", 1D)));
    }

    @Test
    public void testInvalidPathsInUpdates() {
        Consumer<Datastore> test = (datastore) -> {
            Query<CappedPic> query = getDs().find(CappedPic.class);
            Assertions.assertThrows(ValidationException.class, () -> query.update(max("bad.name", 12)));
            query.first();
        };

        test.accept(getDs());
        withConfig(buildConfig().legacy(), () -> {
            test.accept(getDs());
        });
    }

    @Test
    public void testInvalidPathsInModify() {
        Consumer<Datastore> test = (datastore) -> {
            Query<CappedPic> query = getDs().find(CappedPic.class);
            Assertions.assertThrows(ValidationException.class, () -> query.modify(new ModifyOptions(), max("bad.name", 12)));
            query.first();
        };

        test.accept(getDs());
        withConfig(buildConfig().legacy(), () -> {
            test.accept(getDs());
        });
    }

    @Test
    public void testPolymorphicUpsert() {
        withConfig(buildConfig()
                .enablePolymorphicQueries(true), () -> {
                    final ObjectId id = new ObjectId();
                    final double originalValue = 2D;

                    Datastore ds = getDs();
                    Query<Circle> query = ds.find(Circle.class)
                            .filter(eq("id", id));
                    assertInserted(query.update(new UpdateOptions().upsert(true), setOnInsert(Map.of("radius", originalValue))));

                    Shape first = ds.find(Shape.class).first();
                    Assertions.assertNotNull(first);
                    Assertions.assertTrue(first instanceof Circle);
                    Assertions.assertEquals(originalValue, ((Circle) first).getRadius());
                });
    }

    @Test
    public void testUpdateRef() {
        final ContainsPic cp = new ContainsPic();
        cp.setName("cp one");

        getDs().save(cp);

        final Pic pic = new Pic();
        pic.setName("fist");
        getDs().save(pic);

        Query<ContainsPic> query = getDs().find(ContainsPic.class)
                .filter(eq("name", cp.getName()));
        UpdateResult result = query.update(set("pic", pic));
        Assertions.assertEquals(1, result.getModifiedCount());

        //test reading the object.
        final ContainsPic cp2 = getDs().find(ContainsPic.class).iterator()
                .next();
        assertThat(cp2, is(notNullValue()));
        MatcherAssert.assertThat(cp.getName(), CoreMatchers.is(cp2.getName()));
        MatcherAssert.assertThat(cp2.getPic(), is(notNullValue()));
        MatcherAssert.assertThat(cp2.getPic().getName(), is(notNullValue()));
        MatcherAssert.assertThat(pic.getName(), CoreMatchers.is(cp2.getPic().getName()));

        //test reading the object.
        final ContainsPic cp3 = getDs().find(ContainsPic.class).iterator()
                .next();
        assertThat(cp3, is(notNullValue()));
        MatcherAssert.assertThat(cp.getName(), CoreMatchers.is(cp3.getName()));
        MatcherAssert.assertThat(cp3.getPic(), is(notNullValue()));
        MatcherAssert.assertThat(cp3.getPic().getName(), is(notNullValue()));
        MatcherAssert.assertThat(pic.getName(), CoreMatchers.is(cp3.getPic().getName()));
    }

    @Test
    public void testUpdateWithDifferentType() {
        final ContainsInt cInt = new ContainsInt();
        cInt.val = 21;
        getDs().save(cInt);

        Query<ContainsInt> query = getDs().find(ContainsInt.class);

        final UpdateResult res = query.update(inc("val", 1.1D));
        assertUpdated(res);

        Assertions.assertEquals(22, query.iterator()
                .next().val);
    }

    @Test
    public void testValidationBadFieldName() {
        Assertions.assertThrows(ValidationException.class, () -> {
            Query<Circle> query = getDs().find(Circle.class)
                    .filter(eq("radius", 0));
            query.update(inc("rad", 1D));
        });
    }

    @Test
    public void testValidation() {
        getDs().getCollection(Circle.class).drop();
        Query<Circle> query = getDs().find(Circle.class)
                .disableValidation()
                .filter(eq("radius", 0));
        query.update(new UpdateOptions().upsert(true),
                inc("rad", 1D));

        Document shapes = getDs().find(Document.class, new FindOptions().collection("shapes"))
                .first();
        Assertions.assertTrue(shapes.containsKey("rad"));
    }

    @Test
    public void testUpsert() {
        ContainsIntArray cIntArray = new ContainsIntArray();
        ContainsIntArray control = new ContainsIntArray();
        getDs().save(asList(cIntArray, control));

        Query<ContainsIntArray> query = getDs().find(ContainsIntArray.class);

        doUpdates(cIntArray, control, query.update(addToSet("values", 4)),
                new Integer[] { 1, 2, 3, 4 });

        doUpdates(cIntArray, control, query.update(addToSet("values", asList(4, 5))),
                new Integer[] { 1, 2, 3, 4, 5 });

        assertInserted(getDs().find(ContainsIntArray.class)
                .filter(eq("values", new Integer[] { 4, 5, 7 }))
                .update(new UpdateOptions().upsert(true), addToSet("values", 6)));

        query = getDs().find(ContainsIntArray.class,
                new FindOptions()
                        .logQuery())
                .filter(eq("values", new Integer[] { 4, 5, 7, 6 }));
        Assertions.assertNotNull(query.first(), query.getLoggedQuery());
    }

    private void assertInserted(UpdateResult res) {
        Assertions.assertNotNull(res.getUpsertedId());
        Assertions.assertEquals(0, res.getModifiedCount());
    }

    private void assertUpdated(UpdateResult res) {
        Assertions.assertEquals(res.getModifiedCount(), 1);
    }

    private void doUpdates(ContainsIntArray updated, ContainsIntArray control, UpdateResult result, Integer[] target) {
        assertUpdated(result);
        assertThat(getDs().find(ContainsIntArray.class)
                .filter(eq("_id", updated.id))
                .first().values,
                is(target));
        assertThat(getDs().find(ContainsIntArray.class)
                .filter(eq("_id", control.id))
                .first().values,
                is(new Integer[] { 1, 2, 3 }));

        Assertions.assertEquals(1, result.getMatchedCount());
        assertThat(getDs().find(ContainsIntArray.class)
                .filter(eq("_id", updated.id))
                .first().values,
                is(target));
        assertThat(getDs().find(ContainsIntArray.class)
                .filter(eq("_id", control.id))
                .first().values,
                is(new Integer[] { 1, 2, 3 }));
    }

    private Integer[] get(ContainsIntArray array) {
        return getDs().find(ContainsIntArray.class)
                .filter(eq("_id", array.id))
                .first().values;
    }

    private enum TestEnum {
        ANYVAL,
        ANOTHERVAL
    }

    @Entity
    private static class ContainsInt {
        @Id
        private ObjectId id;
        private int val;
    }

    @Entity
    private static class ContainsIntArray {
        private Integer[] values = { 1, 2, 3 };
        @Id
        private ObjectId id;
    }

    @Entity
    private static final class DumbArrayElement {
        private String name;

        public DumbArrayElement() {
        }

        private DumbArrayElement(String name) {
            this.name = name;
        }
    }

    @Entity
    private static final class DumbColl {
        @Id
        private ObjectId id;
        private LocalDateTime localDateTime;
        private String opaqueId;
        private List<DumbArrayElement> fromArray;

        private DumbColl() {
        }

        private DumbColl(String opaqueId) {
            this.opaqueId = opaqueId;
        }
    }

    @Entity
    private static class EmbeddedObjTest {
        private String name;
        private String value;

        public EmbeddedObjTest() {
        }

        public EmbeddedObjTest(String name, String value) {
            this.name = name;
            this.value = value;
        }
    }

    @Entity
    public static class Log {
        private long receivedTs;
        private String value;

        public Log() {
        }

        public Log(long value) {
            this.value = "Log" + value;
            receivedTs = value;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Log log)) {
                return false;
            }
            return receivedTs == log.receivedTs && Objects.equals(value, log.value);
        }

        @Override
        public int hashCode() {
            return Objects.hash(receivedTs, value);
        }

        @Override
        public String toString() {
            return format("EntityLog{receivedTs=%s, value='%s'}", receivedTs, value);
        }
    }

    @Entity(useDiscriminator = false)
    private static class LogHolder {
        @Id
        private ObjectId id;
        @Indexed
        private String uuid;
        private Log log;
        private List<Log> logs = new ArrayList<>();
        private Document raw;

        public Log getLog() {
            return log;
        }

        public void setLog(Log log) {
            this.log = log;
        }

        public List<Log> getLogs() {
            return logs;
        }

        public void setLogs(List<Log> logs) {
            this.logs = logs;
        }

        @Override
        public int hashCode() {
            int result = id != null ? id.hashCode() : 0;
            result = 31 * result + (uuid != null ? uuid.hashCode() : 0);
            result = 31 * result + (log != null ? log.hashCode() : 0);
            result = 31 * result + (logs != null ? logs.hashCode() : 0);
            result = 31 * result + (raw != null ? raw.hashCode() : 0);
            return result;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof LogHolder)) {
                return false;
            }

            final LogHolder logHolder = (LogHolder) o;

            if (!Objects.equals(id, logHolder.id)) {
                return false;
            }
            if (!Objects.equals(uuid, logHolder.uuid)) {
                return false;
            }
            if (!Objects.equals(log, logHolder.log)) {
                return false;
            }
            if (!Objects.equals(logs, logHolder.logs)) {
                return false;
            }
            return Objects.equals(raw, logHolder.raw);
        }

        @Override
        public String toString() {
            return new StringJoiner(", ", LogHolder.class.getSimpleName() + "[", "]")
                    .add("id=" + id)
                    .add("uuid='" + uuid + "'")
                    .add("log=" + log)
                    .add("logs=" + logs)
                    .add("raw=" + raw)
                    .toString();
        }

        @PreLoad
        public void preload(Document raw) {
            this.raw = raw;
        }
    }

    @Entity
    public static class MapsOfStuff {
        @Id
        private ObjectId id;
        private Map<String, TestEntity> map = new HashMap<>();

    }

    @Entity
    private static final class Parent {
        @Id
        private ObjectId id;
        private Set<Child> children = new HashSet<>();
    }

    public static class Stuff1 extends TestEntity {
        private String foo;
    }

    public static class Stuff2 extends TestEntity {
        private String bar;
    }

    @Entity
    private static class TestMapWithEnumKey {
        @Id
        private ObjectId id;
        private Map<TestEnum, EmbeddedObjTest> map;

    }

    private static Iterator<TranslationParams> paths() {
        List<TranslationParams> list = new ArrayList<>();

        list.addAll(prepParams("stars", "s"));
        // dec by 1 to exclude set(Entity) since there will be no path translation to check
        var expected = Arrays.stream(UpdateOperators.class
                .getDeclaredMethods())
                .filter(m -> !m.getName().equals("$jacocoInit")
                        && !(m.getName().equals("set") && m.getParameterCount() == 1))
                .toList();
        Assertions.assertEquals(expected.size(), list.size(), "Should have checks for all UpdateOperators methods");
        list.addAll(prepParams("s", "s"));

        list.addAll(prepParams("address.street", "addr.address_street"));
        list.addAll(prepParams("address.address_street", "addr.address_street"));

        list.addAll(prepParams("addr.street", "addr.address_street"));
        list.addAll(prepParams("addr.address_street", "addr.address_street"));

        return list.iterator();
    }

    @NotNull
    private static List<TranslationParams> prepParams(String updateName, String mappedName) {
        LocalTime now = LocalTime.of(15, 16, 17);
        Date date = new Date(107, 14, 15);
        return List.of(
                new TranslationParams(updateName, mappedName, addToSet(updateName, "MARKER")),
                new TranslationParams(updateName, mappedName, addToSet(updateName, List.of("MARKER"))),
                new TranslationParams(updateName, mappedName, and(updateName, 42)),
                new TranslationParams(updateName, mappedName, bit(updateName, 42)),
                new TranslationParams(updateName, mappedName, currentDate(updateName)),
                new TranslationParams(updateName, mappedName, dec(updateName)),
                new TranslationParams(updateName, mappedName, dec(updateName, 42)),
                new TranslationParams(updateName, mappedName, inc(updateName)),
                new TranslationParams(updateName, mappedName, inc(updateName, 42)),
                new TranslationParams(updateName, mappedName, max(updateName, 42)),
                new TranslationParams(updateName, mappedName, max(updateName, now)),
                new TranslationParams(updateName, mappedName, max(updateName, date)),
                new TranslationParams(updateName, mappedName, min(updateName, 42)),
                new TranslationParams(updateName, mappedName, min(updateName, now)),
                new TranslationParams(updateName, mappedName, min(updateName, date)),
                new TranslationParams(updateName, mappedName, mul(updateName, 42)),
                new TranslationParams(updateName, mappedName, or(updateName, 42)),
                new TranslationParams(updateName, mappedName, pop(updateName)),
                new TranslationParams(updateName, mappedName, pull(updateName, eq("name", "MARKER"))),
                new TranslationParams(updateName, mappedName, pull(updateName, "carrots")),
                new TranslationParams(updateName, mappedName, pullAll(updateName, List.of("MARKER"))),
                new TranslationParams(updateName, mappedName, push(updateName, "MARKER")),
                new TranslationParams(updateName, mappedName, push(updateName, List.of("MARKER"))),
                new TranslationParams(updateName, mappedName, rename(updateName, "MARKER")),
                new TranslationParams(updateName, mappedName, set(updateName, "MARKER")),
                new TranslationParams(updateName, mappedName, setOnInsert(Map.of(mappedName, "MARKER"))),
                new TranslationParams(updateName, mappedName, unset(updateName, updateName, updateName, updateName)),
                new TranslationParams(updateName, mappedName, xor(updateName, 42)));
    }

    public record TranslationParams(String updateName, String mappedName, UpdateOperator operator) {
    }

    @ParameterizedTest
    @MethodSource("paths")
    public void testPathTranslations(TestUpdateOperations.TranslationParams params) {
        CodecRegistry registry = getDs().getCodecRegistry();
        Operations value = new Operations(getDs(), getMapper().getEntityModel(Hotel.class), List.of(params.operator), true);

        var json = toString(value.toDocument(getDs()));

        String format = format("\"%s\"", params.mappedName);
        boolean contains = json.contains(format);
        Assertions.assertTrue(contains, format("failed to find '%s' in:%n%s", format, json));
    }

    private Document toDocument(Class type, UpdateOperator update) {
        var ds = getDs();
        Mapper mapper = ds.getMapper();
        final Operations operations = new Operations(ds, mapper.getEntityModel(type), List.of(update), false);

        PathTarget pathTarget = new PathTarget(mapper, mapper.getEntityModel(type), update.field(), false);
        (update).datastore(ds);
        operations.add(update);
        return operations.toDocument(ds);
    }

}
