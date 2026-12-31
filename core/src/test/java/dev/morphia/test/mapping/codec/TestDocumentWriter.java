package dev.morphia.test.mapping.codec;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.mongodb.client.MongoCollection;

import dev.morphia.Datastore;
import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.expressions.ArrayExpressions;
import dev.morphia.aggregation.expressions.ComparisonExpressions;
import dev.morphia.aggregation.stages.GeoNear;
import dev.morphia.aggregation.stages.GraphLookup;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.PrePersist;
import dev.morphia.mapping.codec.writer.DocumentState.MergingDocument;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.MorphiaQuery;
import dev.morphia.query.Query;
import dev.morphia.query.Sort;
import dev.morphia.query.ValidationException;
import dev.morphia.query.filters.Filter;
import dev.morphia.query.filters.Filters;
import dev.morphia.query.updates.UpdateOperators;
import dev.morphia.test.TestBase;
import dev.morphia.test.models.User;

import org.bson.BsonDocument;
import org.bson.BsonInt32;
import org.bson.BsonRegularExpression;
import org.bson.BsonWriter;
import org.bson.Document;
import org.bson.codecs.EncoderContext;
import org.bson.types.ObjectId;
import org.json.JSONException;
import org.skyscreamer.jsonassert.JSONAssert;
import org.testng.Assert;
import org.testng.annotations.Test;

import static dev.morphia.aggregation.codecs.ExpressionHelper.array;
import static dev.morphia.aggregation.codecs.ExpressionHelper.document;
import static dev.morphia.aggregation.expressions.Expressions.field;
import static dev.morphia.aggregation.expressions.Expressions.value;
import static dev.morphia.aggregation.expressions.Miscellaneous.sampleRate;
import static dev.morphia.query.filters.Filters.and;
import static dev.morphia.query.filters.Filters.elemMatch;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.exists;
import static dev.morphia.query.filters.Filters.expr;
import static dev.morphia.query.filters.Filters.gt;
import static dev.morphia.query.filters.Filters.lt;
import static dev.morphia.query.filters.Filters.nor;
import static dev.morphia.query.filters.Filters.or;
import static java.util.Arrays.asList;
import static java.util.List.of;
import static org.bson.Document.parse;
import static org.testng.Assert.assertEquals;

public class TestDocumentWriter extends TestBase {

    @Test
    public void testAnd() {
        Query<User> query = getDs().find(User.class).disableValidation();
        query.filter(Filters.gte("field1", 100));
        query.filter(Filters.lt("field1", 1000));

        query.filter(Filters.gte("field2", 200));
        query.filter(Filters.lt("field2", 2000));

        Document document = query.toDocument();
        assertEquals(((Map<?, ?>) document.get("field1")).size(), 2);
        assertEquals(((Map<?, ?>) document.get("field2")).size(), 2);
    }

    @Test
    public void testOr() {
        var query = getDs().find(User.class)
                .disableValidation();

        query.filter(or(eq("name", "A"), eq("name", "B")));
        query.filter(or(eq("name", "C"), eq("name", "D")));
        Document document = query.toDocument();
        document.remove("_t");
        Document expected = new Document("$and",
                of(
                        new MergingDocument("$or", of(new Document("name", "A"), new Document("name", "B"))),
                        new MergingDocument("$or", of(new Document("name", "C"), new Document("name", "D")))));
        assertDocumentEquals(document, expected);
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

        Assert.assertEquals(writer.getDocument(), new Document("stuff", asList("hello", 42))
                .append("next", "something simple"));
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

        Assert.assertEquals(writer.getDocument(), new Document("stuff", of(new Document("doc", 42))));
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
            Assert.assertEquals(expected, writer.getDocument());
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
                    document(writer, () -> {
                        writer.writeString("nested", "string");
                    });
                });
            });
        });
        Document top = new Document("top", of(of(1, 2, 3, new Document("nested", "string"))));
        Assert.assertEquals(top, writer.getDocument());
    }

    @Test
    public void nesting() throws JSONException {
        String expected = "{$group : {_id : {$dateToString: {format: \"%Y-%m-%d\", date: \"$date\"}}, totalSaleAmount: {$sum: "
                + "{$multiply: [ \"$price\", \"$quantity\" ]}}, averageQuantity: {$avg: \"$quantity\"},count: {$sum: 1}}}";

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
        String s = writer.getDocument().toJson();
        JSONAssert.assertEquals(expected, s, false);
    }

    @Test
    public void subdocuments() {
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        document(writer, () -> {
            writer.writeName("subdoc");
            document(writer, () -> writer.writeInt32("nested", 42));
        });

        Assert.assertEquals(writer.getDocument(), new Document("subdoc", new Document("nested", 42)));

    }

    @Test
    public void sameFieldValueAndOperator() {
        insertNumbers();
        assertQuery(parse("{n: {$eq: 4, $gt: 3}}"), 1, eq("n", 4), gt("n", 3));
        assertQuery(parse("{n: {$gt: 3, $eq: 4}}"), 1, gt("n", 3), eq("n", 4));
        assertQuery(parse("{n: {$eq: 5, $gt: 3}, $and: [{n: {$gt: 4}}]}"), 1, eq("n", 5), gt("n", 3), gt("n", 4));
    }

    @Test
    public void sameFieldDifferentOperators() {
        insertNumbers();
        assertQuery(parse("{n: {$gt: 3, $lt: 5}}"), 1, gt("n", 3), lt("n", 5));
    }

    @Test
    public void sameFieldSameOperator() {
        insertNumbers();
        assertQuery(parse("{n: {$gt: 4}, $and: [{n: {$gt: 3}}]}"), 1, gt("n", 4), gt("n", 3));
        assertQuery(parse("{n: {$gt: 2}, $and: [{n: {$gt: 3}}, {n: {$gt: 4}}]}"), 1, gt("n", 2), gt("n", 3), gt("n", 4));
    }

    @Test
    public void sameFieldValues() {
        insertNumbers();
        assertQuery(parse("{n: 4, $and: [{n: 5}]}"), 0, eq("n", 4), eq("n", 5));
        assertQuery(parse("{n: 4, $and: [{n: 5}, {n: 3}]}"), 0, eq("n", 4), eq("n", 5), eq("n", 3));
        assertQuery(parse("{n: 4}"), 1, eq("n", 4));
    }

    @Test
    public void sameFieldNull() {
        insertNumbers();
        assertQuery(parse("{name: {$eq: null, $exists: true}}"), 0, eq("name", null), exists("name"));
        assertQuery(parse("{name: null, $and: [{name: 'A'}]}"), 0, eq("name", null), eq("name", "A"));
    }

    @Test
    public void sameFieldRegexIsNotFolded() {
        // {name: /A/} matches the pattern while {$eq: /A/} only matches a stored regex, so it can't fold into an operator document
        assertEquals(query(eq("name", Pattern.compile("A")), exists("name")),
                new Document("name", new BsonRegularExpression("A")).append("$and", of(parse("{name: {$exists: true}}"))));
    }

    @Test
    public void sameFieldWithExistingAnd() {
        insertNumbers();
        assertQuery(parse("{$and: [{n: 4}, {n: {$gt: 3}}, {n: 5}], n: 4}"), 0, and(eq("n", 4), gt("n", 3)), eq("n", 4), eq("n", 5));
        assertQuery(parse("{$and: [{n: 4}, {n: {$gt: 3}}]}"), 1, and(eq("n", 4), gt("n", 3)));
    }

    @Test
    public void sameFieldInElemMatch() {
        users().insertMany(of(parse("{arr: [{a: 1}]}"), parse("{arr: [{a: 2}]}"), parse("{arr: [{a: 6}]}")));
        assertQuery(parse("{arr: {$elemMatch: {a: 1, $and: [{a: 2}]}}}"), 0, elemMatch("arr", eq("a", 1), eq("a", 2)));
        assertQuery(parse("{arr: {$elemMatch: {a: {$eq: 1, $lt: 5}}}}"), 1, elemMatch("arr", eq("a", 1), lt("a", 5)));
        assertQuery(parse("{arr: {$elemMatch: {a: {$lt: 5, $eq: 6}}}}"), 0, elemMatch("arr", lt("a", 5), eq("a", 6)));
    }

    @Test
    public void repeatedDocumentOperators() {
        insertNumbers();
        assertQuery(parse("{$nor: [{n: 4}], $and: [{$nor: [{n: 5}]}]}"), 1, nor(eq("n", 4)), nor(eq("n", 5)));
        assertQuery(parse("{$expr: {$gt: ['$n', 3]}, $and: [{$expr: {$lt: ['$n', 5]}}]}"), 1,
                expr(ComparisonExpressions.gt(field("n"), value(3))), expr(ComparisonExpressions.lt(field("n"), value(5))));
    }

    @Test
    public void repeatedIdOrDiscriminator() {
        // the first clause stays at the top level, so the discriminator is left out, as when the filter isn't repeated
        getMapper().map(Shape.class, Circle.class);
        Assert.assertTrue(getDs().find(Shape.class).disableValidation().filter(eq("n", 1)).toDocument().containsKey("_t"));
        assertEquals(getDs().find(Shape.class).filter(eq("_id", 1), eq("_id", 2)).toDocument(), parse("{_id: 1, $and: [{_id: 2}]}"));
        assertEquals(getDs().find(Shape.class).disableValidation().filter(eq("_t", "Circle"), eq("_t", "Circle")).toDocument(),
                parse("{_t: 'Circle', $and: [{_t: 'Circle'}]}"));
    }

    @Test
    public void sameFieldInSeed() {
        insertNumbers();
        Document seed = parse("{n: 4, $and: [{n: {$lt: 5}}]}");
        Document original = new Document(seed);
        Document query = getDs().find(User.class, seed).disableValidation().filter(gt("n", 3), lt("n", 9)).toDocument();
        query.remove("_t");
        assertEquals(query, parse("{n: {$eq: 4, $gt: 3, $lt: 9}, $and: [{n: {$lt: 5}}]}"));
        assertEquals(users().countDocuments(query), 1);
        assertEquals(seed, original);
    }

    @Test
    public void prePersistKeyTheEntityMaps() {
        // an entity's write keeps replacing what a PrePersist callback put under the same key, as it isn't a query
        getMapper().map(Callback.class);
        getDs().save(new Callback());
        Document stored = getDs().getCollection(Callback.class).withDocumentClass(Document.class).find().first();
        assertEquals(stored.get("value"), "entity");
        assertEquals(stored.get("extra"), 1);
        assertEquals(getDs().find(Callback.class).first().value, "entity");
    }

    @Test
    public void repeatedSampleRate() {
        insertNumbers();
        Aggregation<Document> aggregation = getDs().aggregate(collection()).match(sampleRate(0.0), sampleRate(1.0));
        assertEquals(((AggregationImpl<Document>) aggregation).pipeline().get(0),
                parse("{$match: {$sampleRate: 0.0, $and: [{$sampleRate: 1.0}]}}"));
        assertEquals(aggregation.execute(Document.class).toList().size(), 0);
    }

    @Test
    public void sameFieldInMatch() {
        insertNumbers();
        Aggregation<Document> aggregation = getDs().aggregate(collection()).match(eq("n", 4), gt("n", 3));
        assertEquals(((AggregationImpl<Document>) aggregation).pipeline().get(0), parse("{$match: {n: {$eq: 4, $gt: 3}}}"));
        assertEquals(aggregation.execute(Document.class).toList().size(), 1);

        users().insertMany(of(parse("{arr: [{a: 1}]}"), parse("{arr: [{a: 2}]}")));
        aggregation = getDs().aggregate(collection()).match(elemMatch("arr", eq("a", 1), lt("a", 5)));
        assertEquals(((AggregationImpl<Document>) aggregation).pipeline().get(0),
                parse("{$match: {arr: {$elemMatch: {a: {$eq: 1, $lt: 5}}}}}"));
        assertEquals(aggregation.execute(Document.class).toList().size(), 1);
    }

    @Test
    public void sameFieldInGeoNearQuery() {
        users().insertMany(of(3, 4, 5).stream()
                .map(n -> new Document("n", n).append("loc", parse("{type: 'Point', coordinates: [0, 0]}")))
                .collect(Collectors.toList()));
        users().createIndex(new Document("loc", "2dsphere"));
        Aggregation<Document> aggregation = getDs().aggregate(collection())
                .geoNear(GeoNear.geoNear(new double[] { 0, 0 }).distanceField("d").spherical(true).query(eq("n", 4), gt("n", 3)));
        assertEquals(((AggregationImpl<Document>) aggregation).pipeline().get(0).get("$geoNear", Document.class).get("query"),
                parse("{n: {$eq: 4, $gt: 3}}"));
        assertEquals(aggregation.execute(Document.class).toList().size(), 1);
    }

    @Test
    public void sameFieldInGraphLookupRestriction() {
        insertNumbers();
        Aggregation<Document> aggregation = getDs().aggregate(collection())
                .graphLookup(GraphLookup.graphLookup(collection()).startWith(field("n")).connectFromField("n").connectToField("n")
                        .maxDepth(0).as("found").restrict(eq("n", 4), gt("n", 3)));
        assertEquals(((AggregationImpl<Document>) aggregation).pipeline().get(0)
                .get("$graphLookup", Document.class).get("restrictSearchWithMatch"), parse("{n: {$eq: 4, $gt: 3}}"));
        // only n = 4 finds itself; with just {n: {$gt: 3}}, n = 5 would too
        assertEquals(aggregation.execute(Document.class).toList().stream()
                .mapToInt(d -> d.getList("found", Document.class).size()).sum(), 1);
    }

    @Test
    public void sameFieldInPull() {
        users().insertOne(parse("{arr: [{b: [{c: 1}]}, {b: [{c: 2}]}, {b: [{c: 6}]}]}"));
        Document update = getDs().find(User.class).disableValidation()
                .update(UpdateOperators.pull("arr", elemMatch("b", eq("c", 1), lt("c", 5))))
                .toDocument();
        assertEquals(update, parse("{$pull: {arr: {b: {$elemMatch: {c: {$eq: 1, $lt: 5}}}}}}"));
        users().updateOne(new Document(), update);
        assertEquals(users().find().projection(new Document("_id", 0)).first(), parse("{arr: [{b: [{c: 2}]}, {b: [{c: 6}]}]}"));
    }

    @Test
    public void seedEdgeCases() {
        // a seed's $and in a Set keeps its clauses
        Document query = getDs().find(User.class, new Document("$and", Set.of(new Document("tenant", 7))).append("n", 4))
                .disableValidation().filter(eq("n", 5)).toDocument();
        assertEquals(query, parse("{$and: [{tenant: 7}, {n: 5}], n: 4}"));

        // a DBRef is a value, not operators
        Document ref = new Document("$ref", "coll").append("$id", 1);
        query = getDs().find(User.class, new Document("ref", ref)).disableValidation().filter(exists("ref")).toDocument();
        assertEquals(query, new Document("ref", new Document("$eq", ref).append("$exists", true)));
    }

    @Test
    public void expressionsInAQueryKeepTheLastValue() {
        Document query = getDs().find(User.class).disableValidation()
                .filter(expr(ComparisonExpressions.eq(ArrayExpressions.sortArray(field("arr"), Sort.ascending("a"), Sort.descending("a")),
                        value(1))))
                .toDocument();
        assertEquals(((Document) ((List<?>) query.get("$expr", Document.class).get("$eq")).get(0)).toJson(),
                parse("{$sortArray: {input: '$arr', sortBy: {a: -1}}}").toJson());
    }

    @Test
    public void logicalOperatorsInSeed() {
        insertNumbers();
        users().insertOne(new Document("n", 6).append("tenant", 7));
        Document query = getDs().find(User.class, new Document("$and", Set.of(new Document("tenant", 7))))
                .disableValidation().filter(gt("n", 1), gt("n", 2)).toDocument();
        assertEquals(query.toJson(), parse("{n: {$gt: 1}, $and: [{$and: [{tenant: 7}]}, {$and: [{n: {$gt: 2}}]}]}").toJson());
        assertEquals(users().countDocuments(query), 1);

        // clauses that can't be combined throw rather than replace each other
        Assert.assertThrows(ValidationException.class, () -> getDs().find(User.class, new Document("$and", "tenant"))
                .disableValidation().filter(gt("n", 1), gt("n", 2)).toDocument());
    }

    @Test
    public void literalSubdocuments() {
        Document a = new Document("a", 1);
        Document b = new Document("b", 2);
        users().insertMany(of(new Document("_id", a), new Document("_id", b)));
        assertQuery(new Document("_id", new Document("$eq", a)).append("$and", of(new Document("_id", new Document("$eq", b)))), 0,
                eq("_id", a), eq("_id", b));

        Document query = getDs().find(User.class, new Document("_id", a)).disableValidation().filter(eq("_id", b)).toDocument();
        query.remove("_t");
        assertEquals(query, new Document("_id", a).append("$and", of(new Document("_id", new Document("$eq", b)))));
        assertEquals(users().countDocuments(query), 0);

        // a filter that writes a literal document, as a custom one can, makes two exact matches with a different one
        query = getDs().find(User.class, new Document("_id", a)).disableValidation().filter(literal("_id", b)).toDocument();
        query.remove("_t");
        assertEquals(query, new Document("_id", a).append("$and", of(new Document("_id", b))));
        assertEquals(users().countDocuments(query), 0);

        // the same fields in another order are a different document to the server, so both stay
        Document ab = new Document("a", 1).append("b", 2);
        Document ba = new Document("b", 2).append("a", 1);
        users().insertOne(new Document("_id", ab));
        query = getDs().find(User.class, new Document("_id", ab)).disableValidation().filter(literal("_id", ba)).toDocument();
        query.remove("_t");
        assertEquals(query.toJson(), new Document("_id", ab).append("$and", of(new Document("_id", ba))).toJson());
        assertEquals(users().countDocuments(query), 0);
    }

    @Test
    public void valuesInAQueryKeepTheLastValue() {
        // a literal document under an operator is a value, not filters: a repeated name in it keeps its last value
        Filter repeated = new Filter("$ne", "payload", null) {
            @Override
            public void encode(Datastore datastore, BsonWriter writer, EncoderContext context) {
                writer.writeStartDocument("payload");
                writer.writeStartDocument("$ne");
                writer.writeInt32("a", 1);
                writer.writeInt32("a", 2);
                writer.writeEndDocument();
                writer.writeEndDocument();
            }
        };
        assertEquals(query(repeated), parse("{payload: {$ne: {a: 2}}}"));
    }

    private static Filter literal(String field, Document value) {
        return new Filter("$eq", field, value) {
            @Override
            public void encode(Datastore datastore, BsonWriter writer, EncoderContext context) {
                writer.writeName(field);
                datastore.getCodecRegistry().get(Document.class).encode(writer, value, context);
            }
        };
    }

    @Test
    public void repeatedNameOutsideAQuery() {
        // only a query combines repeats: elsewhere, such as a sort on one field twice, the last one still wins
        DocumentWriter writer = new DocumentWriter(getMapper().getConfig());
        document(writer, () -> document(writer, "$sort", () -> {
            writer.writeInt32("name", 1);
            writer.writeInt32("name", -1);
        }));
        assertEquals(writer.getDocument(), parse("{$sort: {name: -1}}"));
    }

    @Test
    public void sameFieldInMapSeed() {
        insertNumbers();
        for (Document seed : of(new Document("n", Map.of("$gt", 3)), new Document("n", new BsonDocument("$gt", new BsonInt32(3))))) {
            Document query = getDs().find(User.class, seed).disableValidation().filter(lt("n", 5)).toDocument();
            query.remove("_t");
            assertEquals(users().countDocuments(query), 1, query.toJson());
            assertEquals(((Document) query.get("n")).keySet(), Set.of("$gt", "$lt"));
        }
    }

    private String collection() {
        return getMapper().getEntityModel(User.class).getCollectionName();
    }

    private MongoCollection<Document> users() {
        return getDatabase().getCollection(collection());
    }

    private void insertNumbers() {
        users().insertMany(of(new Document("n", 3), new Document("n", 4), new Document("n", 5)));
    }

    private void assertQuery(Document expected, long count, Filter... filters) {
        Document query = query(filters);
        assertEquals(query, expected);
        assertEquals(users().countDocuments(query), count, expected.toJson());
    }

    private Document query(Filter... filters) {
        MorphiaQuery<User> query = (MorphiaQuery<User>) getDs().find(User.class).disableValidation();
        query.filter(filters);
        Document document = query.toDocument();
        document.remove("_t");
        return document;
    }

    @Entity
    private static class Callback {
        @Id
        private ObjectId id;
        private String value = "entity";

        @PrePersist
        void prePersist(Document document) {
            document.put("value", "callback");
            document.put("extra", 1);
        }
    }

    @Entity("shapes")
    private static class Shape {
        @Id
        private ObjectId id;
    }

    @Entity("shapes")
    private static class Circle extends Shape {
    }
}
