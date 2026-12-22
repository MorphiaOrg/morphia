package dev.morphia.test.query;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.mongodb.client.model.InsertManyOptions;
import com.mongodb.client.model.geojson.Point;
import com.mongodb.client.model.geojson.Position;
import com.mongodb.client.result.InsertManyResult;

import dev.morphia.aggregation.expressions.ComparisonExpressions;
import dev.morphia.aggregation.stages.Count;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.query.FindOptions;
import dev.morphia.query.MorphiaQuery;
import dev.morphia.query.filters.Filter;
import dev.morphia.test.TemplatedTestBase;
import dev.morphia.test.models.Budget;
import dev.morphia.test.models.User;

import org.bson.Document;
import org.bson.RawBsonDocument;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.Miscellaneous.rand;
import static dev.morphia.aggregation.expressions.Miscellaneous.sampleRate;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.query.filters.Filters.and;
import static dev.morphia.query.filters.Filters.box;
import static dev.morphia.query.filters.Filters.center;
import static dev.morphia.query.filters.Filters.centerSphere;
import static dev.morphia.query.filters.Filters.elemMatch;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.exists;
import static dev.morphia.query.filters.Filters.expr;
import static dev.morphia.query.filters.Filters.gt;
import static dev.morphia.query.filters.Filters.jsonSchema;
import static dev.morphia.query.filters.Filters.lt;
import static dev.morphia.query.filters.Filters.mod;
import static dev.morphia.query.filters.Filters.nor;
import static dev.morphia.query.filters.Filters.or;
import static dev.morphia.query.filters.Filters.polygon;
import static dev.morphia.query.filters.Filters.size;
import static dev.morphia.query.filters.Filters.where;
import static dev.morphia.query.updates.UpdateOperators.pull;
import static java.util.Arrays.asList;
import static java.util.List.of;
import static org.bson.Document.parse;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Deprecated
@SuppressWarnings("resource")
public class FiltersTest extends TemplatedTestBase {
    @Test
    public void testExpr() {
        insert("budget", asList(
                parse("{ '_id' : 1, 'category' : 'food', 'budget': 400, 'spent': 450 }"),
                parse("{ '_id' : 2, 'category' : 'drinks', 'budget': 100, 'spent': 150 }"),
                parse("{ '_id' : 3, 'category' : 'clothes', 'budget': 100, 'spent': 50 }"),
                parse("{ '_id' : 4, 'category' : 'misc', 'budget': 500, 'spent': 300 }"),
                parse("{ '_id' : 5, 'category' : 'travel', 'budget': 200, 'spent': 650 }")));

        List<Budget> budgets = getDs().find(Budget.class)
                .filter(expr(ComparisonExpressions.gt("$spent", "$budget"))).iterator()
                .toList();

        Assertions.assertEquals(3, budgets.size());
    }

    @Test
    public void testJsonSchema() {
        insert("inventory", List.of(
                parse("{ item: 'journal', qty: NumberInt(25), size: { h: 14, w: 21, uom: 'cm' }, instock: true }"),
                parse("{ item: 'notebook', qty: NumberInt(50), size: { h: 8.5, w: 11, uom: 'in' }, instock: true }"),
                parse("{ item: 'paper', qty: NumberInt(100), size: { h: 8.5, w: 11, uom: 'in' }, instock: 1 }"),
                parse("{ item: 'planner', qty: NumberInt(75), size: { h: 22.85, w: 30, uom: 'cm' }, instock: 1 }"),
                parse("{ item: 'postcard', qty: NumberInt(45), size: { h: 10, w: 15.25, uom: 'cm' }, instock: true }"),
                parse("{ item: 'apple', qty: NumberInt(45), status: 'A', instock: true }"),
                parse("{ item: 'pears', qty: NumberInt(50), status: 'A', instock: true }")));

        Document myschema = parse("""
                {
                  required: [ 'item', 'qty', 'instock' ],
                  properties: {
                    item: { bsonType: 'string' },
                    qty: { bsonType: 'int' },
                    size: {
                      bsonType: 'object',
                      required: [ 'uom' ],
                      properties: {
                        uom: { bsonType: 'string' },
                        h: { bsonType: 'double' },
                        w: { bsonType: 'double' }
                      }
                    },
                    instock: { bsonType: 'bool' }
                  }
                }""");

        List<Document> inventory = getDs().find(Document.class, new FindOptions().collection("inventory")).filter(jsonSchema(myschema))
                .iterator()
                .toList();

        Assertions.assertFalse(inventory.isEmpty(), "Should find some matches");
    }

    @Test
    public void testEqDocument() {
        insert("eqs", List.of(parse("{ _id: 1, n: 4 }"), parse("{ _id: 2, n: { $ne: null } }"), parse("{ _id: 3, n: { a: 1 } }"),
                parse("{ _id: 4, n: null }"), parse("{ _id: 5 }"), parse("{ _id: 6, n: [1, 2] }"),
                parse("{ _id: 7, e: [{ n: { $ne: null } }, { n: 5 }] }"), parse("{ _id: 8, e: [{ n: 5 }] }")));
        Document operator = new Document("$ne", null);

        // a document is compared with, not run as operators: #4894
        assertEquals(List.of(2), eqIds(eq("n", operator)));
        assertEquals(List.of(2), eqIds(eq("n", operator), exists("n")));
        assertEquals(List.of(2), getDs().aggregate(aggregationOptions().collection("eqs")).pipeline(match(eq("n", operator)))
                .toList().stream().map(document -> document.get("_id")).toList());
        assertEquals(List.of(7), eqIds(elemMatch("e", eq("n", operator))));
        assertEquals(List.of(3), eqIds(eq("n", new Document("a", 1))));
        assertEquals(List.of(3), eqIds(eq("n", new Document("a", 1)), exists("n")));
        assertEquals(List.of(3), eqIds(eq("n", RawBsonDocument.parse("{ a: 1 }"))));

        // other values are unchanged
        assertEquals(List.of(4, 5, 7, 8), eqIds(eq("n", null)));
        assertEquals(List.of(6), eqIds(eq("n", List.of(1, 2))));
        assertEquals(List.of(6), eqIds(eq("n", 1)));
        assertEquals(List.of(1), eqIds(eq("n", 4), gt("n", 3)));
        assertEquals(parse("{ n: { $eq: 4, $gt: 3 } }"), eqQuery(eq("n", 4), gt("n", 3)).toDocument());
        assertEquals(parse("{ n: 4 }"), eqQuery(eq("n", 4)).toDocument());

        for (int id : List.of(7, 8)) {
            eqQuery(eq("_id", id)).update(pull("e", eq("n", operator)));
        }
        assertEquals(List.of(parse("{ n: 5 }")), eqQuery(eq("_id", 7)).first().getList("e", Document.class));
        assertEquals(List.of(parse("{ n: 5 }")), eqQuery(eq("_id", 8)).first().getList("e", Document.class));
    }

    private List<Object> eqIds(Filter... filters) {
        return eqQuery(filters).stream().map(document -> document.get("_id")).toList();
    }

    private MorphiaQuery<Document> eqQuery(Filter... filters) {
        return (MorphiaQuery<Document>) getDs().find(Document.class, new FindOptions().collection("eqs")).disableValidation()
                .filter(filters);
    }

    @Test
    public void testNegation() {
        insert("places", List.of(parse("{ _id: 1, n: 4, p: [1.0, 1.0] }"), parse("{ _id: 2, n: 5, p: [50.0, 50.0] }")));
        Point origin = new Point(new Position(0, 0));
        Point corner = new Point(new Position(5, 5));

        for (Filter filter : List.of(mod("n", 4, 0), box("p", origin, corner), center("p", origin, 2), centerSphere("p", origin, 0.1),
                polygon("p", origin, new Point(new Position(0, 5)), corner, new Point(new Position(5, 0))),
                and(gt("n", 3), lt("n", 5)), or(eq("n", 4), eq("n", 6)), nor(gt("n", 4), lt("n", 4)))) {
            List<Object> ids = getDs().find(Document.class, new FindOptions().collection("places")).disableValidation()
                    .filter(filter.not()).stream().map(document -> document.get("_id")).toList();
            Assertions.assertEquals(List.<Object> of(2), ids, "not " + filter);
        }
    }

    @Test
    public void testNor() {
        getDs().find(Budget.class)
                .filter(nor(lt("budget", 10000), gt("budget", 12)))
                .iterator();
    }

    @Test
    public void testOr() {
        getDs().find(Budget.class)
                .filter(or(
                        lt("budget", 10000),
                        gt("budget", 12)))
                .iterator();
    }

    @Test
    public void testRand() {
        int count = 100;
        List<Document> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(new Document("_id", i).append("r", 0));
        }
        String collectionName = "rand";
        InsertManyResult bulk = getDatabase().getCollection(collectionName).insertMany(list, new InsertManyOptions().ordered(false));
        Assertions.assertEquals(count, bulk.getInsertedIds().size());
        long matches = getDs().find(Document.class, new FindOptions().collection(collectionName))
                .filter(expr(ComparisonExpressions.lt(0.5, rand())))
                .count();
        Assertions.assertTrue(matches < 100);
    }

    @Test
    public void testSampleRate() {
        int count = 100;
        List<Document> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(new Document("_id", i).append("r", 0));
        }
        String collectionName = "sampleRate";
        InsertManyResult bulk = getDatabase().getCollection(collectionName).insertMany(list, new InsertManyOptions().ordered(false));
        Assertions.assertEquals(count, bulk.getInsertedIds().size());
        Document matches = getDs().aggregate(aggregationOptions().collection(collectionName)).pipeline(
                match(sampleRate(0.33)),
                Count.count("numMatches"))
                .iterator()
                .next();
        Assertions.assertTrue(matches.getInteger("numMatches") < 100);
    }

    @Test
    public void testSize() {
        getDs().save(List.of(new User("John", LocalDate.now(), "puppies", "kittens", "heavy metal"),
                new User("Janice", LocalDate.now(), "Chandler", "NYC")));

        User likes = getDs().find(User.class)
                .filter(size("likes", 3)).iterator()
                .next();

        Assertions.assertEquals("John", likes.name);

        likes = getDs().find(User.class)
                .filter(size("likes", 2)).iterator()
                .next();

        Assertions.assertEquals("Janice", likes.name);

        likes = getDs().find(User.class)
                .filter(size("likes", 20)).iterator()
                .tryNext();

        Assertions.assertNull(likes);
    }

    @Test
    public void testWhere() {
        getMapper().map(Player.class);
        insert("players", of(
                parse("{ _id: 12378, name: 'Steve', username: 'steveisawesome', first_login: '2017-01-01' }"),
                parse("{ _id: 2, name: 'Anya', username: 'anya', first_login: '2001-02-02' }")));

        Player player = getDs().find(Player.class)
                .filter(where("return (hex_md5(this.name) == '9b53e667f30cd329dca1ec9e6a83e994')"))
                .first();

        Assertions.assertEquals("Anya", player.name);
    }

    @Entity(value = "players", useDiscriminator = false)
    private static class Player {
        @Id
        private int id;
        String name;
        String username;
        String first_login;
    }
}
