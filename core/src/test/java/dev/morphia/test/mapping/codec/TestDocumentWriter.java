package dev.morphia.test.mapping.codec;

import java.util.Date;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

import com.mongodb.lang.Nullable;

import dev.morphia.aggregation.stages.Facet;
import dev.morphia.aggregation.stages.Lookup;
import dev.morphia.aggregation.stages.Match;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.MorphiaQuery;
import dev.morphia.query.Operations;
import dev.morphia.query.ValidationException;
import dev.morphia.query.filters.Filter;
import dev.morphia.query.filters.Filters;
import dev.morphia.query.updates.UpdateOperator;
import dev.morphia.test.TestBase;
import dev.morphia.test.models.User;

import org.bson.BsonRegularExpression;
import org.bson.Document;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.Miscellaneous.sampleRate;
import static dev.morphia.aggregation.stages.GeoNear.geoNear;
import static dev.morphia.aggregation.stages.GraphLookup.graphLookup;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.VectorSearch.vectorSearch;
import static dev.morphia.mapping.codec.CodecHelper.array;
import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.query.filters.Filters.*;
import static dev.morphia.query.updates.UpdateOperators.pull;
import static java.util.Arrays.asList;
import static java.util.List.of;
import static org.bson.Document.parse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("CodeBlock2Expr")
public class TestDocumentWriter extends TestBase {

    @Test
    public void testAnd() {
        MorphiaQuery<User> query = (MorphiaQuery<User>) getDs().find(User.class).disableValidation();
        query.filter(Filters.gte("field1", 100));
        query.filter(Filters.lt("field1", 1000));

        query.filter(Filters.gte("field2", 200));
        query.filter(Filters.lt("field2", 2000));

        Document document = query.toDocument();
        Assertions.assertEquals(2, ((Map<?, ?>) document.get("field1")).size());
        Assertions.assertEquals(2, ((Map<?, ?>) document.get("field2")).size());
    }

    @Test
    public void testOr() {
        MorphiaQuery query = (MorphiaQuery) getDs().find(User.class)
                .disableValidation();

        query.filter(or(eq("name", "A"), eq("name", "B")));
        query.filter(or(eq("name", "C"), eq("name", "D")));
        Document document = query.toDocument();
        document.remove("_t");
        Document expected = new Document("$and",
                of(
                        new Document("$or", of(new Document("name", "A"), new Document("name", "B"))),
                        new Document("$or", of(new Document("name", "C"), new Document("name", "D")))));
        assertDocumentEquals(document, expected);
    }

    @Test
    public void queryDatesKeepTheirInstant() {
        // a local time would be ambiguous in the hour a clock is set back
        Date date = new Date(1793514600000L);
        MorphiaQuery<User> query = (MorphiaQuery<User>) getDs().find(User.class).disableValidation();
        query.filter(gt("when", date), lt("when", date));

        assertEquals(new Document("$gt", date).append("$lt", date), query.toDocument().get("when"));
    }

    @Test
    public void seededQuery() {
        Document seed = new Document("field1", new Document("$gt", 1))
                .append("$or", of(new Document("name", "A"), new Document("name", "B")));
        Document original = new Document(seed);
        MorphiaQuery<User> query = (MorphiaQuery<User>) getDs().find(User.class, seed).disableValidation();
        query.filter(lt("field1", 5));
        query.filter(or(eq("name", "C"), eq("name", "D")));

        Document expected = new Document("field1", new Document("$gt", 1).append("$lt", 5))
                .append("$and", of(
                        new Document("$or", of(new Document("name", "A"), new Document("name", "B"))),
                        new Document("$or", of(new Document("name", "C"), new Document("name", "D")))));
        for (int i = 0; i < 2; i++) {
            Document document = query.toDocument();
            document.remove("_t");
            assertEquals(expected, document);
        }
        assertEquals(original, seed);
    }

    private Document query(Filter... filters) {
        return query(null, filters);
    }

    private Document query(@Nullable Document seed, Filter... filters) {
        MorphiaQuery<User> query = (MorphiaQuery<User>) (seed != null ? getDs().find(User.class, seed) : getDs().find(User.class))
                .disableValidation();
        query.filter(filters);
        Document document = query.toDocument();
        document.remove("_t");
        return document;
    }

    @Test
    public void sameFieldValues() {
        assertEquals(parse("{$and: [{tags: 'red'}, {tags: 'blue'}]}"), query(eq("tags", "red"), eq("tags", "blue")));
    }

    @Test
    public void sameFieldThreeValues() {
        assertEquals(parse("{$and: [{tags: 'red'}, {tags: 'blue'}, {tags: 'green'}]}"),
                query(eq("tags", "red"), eq("tags", "blue"), eq("tags", "green")));
    }

    @Test
    public void sameFieldSameOperator() {
        assertEquals(parse("{$and: [{age: {$gt: 100}}, {age: {$gt: 50}}]}"), query(gt("age", 100), gt("age", 50)));
    }

    @Test
    public void sameFieldValueAndOperator() {
        assertEquals(parse("{age: {$eq: 5, $gt: 3}}"), query(eq("age", 5), gt("age", 3)));
        assertEquals(parse("{age: {$gt: 3, $eq: 5}}"), query(gt("age", 3), eq("age", 5)));
        assertEquals(parse("{$and: [{age: {$eq: 5, $gt: 3}}, {age: {$gt: 4}}]}"), query(eq("age", 5), gt("age", 3), gt("age", 4)));
    }

    @Test
    public void sameFieldDifferentOperators() {
        assertEquals(parse("{age: {$gt: 3, $lt: 10}}"), query(gt("age", 3), lt("age", 10)));
    }

    @Test
    public void sameFieldLiteralSubdocuments() {
        assertEquals(parse("{$and: [{addr: {$eq: {a: 1}}}, {addr: {$eq: {b: 2}}}]}"),
                query(eq("addr", new Document("a", 1)), eq("addr", new Document("b", 2))));
    }

    @Test
    public void sameFieldNull() {
        assertEquals(parse("{name: {$eq: null, $exists: true}}"), query(eq("name", null), exists("name")));
        assertEquals(parse("{$and: [{name: null}, {name: 'A'}]}"), query(eq("name", null), eq("name", "A")));
    }

    @Test
    public void sameFieldRegexIsNotFolded() {
        // {name: /A/} matches the pattern while {$eq: /A/} only matches a stored regex, so it can't fold into an operator document
        assertEquals(new Document("$and", of(new Document("name", new BsonRegularExpression("A")), parse("{name: {$exists: true}}"))),
                query(eq("name", Pattern.compile("A")), exists("name")));
    }

    @Test
    public void sameFieldWithExistingAnd() {
        assertEquals(parse("{$and: [{a: 1}, {b: 2}, {tags: 'red'}, {tags: 'blue'}]}"),
                query(and(eq("a", 1), eq("b", 2)), eq("tags", "red"), eq("tags", "blue")));
        assertEquals(parse("{$and: [{tags: 'red'}, {tags: 'blue'}, {a: 1}, {b: 2}]}"),
                query(eq("tags", "red"), eq("tags", "blue"), and(eq("a", 1), eq("b", 2))));
    }

    @Test
    public void sameFieldInElemMatch() {
        assertEquals(parse("{arr: {$elemMatch: {$and: [{a: 1}, {a: 2}]}}}"), query(elemMatch("arr", eq("a", 1), eq("a", 2))));
        assertEquals(parse("{arr: {$elemMatch: {a: {$eq: 1, $lt: 5}}}}"), query(elemMatch("arr", eq("a", 1), lt("a", 5))));
    }

    @Test
    public void repeatedOperatorInScalarElemMatch() {
        for (Filter filter : of(elemMatch("scores", gt(1), gt(2)), elemMatch("scores", gt(1), gt(2)).not())) {
            ValidationException e = Assertions.assertThrows(ValidationException.class, () -> query(filter));
            Assertions.assertTrue(e.getMessage().contains("'scores'") && e.getMessage().contains("$gt"), e.getMessage());
        }

        // logical operators can repeat: they move to an $and inside the $elemMatch
        assertEquals(parse("{arr: {$elemMatch: {$and: [{$or: [{a: 1}, {a: 2}]}, {$or: [{b: 1}, {b: 2}]}]}}}"),
                query(elemMatch("arr", or(eq("a", 1), eq("a", 2)), or(eq("b", 1), eq("b", 2)))));
    }

    @Test
    public void scalarElemMatchRuns() {
        getDatabase().getCollection(getMapper().getEntityModel(User.class).collectionName())
                .insertMany(of(parse("{scores: [0, 7]}"), parse("{scores: [0, 3]}")));
        Filter filter = elemMatch("scores", gt(1), lt(5));
        assertEquals(parse("{scores: {$elemMatch: {$gt: 1, $lt: 5}}}"), query(filter));
        assertEquals(1, getDs().find(User.class).disableValidation().filter(filter).count());
    }

    @Test
    public void sameFieldNestedPath() {
        assertEquals(parse("{arr: {$elemMatch: {b: {$elemMatch: {$and: [{c: 1}, {c: 2}]}}}}}"),
                query(elemMatch("arr", elemMatch("b", eq("c", 1), eq("c", 2)))));
        assertEquals(parse("{$and: [{'addr.city': 'A'}, {'addr.city': 'B'}]}"), query(eq("addr.city", "A"), eq("addr.city", "B")));
    }

    @Test
    public void sameFieldSeeded() {
        Document seed = parse("{tags: 'red', age: 5}");
        Document original = new Document(seed);
        assertEquals(parse("{$and: [{tags: 'red'}, {tags: 'blue'}], age: {$eq: 5, $gt: 3}}"),
                query(seed, eq("tags", "blue"), gt("age", 3)));
        assertEquals(original, seed);
    }

    private Document stage(Stage stage) {
        return DocumentWriter.encode(stage, getMapper(), getDs().getCodecRegistry());
    }

    private Document pullDocument(UpdateOperator pull) {
        return new Operations(getDs(), null, of(pull), false).toDocument(getDs());
    }

    @Test
    public void sameFieldInMatch() {
        assertEquals(parse("{$match: {$and: [{tags: 'red'}, {tags: 'blue'}, {age: {$gt: 100}}, {age: {$gt: 50}}]}}"),
                stage(match(eq("tags", "red"), eq("tags", "blue"), gt("age", 100), gt("age", 50))));
        assertEquals(parse("{$match: {age: {$eq: 5, $gt: 3}, size: {$gt: 1, $lt: 9}}}"),
                stage(match(eq("age", 5), gt("age", 3), gt("size", 1), lt("size", 9))));
        assertEquals(parse("{$match: {arr: {$elemMatch: {$and: [{a: 1}, {a: 2}]}}}}"),
                stage(match(elemMatch("arr", eq("a", 1), eq("a", 2)))));
        assertThrows(ValidationException.class, () -> stage(match(elemMatch("scores", gt(1), gt(2)))));
    }

    @Test
    public void sameFieldInStageFilters() {
        Map<String, Function<Filter[], Stage>> stages = Map.of(
                "$geoNear.query", filters -> geoNear(new double[] { 1, 2 }).distanceField("distance").query(filters),
                "$graphLookup.restrictSearchWithMatch", filters -> graphLookup("items").restrict(filters),
                "$vectorSearch.filter", filters -> vectorSearch("index", "path", 1).filter(filters),
                "$vectorSearch.parentFilter", filters -> vectorSearch("index", "path", 1).parentFilter(filters));
        stages.forEach((path, stage) -> {
            assertStageFilter(path, "{$and: [{tags: 'red'}, {tags: 'blue'}]}", stage, eq("tags", "red"), eq("tags", "blue"));
            assertStageFilter(path, "{$and: [{age: {$gt: 100}}, {age: {$gt: 50}}]}", stage, gt("age", 100), gt("age", 50));
            assertStageFilter(path, "{age: {$eq: 5, $gt: 3}}", stage, eq("age", 5), gt("age", 3));
            // not a condition on array elements, so a repeated operator with no field can move to $and
            assertStageFilter(path, "{$and: [{$sampleRate: 0.5}, {$sampleRate: 0.1}]}", stage, sampleRate(0.5), sampleRate(0.1));
        });
    }

    private void assertStageFilter(String path, String expected, Function<Filter[], Stage> stage, Filter... filters) {
        assertEquals(parse(expected), stage(stage.apply(filters)).getEmbedded(asList(path.split("\\.")), Document.class), path);
    }

    @Test
    public void sameFieldInSubPipelineMatch() {
        Match match = match(eq("tags", "red"), eq("tags", "blue"));
        assertEquals(parse("{$facet: {both: [{$match: {$and: [{tags: 'red'}, {tags: 'blue'}]}}]}}"),
                stage(Facet.facet().field("both", match)));
        assertEquals(parse("{$lookup: {from: 'items', as: 'found', pipeline: [{$match: {$and: [{tags: 'red'}, {tags: 'blue'}]}}]}}"),
                stage(Lookup.lookup("items").as("found").pipeline(match)));
    }

    @Test
    public void sameFieldInPull() {
        assertEquals(parse("{$pull: {results: {$and: [{score: {$gt: 1}}, {score: {$gt: 5}}], item: {$eq: 'A', $exists: true}}}}"),
                pullDocument(pull("results", gt("score", 1), gt("score", 5), eq("item", "A"), exists("item"))));
        assertEquals(parse("{$pull: {results: {$elemMatch: {$and: [{a: 1}, {a: 2}]}}}}"),
                pullDocument(pull("results", elemMatch(eq("a", 1), eq("a", 2)))));
        assertEquals(parse("{$pull: {results: {arr: {$elemMatch: {$and: [{a: 1}, {a: 2}]}}}}}"),
                pullDocument(pull("results", elemMatch("arr", eq("a", 1), eq("a", 2)))));
    }

    @Test
    public void literalDocumentInPull() {
        assertEquals(parse("{$pullAll: {tags: [{$ne: null}]}}"), pullDocument(pull("tags", new Document("$ne", null))));
        assertEquals(parse("{$pullAll: {tags: [{a: 1}]}}"), pullDocument(pull("tags", Map.of("a", 1))));
        assertEquals(parse("{$pull: {tags: 5}}"), pullDocument(pull("tags", 5)));
        assertEquals(parse("{$pull: {tags: [1, 2]}}"), pullDocument(pull("tags", of(1, 2))));
        assertEquals(parse("{$pull: {tags: {$gt: 1}}}"), pullDocument(pull("tags", gt(1))));
    }

    @Test
    public void repeatedOperatorInScalarPull() {
        assertEquals(parse("{$pull: {scores: {$gt: 1, $lt: 5}}}"), pullDocument(pull("scores", gt(1), lt(5))));

        ValidationException e = assertThrows(ValidationException.class, () -> pullDocument(pull("scores", gt(1), gt(2))));
        assertTrue(e.getMessage().startsWith("The $pull on 'scores' repeats $gt."), e.getMessage());

        e = assertThrows(ValidationException.class, () -> pullDocument(pull("scores", elemMatch(gt(1), gt(2)))));
        assertTrue(e.getMessage().startsWith("The $elemMatch on 'scores' repeats $gt."), e.getMessage());
    }

    @Test
    public void fieldlessElemMatchInPull() {
        assertEquals(parse("{$pull: {grid: {$elemMatch: {$gt: 1}}}}"), pullDocument(pull("grid", elemMatch(gt(1)))));
        assertEquals(parse("{$pull: {grid: {$elemMatch: {$gt: 4}, $gt: 3}}}"), pullDocument(pull("grid", elemMatch(gt(4)), gt(3))));
        assertEquals(parse("{$pull: {grid: {$gt: 3, $elemMatch: {$gt: 4}}}}"), pullDocument(pull("grid", gt(3), elemMatch(gt(4)))));
        assertEquals(parse("{$pull: {grid: {$elemMatch: {$gt: 4}, $not: {$elemMatch: {$gt: 9}}}}}"),
                pullDocument(pull("grid", elemMatch(gt(4)), elemMatch(gt(9)).not())));

        ValidationException e = assertThrows(ValidationException.class,
                () -> pullDocument(pull("grid", elemMatch(gt(1)), elemMatch(lt(9)))));
        assertTrue(e.getMessage().startsWith("The $pull on 'grid' repeats $elemMatch."), e.getMessage());
    }

    @Test
    public void fieldlessElemMatchInFilters() {
        assertEquals(parse("{grid: {$elemMatch: {$elemMatch: {$gt: 4}, $gt: 3}}}"), query(elemMatch("grid", elemMatch(gt(4)), gt(3))));
        assertEquals(parse("{grid: {$elemMatch: {$not: {$elemMatch: {$gt: 4}}}}}"), query(elemMatch("grid", elemMatch(gt(4)).not())));
        assertEquals(parse("{$match: {grid: {$elemMatch: {$elemMatch: {$gt: 4}}}}}"),
                stage(match(elemMatch("grid", elemMatch(gt(4))))));
        ValidationException e = assertThrows(ValidationException.class,
                () -> query(elemMatch("grid", elemMatch(gt(1)), elemMatch(lt(9)))));
        assertTrue(e.getMessage().startsWith("The $elemMatch on 'grid' repeats $elemMatch."), e.getMessage());

        // as a value, it's a document of its own
        assertEquals(parse("{grid: {$all: [{$elemMatch: {$elemMatch: {$gt: 4}}}, {$elemMatch: {$lt: 9}}]}}"),
                query(all("grid", of(elemMatch(elemMatch(gt(4))), elemMatch(lt(9))))));
        assertEquals(parse("{grid: {$all: [{$not: {$elemMatch: {$gt: 4}}}]}}"), query(all("grid", of(elemMatch(gt(4)).not()))));
        assertEquals(parse("{grid: {$elemMatch: {$gt: 4}}}"), query(eq("grid", elemMatch(gt(4)))));

        // without a field anywhere the server rejects it by name, as it does any other bare operator
        assertEquals(parse("{$elemMatch: {$gt: 4}}"), query(elemMatch(gt(4))));
        assertEquals(parse("{$match: {$elemMatch: {$gt: 4}}}"), stage(match(elemMatch(gt(4)))));
        assertEquals(parse("{$or: [{$elemMatch: {$gt: 4}}]}"), query(or(elemMatch(gt(4)))));
    }

    @Test
    public void nonQueryWritersMergeAsBefore() {
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        document(writer, () -> {
            writer.writeString("tags", "red");
            writer.writeString("tags", "blue");
            document(writer, "age", () -> writer.writeInt32("$gt", 100));
            document(writer, "age", () -> writer.writeInt32("$gt", 50));
            document(writer, "addr", () -> writer.writeInt32("a", 1));
            document(writer, "addr", () -> writer.writeInt32("b", 2));
            document(writer, "$set", () -> writer.writeInt32("x", 1));
        });
        assertEquals(parse("{tags: 'blue', age: {$and: [{$gt: 100}, {$gt: 50}]}, addr: {a: 1, b: 2}, $set: {x: 1}}"),
                writer.getDocument());
    }

    @Test
    public void deepMerge() {
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        document(writer, () -> {
            document(writer, "a", () -> {
                document(writer, "b", () -> writer.writeInt32("x", 1));
            });
            document(writer, "a", () -> {
                document(writer, "b", () -> writer.writeInt32("y", 2));
            });
        });

        assertEquals(new Document("a", new Document("b", new Document("x", 1).append("y", 2))), writer.getDocument());
    }

    @Test
    public void plainDocumentEquality() {
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        document(writer, () -> {
            document(writer, "subdoc", () -> writer.writeInt32("nested", 42));
        });

        Document expected = new Document("subdoc", new Document("nested", 42));
        assertEquals(expected, writer.getDocument());
        assertEquals(writer.getDocument(), expected);
    }

    @Test
    public void arrays() {
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());

        document(writer, () -> {
            array(writer, "stuff", () -> {
                writer.writeString("hello");
                writer.writeInt32(42);
            });
            writer.writeName("next");
            writer.writeString("something simple");
        });

        assertDocumentEquals(new Document("stuff", asList("hello", 42)).append("next", "something simple"), writer.getDocument());
    }

    @Test
    public void arraysWithDocs() {
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());

        document(writer, () -> {
            array(writer, "stuff", () -> {
                document(writer, () -> {
                    writer.writeInt32("doc", 42);
                });
            });
        });

        assertDocumentEquals(new Document("stuff", of(new Document("doc", 42))), writer.getDocument());
    }

    @Test
    public void basic() {
        for (int i = 0; i < 3; i++) {
            DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
            Document expected = new Document();

            int finalI = i;
            document(writer, () -> {
                for (int j = 0; j < finalI; j++) {
                    writer.writeInt32("entry " + j, j);
                    expected.put("entry " + j, j);
                }
            });
            assertDocumentEquals(expected, writer.getDocument());
        }
    }

    @Test
    public void nestedArrays() {
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());

        document(writer, () -> {
            array(writer, "top", () -> {
                array(writer, () -> {
                    writer.writeInt32(1);
                    writer.writeInt32(2);
                    writer.writeInt32(3);
                    document(writer, () -> writer.writeString("nested", "string"));
                });
            });
        });
        Document top = new Document("top", of(of(1, 2, 3, new Document("nested", "string"))));
        assertDocumentEquals(writer.getDocument(), top);
    }

    @Test
    public void nesting() {
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        document(writer, () -> {
            document(writer, "$group", () -> {

                document(writer, "_id", () -> {
                    document(writer, "$dateToString", () -> {
                        writer.writeString("format", "%Y-%m-%d");
                        writer.writeString("date", "$date");
                    });
                });

                document(writer, "totalSaleAmount", () -> {
                    document(writer, "$sum", () -> {
                        array(writer, "$multiply", () -> {
                            writer.writeString("$price");
                            writer.writeString("$quantity");
                        });
                    });
                });

                document(writer, "averageQuantity", () -> writer.writeString("$avg", "$quantity"));

                document(writer, "count", () -> {
                    writer.writeInt32("$sum", 1);
                });

            });
        });
        assertDocumentEquals(parse("{$group : {_id : {$dateToString: {format: \"%Y-%m-%d\", date: \"$date\"}}, totalSaleAmount: {$sum: "
                + "{$multiply: [ \"$price\", \"$quantity\" ]}}, averageQuantity: {$avg: \"$quantity\"},count: {$sum: 1}}}"),
                writer.getDocument(), false);
    }

    @Test
    public void subdocuments() {
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        document(writer, () -> {
            writer.writeName("subdoc");
            document(writer, () -> writer.writeInt32("nested", 42));
        });

        assertDocumentEquals(new Document("subdoc", new Document("nested", 42)), writer.getDocument());

    }
}
