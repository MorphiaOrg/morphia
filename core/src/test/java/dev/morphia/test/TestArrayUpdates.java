package dev.morphia.test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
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
import dev.morphia.query.FindOptions;
import dev.morphia.query.Query;
import dev.morphia.query.Type;
import dev.morphia.query.filters.Filter;
import dev.morphia.test.models.Grade;
import dev.morphia.test.models.Student;

import org.bson.BsonDocument;
import org.bson.BsonInt32;
import org.bson.BsonNull;
import org.bson.BsonRegularExpression;
import org.bson.BsonTimestamp;
import org.bson.Document;
import org.bson.RawBsonDocument;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.types.Binary;
import org.bson.types.Code;
import org.bson.types.Decimal128;
import org.bson.types.MaxKey;
import org.bson.types.MinKey;
import org.bson.types.ObjectId;
import org.testng.annotations.Test;

import static dev.morphia.query.filters.Filters.all;
import static dev.morphia.query.filters.Filters.and;
import static dev.morphia.query.filters.Filters.bitsAnyClear;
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
import static java.lang.String.format;
import static java.util.Collections.singletonMap;
import static java.util.stream.Collectors.toList;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

public class TestArrayUpdates extends TestBase {
    @Test
    public void testStudents() {
        final Datastore datastore = getDs();

        datastore.save(new Student(1L, new Grade(80, singletonMap("name", "Homework")),
                new Grade(90, singletonMap("name", "Test"))));

        Query<Student> testQuery = datastore.find(Student.class)
                .filter(eq("_id", 1L),
                        eq("grades.data.name", "Test"),
                        eq("grades.data.bad.path.should.be.null", null));
        assertNotNull(testQuery.iterator(new FindOptions().limit(1))
                .tryNext());

        testQuery.update(set("grades.$.data.name", "Makeup Test"))
                .execute();

        assertNull(testQuery.iterator(new FindOptions().limit(1))
                .tryNext());

        assertNotNull(datastore.find(Student.class)
                .filter(eq("_id", 1L),
                        eq("grades.data.name", "Makeup Test"))
                .iterator(new FindOptions().limit(1))
                .tryNext());
    }

    @Test
    public void testUpdates() {
        BatchData theBatch = new BatchData();
        theBatch.files.add(new Files(0, "fileName1", "fileHash1"));
        theBatch.files.add(new Files(0, "fileName2", "fileHash2"));
        getDs().save(theBatch);
        ObjectId id = theBatch.id;

        theBatch = new BatchData();
        theBatch.files.add(new Files(0, "fileName3", "fileHash3"));
        theBatch.files.add(new Files(0, "fileName4", "fileHash4"));
        getDs().save(theBatch);
        ObjectId id2 = theBatch.id;

        getDs().find(BatchData.class)
                .filter(eq("_id", id),
                        eq("files.fileName", "fileName1"))
                .update(set("files.$.fileHash", "new hash"))
                .execute();

        BatchData data = getDs().find(BatchData.class)
                .filter(eq("_id", id)).iterator(new FindOptions().limit(1))
                .tryNext();

        assertEquals(data.files.get(0).fileHash, "new hash");
        assertEquals(data.files.get(1).fileHash, "fileHash2");

        data = getDs().find(BatchData.class)
                .filter(eq("_id", id2))
                .iterator(new FindOptions().limit(1))
                .tryNext();

        assertEquals(data.files.get(0).fileHash, "fileHash3");
        assertEquals(data.files.get(1).fileHash, "fileHash4");
    }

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

        assertNotNull(grade80.iterator().tryNext());
        assertNotNull(grade90.iterator().tryNext());

        Query<Student> student = datastore.find(Student.class).filter(eq("_id", 1L));

        student.update(inc("grades.$[elem].marks", 5))
                .execute(new UpdateOptions()
                        .arrayFilter(lt("elem.marks", 90)));

        assertNull(grade80.iterator().tryNext());
        assertNotNull(grade90.iterator().tryNext());

        assertNotNull(datastore.find(Student.class)
                .filter(eq("_id", 1L),
                        eq("grades.marks", 85))
                .iterator()
                .tryNext());
        assertNotNull(grade90.iterator().tryNext());

        student.update(inc("grades.$[elem].marks", 5))
                .execute(new UpdateOptions()
                        .arrayFilter(lt("elem.marks", 90).not()));

        assertNull(grade90.iterator().tryNext());
        assertNotNull(datastore.find(Student.class)
                .filter(eq("_id", 1L),
                        eq("grades.marks", 95))
                .iterator()
                .tryNext());

    }

    /** The filters that write more than their name and raw value have to be encoded as they are in a query. */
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
        List<Object> nested = List.of(new Document("a", List.of(new Document("b", 1))), new Document("a", List.of(new Document("b", 7))));
        Point origin = new Point(new Position(0, 0));
        Point corner = new Point(new Position(5, 5));
        Point[] triangle = { origin, new Point(new Position(0, 5)), new Point(new Position(5, 0)) };

        List<Runnable> checks = List.of(
                () -> assertUpdated(nested, List.of(1), elemMatch("e.a", gt("b", 4), lt("b", 8))),
                () -> assertUpdated(nested, List.of(0), elemMatch("e.a", gt("b", 4), lt("b", 8)).not()),
                () -> assertUpdated(numbers, List.of(0, 3), or(lt("e", 2), gt("e", 8))),
                () -> assertUpdated(numbers, List.of(1, 2), nor(lt("e", 2), gt("e", 8))),
                () -> assertUpdated(numbers, List.of(1, 2), and(gt("e", 2), lt("e", 8))),
                () -> assertUpdated(numbers, List.of(1, 2), or(lt("e", 2), gt("e", 8)).not()),
                () -> assertUpdated(numbers, List.of(0, 1, 2), nor(lt("e", 2), lt("e", 8)).not()),
                () -> assertUpdated(numbers, List.of(0, 3), and(gt("e", 2), lt("e", 8)).not()),
                () -> assertUpdated(numbers, List.of(1), or(lt("e", 2), mod("e", 4, 0).not()).not()),
                () -> assertUpdated(numbers, List.of(1), mod("e", 4, 0)),
                () -> assertUpdated(numbers, List.of(0, 2, 3), mod("e", 4, 0).not()),
                () -> assertUpdated(numbers, List.of(0, 2, 3), or(mod("e", 4, 0).not())),
                () -> assertUpdated(numbers, List.of(2), eq("e", 6)),
                () -> assertUpdated(numbers, List.of(0, 1, 3), eq("e", 6).not()),
                () -> assertUpdated(numbers, List.of(0, 2), in("e", List.of(1, 6))),
                () -> assertUpdated(grid, List.of(0, 1, 2), size("e", 2)),
                () -> assertUpdated(List.of(1, "a", 2.5), List.of(1), type("e", Type.STRING)),
                () -> assertUpdated(named, List.of(0), regex("e.n", "^a").caseInsensitive()),
                () -> assertUpdated(named, List.of(1, 2), regex("e.n", "^a").caseInsensitive().not()),
                () -> assertUpdated(named, List.of(0, 1), exists("e.n")),
                () -> assertUpdated(named, List.of(2), exists("e.n").not()),
                () -> assertUpdated(points, List.of(0), box("e.p", origin, corner)),
                () -> assertUpdated(points, List.of(1), box("e.p", origin, corner).not()),
                () -> assertUpdated(points, List.of(0), center("e.p", near, 2)),
                () -> assertUpdated(points, List.of(1), center("e.p", near, 2).not()),
                () -> assertUpdated(points, List.of(1), centerSphere("e.p", far, 0.1)),
                () -> assertUpdated(points, List.of(0), centerSphere("e.p", far, 0.1).not()),
                () -> assertUpdated(points, List.of(0), polygon("e.p", triangle)),
                () -> assertUpdated(points, List.of(1), polygon("e.p", triangle).not()),
                () -> assertUpdated(points, List.of(0), geoWithin("e.p", square)),
                () -> assertUpdated(points, List.of(1), geoWithin("e.p", square).not()),
                () -> assertUpdated(points, List.of(0), geoIntersects("e.p", square)),
                () -> assertUpdated(points, List.of(1), geoIntersects("e.p", square).not()));
        List<String> failures = new ArrayList<>();
        for (Runnable check : checks) {
            try {
                check.run();
            } catch (AssertionError | RuntimeException e) {
                failures.add(e.getMessage());
            }
        }
        assertTrue(failures.isEmpty(), String.join("\n", failures));
    }

    /** A value is compared as it is: an operator in a document, as user input can hold, must not run. */
    @Test
    public void testArrayFilterKeepsExplicitEq() {
        Document operator = new Document("$ne", null);
        List<Object> values = List.of(new Document("n", 1), new Document("n", 2));

        assertEncoded("{'e.n': {$eq: {$ne: null}}}", eq("e.n", operator));
        assertEncoded("{'e.n': {$not: {$eq: {$ne: null}}}}", eq("e.n", operator).not());
        assertEncoded("{$or: [{'e.n': {$eq: {$ne: null}}}]}", or(eq("e.n", operator)));
        assertEncoded("{$and: [{$nor: [{'e.n': {$eq: {$ne: null}}}]}]}", and(nor(eq("e.n", operator))));
        assertEncoded("{e: {$elemMatch: {n: {$eq: {$ne: null}}}}}", elemMatch("e", eq("n", operator)));
        assertEncoded("{e: {$not: {$elemMatch: {n: {$eq: {$ne: null}}}}}}", elemMatch("e", eq("n", operator)).not());
        assertUpdated(values, List.of(), eq("e.n", operator));
        assertUpdated(values, List.of(), or(eq("e.n", operator)));
        assertUpdated(values, List.of(0, 1), nor(eq("e.n", operator)));
        assertUpdated(List.of(List.of(new Document("n", 1))), List.of(), elemMatch("e", eq("n", operator)));
    }

    /** A filter whose value is all it holds is sent as its name and that value, as before. */
    @Test
    public void testArrayFilterSendsPlainFiltersAsGiven() {
        CodecRegistry registry = getDs().getCodecRegistry();
        List<Object> values = Arrays.asList(null, 1, 2L, 3.5, true, "text", new Date(1793514600000L), LocalDate.of(2026, 11, 1),
                LocalDateTime.of(2026, 7, 1, 1, 30), new ObjectId(), UUID.randomUUID(), new Decimal128(5), new Binary(new byte[] { 1 }),
                Pattern.compile("^a", Pattern.CASE_INSENSITIVE), new BsonRegularExpression("^a", "i"), new BsonTimestamp(5, 1),
                new MinKey(), new MaxKey(), new Code("return 1"), List.of(1, "a", new Document("$ne", 1)), new Document("$ne", null),
                new Document("a", new Document("b", List.of(new Document("$gt", 1)))), Map.of("$gt", 1),
                new BsonDocument("$ne", BsonNull.VALUE), RawBsonDocument.parse("{x: 1, $ne: null}"), new BsonInt32(4), new Document());
        List<String> failures = new ArrayList<>();
        for (Object value : values) {
            for (Supplier<Filter> filter : List.<Supplier<Filter>> of(() -> eq("e.n", value), () -> ne("e.n", value),
                    () -> gt("e.n", value), () -> gte("e.n", value), () -> lt("e.n", value), () -> lte("e.n", value),
                    () -> nin("e.n", value), () -> all("e.n", value), () -> bitsAnyClear("e.n", value))) {
                Document operator = new Document(filter.get().getName(), value);
                for (boolean not : List.of(false, true)) {
                    BsonDocument expected = new Document("e.n", not ? new Document("$not", operator) : operator)
                            .toBsonDocument(Document.class, registry);
                    Filter condition = not ? filter.get().not() : filter.get();
                    BsonDocument actual = encode(condition);
                    if (!expected.equals(actual)) {
                        failures.add(format("%s: expected %s, got %s", condition, expected, actual));
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), String.join("\n", failures));
    }

    private BsonDocument encode(Filter filter) {
        UpdateOptions options = new UpdateOptions().arrayFilter(filter);
        return options.getArrayFilters().get(0).toBsonDocument(Document.class, getDs().getCodecRegistry());
    }

    private void assertEncoded(String expected, Filter filter) {
        assertEquals(encode(filter), BsonDocument.parse(expected), filter.toString());
    }

    /**
     * Sets the elements of an array that match the array filter on {@code e}, with update and with modify.
     *
     * @param values   the array
     * @param expected the indexes of the elements that match
     */
    private void assertUpdated(List<Object> values, List<Integer> expected, Filter filter) {
        UpdateOptions options = new UpdateOptions().arrayFilter(filter);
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
            assertEquals(IntStream.range(0, values.size()).filter(i -> "hit".equals(updated.get(i))).boxed().collect(toList()),
                    expected, format("%s, modify: %s", filter, modify));
        }
    }

    @Entity(value = "arrayFilters", useDiscriminator = false)
    private static class Values {
        @Id
        private int id;
        private List<Object> v;
    }

    @Entity
    private static class BatchData {

        private final List<Files> files = new ArrayList<>();
        @Id
        private ObjectId id;

        @Override
        public String toString() {
            return format("BatchData{id=%s, files=%s}", id, files);
        }
    }

    @Entity
    private static class Files {
        private int position;
        private String fileName = "";
        private String fileHash = "";

        public Files() {
        }

        public Files(int pos, String fileName, String fileHash) {
            this.position = pos;
            this.fileName = fileName;
            this.fileHash = fileHash;
        }

        @Override
        public String toString() {
            return format("Files{fileHash='%s', fileName='%s', position=%d}", fileHash, fileName, position);
        }
    }

}
