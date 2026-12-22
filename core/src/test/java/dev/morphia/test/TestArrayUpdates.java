package dev.morphia.test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.geojson.Point;
import com.mongodb.client.model.geojson.Polygon;
import com.mongodb.client.model.geojson.Position;

import dev.morphia.Datastore;
import dev.morphia.ModifyOptions;
import dev.morphia.UpdateOptions;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.query.Query;
import dev.morphia.query.Type;
import dev.morphia.query.filters.EqFilter;
import dev.morphia.query.filters.Filter;
import dev.morphia.test.models.Grade;
import dev.morphia.test.models.Student;

import org.bson.BsonDocument;
import org.bson.BsonInt32;
import org.bson.BsonNull;
import org.bson.BsonRegularExpression;
import org.bson.BsonTimestamp;
import org.bson.BsonValue;
import org.bson.Document;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.types.Binary;
import org.bson.types.Code;
import org.bson.types.Decimal128;
import org.bson.types.MaxKey;
import org.bson.types.MinKey;
import org.bson.types.ObjectId;
import org.bson.types.Symbol;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import static dev.morphia.query.filters.Filters.all;
import static dev.morphia.query.filters.Filters.and;
import static dev.morphia.query.filters.Filters.bitsAllClear;
import static dev.morphia.query.filters.Filters.bitsAllSet;
import static dev.morphia.query.filters.Filters.bitsAnyClear;
import static dev.morphia.query.filters.Filters.bitsAnySet;
import static dev.morphia.query.filters.Filters.box;
import static dev.morphia.query.filters.Filters.center;
import static dev.morphia.query.filters.Filters.centerSphere;
import static dev.morphia.query.filters.Filters.elemMatch;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.exists;
import static dev.morphia.query.filters.Filters.geoIntersects;
import static dev.morphia.query.filters.Filters.geoWithin;
import static dev.morphia.query.filters.Filters.gt;
import static dev.morphia.query.filters.Filters.gte;
import static dev.morphia.query.filters.Filters.in;
import static dev.morphia.query.filters.Filters.lt;
import static dev.morphia.query.filters.Filters.lte;
import static dev.morphia.query.filters.Filters.mod;
import static dev.morphia.query.filters.Filters.ne;
import static dev.morphia.query.filters.Filters.nin;
import static dev.morphia.query.filters.Filters.nor;
import static dev.morphia.query.filters.Filters.or;
import static dev.morphia.query.filters.Filters.polygon;
import static dev.morphia.query.filters.Filters.regex;
import static dev.morphia.query.filters.Filters.size;
import static dev.morphia.query.filters.Filters.type;
import static dev.morphia.query.updates.UpdateOperators.inc;
import static dev.morphia.query.updates.UpdateOperators.set;
import static java.util.Collections.singletonMap;
import static org.junit.jupiter.api.Assertions.assertAll;

public class TestArrayUpdates extends TestBase {

    @Test
    public void testUpdatesWithArrayFilters() {
        final Datastore datastore = getDs();

        datastore.save(new Student(1L, new Grade(80, singletonMap("name", "Homework")),
                new Grade(90, singletonMap("name", "Test"))));

        Query<Student> grade80 = datastore.find(Student.class)
                .filter(eq("_id", 1L),
                        eq("grades.marks", 80));
        Query<Student> grade90 = datastore.find(Student.class)
                .filter(eq("_id", 1L),
                        eq("grades.marks", 90));

        Assertions.assertNotNull(grade80.iterator().tryNext());
        Assertions.assertNotNull(grade90.iterator().tryNext());

        Query<Student> student = datastore.find(Student.class).filter(eq("_id", 1L));

        student.update(new UpdateOptions()
                .arrayFilter(lt("elem.marks", 90)),
                inc("grades.$[elem].marks", 5));

        Assertions.assertNull(grade80.iterator().tryNext());
        Assertions.assertNotNull(grade90.iterator().tryNext());

        Assertions.assertNotNull(datastore.find(Student.class)
                .filter(eq("_id", 1L),
                        eq("grades.marks", 85))
                .iterator()
                .tryNext());
        Assertions.assertNotNull(grade90.iterator().tryNext());

        student.update(new UpdateOptions()
                .arrayFilter(lt("elem.marks", 90).not()),
                inc("grades.$[elem].marks", 5));

        Assertions.assertNull(grade90.iterator().tryNext());
        Assertions.assertNotNull(datastore.find(Student.class)
                .filter(eq("_id", 1L),
                        eq("grades.marks", 95))
                .iterator()
                .tryNext());

    }

    @Test
    public void testArrayFilterWithSeveralConditions() {
        // The server takes one array filter per identifier, so both conditions on elem go in one filter.
        UpdateOptions options = new UpdateOptions().arrayFilter(gte("elem.marks", 80), lt("elem.marks", 90).not(),
                gte("elem.weight", 2));
        Assertions.assertEquals(List.of(BsonDocument.parse("{'elem.marks': {$gte: 80, $not: {$lt: 90}}, 'elem.weight': {$gte: 2}}")),
                options.getArrayFilters().stream()
                        .map(filter -> filter.toBsonDocument(Document.class, getDs().getCodecRegistry())).toList());
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> new UpdateOptions().arrayFilter(gte("elem.marks", 80), gte("elem.marks", 85)));

        Datastore datastore = getDs();
        datastore.save(new Student(2L, new Grade(80, singletonMap("name", "Homework")),
                new Grade(85, singletonMap("name", "Quiz")), new Grade(95, singletonMap("name", "Test"))));
        datastore.find(Student.class).filter(eq("_id", 2L))
                .update(new UpdateOptions().arrayFilter(gte("elem.marks", 80), lt("elem.marks", 90)),
                        inc("grades.$[elem].marks", 1));
        for (int marks : List.of(81, 86, 95)) {
            Assertions.assertNotNull(datastore.find(Student.class).filter(eq("_id", 2L), eq("grades.marks", marks)).first(),
                    "marks " + marks);
        }
    }

    /** The filters whose codecs write something other than their name and raw value have to be encoded as they are in a query. */
    @Test
    public void testArrayFilterEncodesEveryFilter() {
        List<Object> numbers = List.of(1, 4, 6, 9);
        Point near = new Point(new Position(1, 1));
        Point far = new Point(new Position(50, 50));
        Polygon square = new Polygon(List.of(new Position(0, 0), new Position(0, 5), new Position(5, 5), new Position(5, 0),
                new Position(0, 0)));
        List<Object> points = List.of(new Document("p", List.of(1.0, 1.0)), new Document("p", List.of(50.0, 50.0)));
        List<Object> named = List.of(new Document("n", "Abc"), new Document("n", "xyz"), new Document("other", 1));
        List<Object> grid = List.of(List.of(1, 5), List.of(2, 3), List.of(9, 20));

        assertAll(
                () -> assertUpdated(grid, List.of(0, 2), elemMatch("e", gt(4))),
                () -> assertUpdated(grid, List.of(1), elemMatch("e", gt(4)).not()),
                () -> assertUpdated(grid, List.of(0), elemMatch("e", gt(4), lt(8))),
                () -> assertUpdated(grid, List.of(0), elemMatch("e", gt(4)), lt("e", 2)),
                () -> assertUpdated(grid, List.of(1), elemMatch("e", gt(4)).not(), size("e", 2)),
                () -> assertUpdated(
                        List.of(new Document("a", List.of(new Document("b", 1))), new Document("a", List.of(new Document("b", 7)))),
                        List.of(1), elemMatch("e.a", gt("b", 4), lt("b", 8))),
                () -> assertUpdated(numbers, List.of(0, 3), or(lt("e", 2), gt("e", 8))),
                () -> assertUpdated(numbers, List.of(1, 2), nor(lt("e", 2), gt("e", 8))),
                () -> assertUpdated(numbers, List.of(1, 2), and(gt("e", 2), lt("e", 8))),
                () -> assertUpdated(numbers, List.of(3), or(lt("e", 2), gt("e", 8)), or(eq("e", 9), eq("e", 4))),
                () -> assertUpdated(numbers, List.of(3), or(lt("e", 2), gt("e", 8)), gt("e", 5)),
                () -> assertUpdated(numbers, List.of(1), mod("e", 4, 0)),
                () -> assertUpdated(numbers, List.of(0, 2, 3), mod("e", 4, 0).not()),
                () -> assertUpdated(numbers, List.of(1, 2), or(lt("e", 2), gt("e", 8)).not()),
                () -> assertUpdated(numbers, List.of(0, 1, 2), nor(lt("e", 2), lt("e", 8)).not()),
                () -> assertUpdated(numbers, List.of(0, 3), and(gt("e", 2), lt("e", 8)).not()),
                () -> assertUpdated(numbers, List.of(2), eq("e", 6)),
                () -> assertUpdated(numbers, List.of(0, 1, 3), eq("e", 6).not()),
                () -> assertUpdated(numbers, List.of(2), eq("e", 6), gt("e", 5)),
                () -> assertUpdated(numbers, List.of(0, 2), in("e", List.of(1, 6))),
                () -> assertUpdated(List.of(1, "a", 2.5), List.of(1), type("e", Type.STRING)),
                () -> assertUpdated(List.of(1, "a", 2.5), List.of(0, 1), type("e", Type.STRING, Type.INTEGER_32_BIT)),
                () -> assertUpdated(named, List.of(0), regex("e.n", "^a").caseInsensitive()),
                () -> assertUpdated(named, List.of(1, 2), regex("e.n", "^a").caseInsensitive().not()),
                () -> assertUpdated(named, List.of(0), regex("e.n", "^A"), ne("e.n", "xyz")),
                () -> assertUpdated(named, List.of(0, 1), exists("e.n")),
                () -> assertUpdated(named, List.of(2), exists("e.n").not()),
                () -> assertUpdated(points, List.of(0), box("e.p", new Point(new Position(0, 0)), new Point(new Position(5, 5)))),
                () -> assertUpdated(points, List.of(0), center("e.p", near, 2)),
                () -> assertUpdated(points, List.of(1), centerSphere("e.p", far, 0.1)),
                () -> assertUpdated(points, List.of(0), polygon("e.p", new Point(new Position(0, 0)), new Point(new Position(0, 5)),
                        new Point(new Position(5, 0)))),
                () -> assertUpdated(points, List.of(1),
                        box("e.p", new Point(new Position(0, 0)), new Point(new Position(5, 5))).not()),
                () -> assertUpdated(points, List.of(1), center("e.p", near, 2).not()),
                () -> assertUpdated(points, List.of(0), centerSphere("e.p", far, 0.1).not()),
                () -> assertUpdated(points, List.of(1), polygon("e.p", new Point(new Position(0, 0)), new Point(new Position(0, 5)),
                        new Point(new Position(5, 0))).not()),
                () -> assertUpdated(points, List.of(0), geoWithin("e.p", square)),
                () -> assertUpdated(points, List.of(1), geoWithin("e.p", square).not()),
                () -> assertUpdated(points, List.of(0), geoIntersects("e.p", square)));
    }

    /** A value is compared as it is: an operator in a document, as user input can hold, must not run. */
    @Test
    public void testArrayFilterKeepsExplicitEq() {
        Document operator = new Document("$ne", null);
        List<Object> values = List.of(new Document("n", 1), new Document("n", 2));

        assertAll(
                () -> assertEncoded("{'e.n': {$eq: {$ne: null}}}", eq("e.n", operator)),
                () -> assertEncoded("{'e.n': {$not: {$eq: {$ne: null}}}}", eq("e.n", operator).not()),
                () -> assertEncoded("{'e.n': {$eq: 1, $gt: 0}}", eq("e.n", 1), gt("e.n", 0)),
                () -> assertEncoded("{$or: [{'e.n': {$eq: {$ne: null}}}]}", or(eq("e.n", operator))),
                () -> assertEncoded("{$and: [{$nor: [{'e.n': {$eq: {$ne: null}}}]}]}", and(nor(eq("e.n", operator)))),
                () -> assertEncoded("{e: {$elemMatch: {n: {$eq: {$ne: null}}}}}", elemMatch("e", eq("n", operator))),
                () -> assertEncoded("{e: {$not: {$elemMatch: {n: {$eq: {$ne: null}}}}}}", elemMatch("e", eq("n", operator)).not()),
                () -> assertEncoded("{e: {$elemMatch: {$eq: {$ne: null}}}}", elemMatch("e", eq("", operator))),
                () -> assertEncoded("{e: {$elemMatch: {$not: {$eq: 1}}}}", elemMatch("e", eq("", 1).not())),
                () -> assertUpdated(List.of("abc", new BsonRegularExpression("^a")), List.of(1), eq("e", Pattern.compile("^a"))),
                () -> assertEncoded("{e: {$elemMatch: {n: {$eq: {$regularExpression: {pattern: '^a', options: ''}}}}}}",
                        eq("e", elemMatch(eq("n", Pattern.compile("^a"))))),
                () -> assertEncoded("{e: {$all: [{$elemMatch: {n: {$eq: {$ne: null}}}}]}}",
                        all("e", List.of(elemMatch(eq("n", operator))))),
                () -> assertEncoded("{e: {$all: [{$elemMatch: {n: {$eq: {$ne: null}}}}]}}",
                        all("e", new Filter[] { elemMatch(eq("n", operator)) })),
                () -> assertEncoded("{e: {$all: {$elemMatch: {n: {$eq: {$ne: null}}}}}}", all("e", elemMatch(eq("n", operator)))),
                () -> assertUpdated(List.of(List.of(new Document("n", 1)), List.of(new Document("n", 2))), List.of(1),
                        all("e", List.of(elemMatch(eq("n", 2))))),
                () -> assertUpdated(List.of(List.of(new Document("n", 1))), List.of(), all("e", List.of(elemMatch(eq("n", operator))))),
                () -> assertUpdated(values, List.of(), eq("e.n", operator)),
                () -> assertUpdated(values, List.of(), or(eq("e.n", operator))),
                () -> assertUpdated(values, List.of(0, 1), nor(eq("e.n", operator))),
                () -> assertUpdated(List.of(List.of(new Document("n", 1))), List.of(), elemMatch("e", eq("n", operator))),
                () -> assertUpdated(values, List.of(1), eq("e.n", 2), gt("e.n", 0)));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new UpdateOptions().arrayFilter(eq("e.n", 1), eq("e.n", 2)));
    }

    /** A filter whose value is all it holds is sent as its name and that value. */
    @Test
    public void testArrayFilterSendsPlainFiltersAsGiven() {
        CodecRegistry registry = getDs().getCodecRegistry();
        List<Object> values = Arrays.asList(null, 1, 2L, 3.5, 1.5f, true, 'c', "text", new Date(1793514600000L), LocalDate.of(2026, 11, 1),
                LocalDateTime.of(2026, 7, 1, 1, 30), Instant.ofEpochMilli(1793514600000L), new ObjectId(), UUID.randomUUID(),
                new Decimal128(5), new Binary(new byte[] { 1 }), new byte[] { 1, 2 }, Pattern.compile("^a", Pattern.CASE_INSENSITIVE),
                new BsonRegularExpression("^a", "i"), new BsonTimestamp(5, 1), new MinKey(), new MaxKey(), new Symbol("s"),
                new Code("return 1"), Type.STRING, List.of(1, "a", new Document("$ne", 1)), Set.of(1), new Integer[] { 1, 2 },
                new Document("$ne", null), new Document("a", new Document("b", List.of(new Document("$gt", 1)))), Map.of("$gt", 1),
                new BsonDocument("$ne", BsonNull.VALUE), new BsonInt32(4), new Document(), new Grade(80, singletonMap("name", "Test")));
        List<Executable> checks = new ArrayList<>();
        for (Object value : values) {
            for (Supplier<Filter> filter : List.<Supplier<Filter>> of(() -> eq("e.n", value), () -> ne("e.n", value),
                    () -> gt("e.n", value),
                    () -> gte("e.n", value), () -> lt("e.n", value), () -> lte("e.n", value), () -> nin("e.n", value),
                    () -> all("e.n", value),
                    () -> bitsAllSet("e.n", value), () -> bitsAllClear("e.n", value), () -> bitsAnySet("e.n", value),
                    () -> bitsAnyClear("e.n", value))) {
                Document operator = new Document(filter.get().getName(), value);
                // eq compares bare unless the server would read the value as operators, or a regex as a pattern to match
                BsonValue encoded = new Document("e.n", value).toBsonDocument(Document.class, registry).get("e.n");
                boolean bare = filter.get() instanceof EqFilter && !encoded.isDocument() && !encoded.isRegularExpression();
                checks.add(() -> assertEncoded(new Document("e.n", bare ? value : operator).toBsonDocument(Document.class, registry),
                        filter.get()));
                checks.add(() -> assertEncoded(new Document("e.n", new Document("$not", operator)).toBsonDocument(Document.class, registry),
                        filter.get().not()));
            }
        }
        checks.add(() -> assertEncoded("{e: {$in: [1, {$ne: 1}]}}", in("e", List.of(1, new Document("$ne", 1)))));
        checks.add(() -> assertEncoded("{e: {$size: 2}}", size("e", 2)));
        assertAll(checks);
    }

    private void assertEncoded(String expected, Filter... conditions) {
        assertEncoded(BsonDocument.parse(expected), conditions);
    }

    private void assertEncoded(BsonDocument expected, Filter... conditions) {
        UpdateOptions options = new UpdateOptions().arrayFilter(conditions[0], Arrays.copyOfRange(conditions, 1, conditions.length));
        Assertions.assertEquals(expected, options.getArrayFilters().get(0).toBsonDocument(Document.class, getDs().getCodecRegistry()));
    }

    @Test
    public void testArrayFilterOnAnEntityAndWithModify() {
        Query<Student> student = getDs().find(Student.class).filter(eq("_id", 3L));
        getDs().save(new Student(3L, new Grade(80, singletonMap("name", "Homework")), new Grade(90, singletonMap("name", "Test"))));
        student.update(new UpdateOptions().arrayFilter(or(eq("elem.marks", 90), exists("elem.none"))), inc("grades.$[elem].marks", 5));
        Assertions.assertNotNull(getDs().find(Student.class).filter(eq("_id", 3L), eq("grades.marks", 95)).first());

        // ModifyOptions takes only driver filters, which these are once built
        UpdateOptions options = new UpdateOptions().arrayFilter(mod("elem.marks", 95, 0));
        student.modify(new ModifyOptions().arrayFilters(options.getArrayFilters()), inc("grades.$[elem].marks", 1));
        Assertions.assertNotNull(getDs().find(Student.class).filter(eq("_id", 3L), eq("grades.marks", 96)).first());
        Assertions.assertNotNull(getDs().find(Student.class).filter(eq("_id", 3L), eq("grades.marks", 80)).first());
    }

    /**
     * Sets the elements of an array that match the array filter on {@code e}, with update and with modify.
     *
     * @param values   the array
     * @param expected the indexes of the elements that match
     */
    private void assertUpdated(List<Object> values, List<Integer> expected, Filter... conditions) {
        UpdateOptions options = new UpdateOptions().arrayFilter(conditions[0], Arrays.copyOfRange(conditions, 1, conditions.length));
        MongoCollection<Document> collection = getDatabase().getCollection("arrayFilters");
        Query<Values> query = getDs().find(Values.class);
        for (boolean modify : List.of(false, true)) {
            collection.drop();
            collection.insertOne(new Document("_id", 1).append("v", values));
            if (modify) {
                query.modify(new ModifyOptions().arrayFilters(options.getArrayFilters()), set("v.$[e]", "hit"));
            } else {
                query.update(options, set("v.$[e]", "hit"));
            }
            List<Object> updated = collection.find().first().getList("v", Object.class);
            Assertions.assertEquals(expected, IntStream.range(0, values.size()).filter(i -> "hit".equals(updated.get(i))).boxed().toList(),
                    "%s, modify: %s".formatted(Arrays.toString(conditions), modify));
        }
    }

    @Entity(value = "arrayFilters", useDiscriminator = false)
    private static class Values {
        @Id
        private int id;
        private List<Object> v;
    }
}
