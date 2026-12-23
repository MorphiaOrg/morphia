package dev.morphia.test.query;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.github.zafarkhaja.semver.Version;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.InsertManyOptions;
import com.mongodb.client.result.InsertManyResult;

import dev.morphia.aggregation.expressions.ComparisonExpressions;
import dev.morphia.aggregation.expressions.Miscellaneous;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.query.FindOptions;
import dev.morphia.query.Meta;
import dev.morphia.query.Query;
import dev.morphia.query.Type;
import dev.morphia.query.filters.Filter;
import dev.morphia.test.TestBase;
import dev.morphia.test.models.Budget;
import dev.morphia.test.models.User;

import org.bson.Document;
import org.bson.RawBsonDocument;
import org.testng.Assert;
import org.testng.annotations.Test;

import static dev.morphia.aggregation.expressions.Expressions.field;
import static dev.morphia.aggregation.expressions.Expressions.value;
import static dev.morphia.aggregation.expressions.Miscellaneous.rand;
import static dev.morphia.query.filters.Filters.and;
import static dev.morphia.query.filters.Filters.bitsAllClear;
import static dev.morphia.query.filters.Filters.bitsAllSet;
import static dev.morphia.query.filters.Filters.bitsAnyClear;
import static dev.morphia.query.filters.Filters.bitsAnySet;
import static dev.morphia.query.filters.Filters.elemMatch;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.exists;
import static dev.morphia.query.filters.Filters.expr;
import static dev.morphia.query.filters.Filters.gt;
import static dev.morphia.query.filters.Filters.gte;
import static dev.morphia.query.filters.Filters.in;
import static dev.morphia.query.filters.Filters.jsonSchema;
import static dev.morphia.query.filters.Filters.lt;
import static dev.morphia.query.filters.Filters.lte;
import static dev.morphia.query.filters.Filters.nin;
import static dev.morphia.query.filters.Filters.nor;
import static dev.morphia.query.filters.Filters.or;
import static dev.morphia.query.filters.Filters.size;
import static dev.morphia.query.filters.Filters.text;
import static dev.morphia.query.filters.Filters.type;
import static dev.morphia.query.filters.Filters.where;
import static dev.morphia.query.updates.UpdateOperators.pull;
import static java.util.Arrays.asList;
import static java.util.List.of;
import static java.util.stream.Collectors.toList;
import static org.bson.Document.parse;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

@SuppressWarnings("resource")
public class FiltersTest extends TestBase {
    @Test
    public void testAnd() {
        getDs().find(Budget.class)
                .filter(and(lt("budget", 10000), gt("budget", 12)))
                .iterator();
        getDs().find(Budget.class)
                .filter(and(lte("budget", 10000), gte("budget", 12)))
                .iterator();
    }

    @Test
    public void testEqDocument() {
        // a command, since older drivers refuse to insert $-prefixed field names
        getDatabase().runCommand(new Document("insert", "eqs").append("documents",
                List.of(parse("{ _id: 1, n: 4 }"), parse("{ _id: 2, n: { $ne: null } }"), parse("{ _id: 3, n: { a: 1 } }"),
                        parse("{ _id: 4, n: null }"), parse("{ _id: 5 }"), parse("{ _id: 6, n: [1, 2] }"),
                        parse("{ _id: 7, e: [{ n: { $ne: null } }, { n: 5 }] }"), parse("{ _id: 8, e: [{ n: 5 }] }"))));
        Document operator = new Document("$ne", null);

        // a document is compared with, not run as operators: #4894
        assertEquals(eqIds(eq("n", operator)), List.of(2));
        assertEquals(eqIds(eq("n", operator), exists("n")), List.of(2));
        assertEquals(getDs().aggregate("eqs").match(eq("n", operator)).execute(Document.class).toList().stream()
                .map(document -> document.get("_id")).collect(toList()), List.of(2));
        assertEquals(eqIds(elemMatch("e", eq("n", operator))), List.of(7));
        assertEquals(eqIds(eq("n", new Document("a", 1))), List.of(3));
        assertEquals(eqIds(eq("n", new Document("a", 1)), exists("n")), List.of(3));
        assertEquals(eqIds(eq("n", RawBsonDocument.parse("{ a: 1 }"))), List.of(3));

        // other values are unchanged
        assertEquals(eqIds(eq("n", null)), List.of(4, 5, 7, 8));
        assertEquals(eqIds(eq("n", List.of(1, 2))), List.of(6));
        assertEquals(eqIds(eq("n", 1)), List.of(6));
        assertEquals(eqQuery(eq("n", operator), exists("n")).toDocument(), parse("{ n: { $eq: { $ne: null }, $exists: true } }"));
        assertEquals(eqQuery(eq("n", 4)).toDocument(), parse("{ n: 4 }"));

        for (int id : List.of(7, 8)) {
            getDs().find(EqItem.class).filter(eq("_id", id)).update(pull("e", eq("n", operator))).execute();
        }
        assertEquals(eqQuery(eq("_id", 7)).first().getList("e", Document.class), List.of(parse("{ n: 5 }")));
        assertEquals(eqQuery(eq("_id", 8)).first().getList("e", Document.class), List.of(parse("{ n: 5 }")));
    }

    private List<Object> eqIds(Filter... filters) {
        return eqQuery(filters).iterator().toList().stream().map(document -> document.get("_id")).collect(toList());
    }

    private Query<Document> eqQuery(Filter... filters) {
        return getDs().find("eqs", Document.class).disableValidation().filter(filters);
    }

    @Test
    public void testType() {
        User entity = new User();
        entity.name = "first_name";
        getDs().save(entity);

        getMapper().map(User.class);

        Query<User> query = getDs().find(User.class);
        query.filter(type("name", Type.STRING));
        Assert.assertTrue(query.count() > 0);

        for (Type value : Type.values()) {
            if ((value.val() < 0xFF)) {
                query = getDs().find(User.class);
                query.filter(type("name", value));
                query.count();
            }
        }
    }

    @Test
    public void testBitsAllClear() {
        MongoCollection<Document> collection = getDatabase().getCollection("users");

        String discriminator = User.class.getName();
        collection.insertMany(asList(
                new Document("a", 54).append("binaryValueofA", "00110110").append("_t", discriminator),
                new Document("a", 20).append("binaryValueofA", "00010100").append("_t", discriminator),
                new Document("a", 20.0).append("binaryValueofA", "00010100").append("_t", discriminator)));

        FindOptions options = new FindOptions().logQuery();

        Query<User> query = getDs().find(User.class)
                .disableValidation()
                .filter(bitsAllClear("a", 35));
        assertEquals(query.iterator(options).toList().size(), 2, query.getLoggedQuery());

        query = getDs().find(User.class)
                .disableValidation()
                .filter(bitsAllClear("a", new int[] { 1, 5 }));
        assertEquals(query.iterator(options).toList().size(), 2, query.getLoggedQuery());
    }

    @Test
    public void testBitsAllSet() {
        MongoCollection<Document> collection = getDatabase().getCollection("users");

        String discriminator = User.class.getName();
        collection.insertMany(asList(
                new Document("a", 54).append("binaryValueofA", "00110110").append("_t", discriminator),
                new Document("a", 20).append("binaryValueofA", "00010100").append("_t", discriminator),
                new Document("a", 20.0).append("binaryValueofA", "00010100").append("_t", discriminator)));

        final FindOptions options = new FindOptions().logQuery();

        Query<User> query = getDs().find(User.class)
                .disableValidation()
                .filter(bitsAllSet("a", 50));
        assertEquals(query.iterator(options).toList().size(), 1, query.getLoggedQuery());

        query = getDs().find(User.class)
                .disableValidation()
                .filter(bitsAllSet("a", new int[] { 1, 5 }));
        assertEquals(query.iterator(options)
                .toList().size(), 1, query.getLoggedQuery());
    }

    @Test
    public void testBitsAnyClear() {
        MongoCollection<Document> collection = getDatabase().getCollection("users");

        String discriminator = User.class.getName();
        collection.insertMany(asList(
                new Document("a", 54).append("binaryValueofA", "00110110").append("_t", discriminator),
                new Document("a", 20).append("binaryValueofA", "00010100").append("_t", discriminator),
                new Document("a", 20.0).append("binaryValueofA", "00010100").append("_t", discriminator)));

        FindOptions options = new FindOptions().logQuery();

        Query<User> query = getDs().find(User.class)
                .disableValidation()
                .filter(bitsAnyClear("a", 35));
        assertEquals(query.iterator(options).toList().size(), 3, query.getLoggedQuery());

        query = getDs().find(User.class)
                .disableValidation()
                .filter(bitsAnyClear("a", new int[] { 1, 5 }));
        assertEquals(query.iterator(options)
                .toList().size(), 2, query.getLoggedQuery());
    }

    @Test
    public void testBitsAnySet() {
        MongoCollection<Document> collection = getDatabase().getCollection("users");

        String discriminator = User.class.getName();
        collection.insertMany(asList(
                new Document("a", 54).append("binaryValueofA", "00110110").append("_t", discriminator),
                new Document("a", 20).append("binaryValueofA", "00010100").append("_t", discriminator),
                new Document("a", 20.0).append("binaryValueofA", "00010100").append("_t", discriminator)));

        FindOptions options = new FindOptions().logQuery();

        Query<User> query = getDs().find(User.class)
                .disableValidation()
                .filter(bitsAnySet("a", 35));
        assertEquals(query.iterator(options).toList().size(), 1, query.getLoggedQuery());

        assertEquals(getDs().find(User.class)
                .disableValidation()
                .filter(bitsAnySet("a", new int[] { 1, 5 })).iterator(options)
                .toList().size(), 1, query.getLoggedQuery());
    }

    @Test
    public void testExpr() {
        insert("budget", asList(
                parse("{ '_id' : 1, 'category' : 'food', 'budget': 400, 'spent': 450 }"),
                parse("{ '_id' : 2, 'category' : 'drinks', 'budget': 100, 'spent': 150 }"),
                parse("{ '_id' : 3, 'category' : 'clothes', 'budget': 100, 'spent': 50 }"),
                parse("{ '_id' : 4, 'category' : 'misc', 'budget': 500, 'spent': 300 }"),
                parse("{ '_id' : 5, 'category' : 'travel', 'budget': 200, 'spent': 650 }")));

        List<Budget> budgets = getDs().find(Budget.class)
                .filter(expr(ComparisonExpressions.gt(field("spent"), field("budget")))).iterator()
                .toList();

        assertEquals(budgets.size(), 3);
    }

    @Test
    public void testIn() {
        getDs().find(Budget.class)
                .filter(in("budget", asList(123, 234)))
                .iterator();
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

        Document myschema = parse("{\n"
                + "  required: [ 'item', 'qty', 'instock' ],\n"
                + "  properties: {\n"
                + "    item: { bsonType: 'string' },\n"
                + "    qty: { bsonType: 'int' },\n"
                + "    size: {\n"
                + "      bsonType: 'object',\n"
                + "      required: [ 'uom' ],\n"
                + "      properties: {\n"
                + "        uom: { bsonType: 'string' },\n"
                + "        h: { bsonType: 'double' },\n"
                + "        w: { bsonType: 'double' }\n"
                + "      }\n"
                + "    },\n"
                + "    instock: { bsonType: 'bool' }\n"
                + "  }\n"
                + "}");

        List<Document> inventory = getDs().find("inventory", Document.class).filter(jsonSchema(myschema))
                .iterator()
                .toList();

        Assert.assertFalse(inventory.isEmpty(), "Should find some matches");
    }

    @Test
    public void testMeta() {
        MongoCollection<Document> articles = getDatabase().getCollection("articles");
        articles.insertMany(List.of(
                new Document("_id", 1).append("title", "cakes and ale"),
                new Document("_id", 2).append("title", "more cakes"),
                new Document("_id", 3).append("title", "bread"),
                new Document("_id", 4).append("title", "some cakes"),
                new Document("_id", 5).append("title", "two cakes to go"),
                new Document("_id", 6).append("title", "pie")));
        articles.createIndex(new Document("title", "text"));

        FindOptions options = new FindOptions().logQuery();
        Query<Document> query = getDs().find("articles", Document.class)
                .disableValidation()
                .filter(text("cake"));
        List<Document> list = query
                .iterator(options.projection()
                        .project(Meta.textScore("score")))
                .toList();
        assertEquals(list.size(), 4, query.getLoggedQuery());
        Document document = list.stream().filter(d -> d.get("_id").equals(4))
                .findFirst()
                .orElseThrow();
        assertEquals(document.get("score"), 1.0, query.getLoggedQuery());

    }

    @Test
    public void testNin() {
        getDs().find(Budget.class)
                .filter(nin("budget", asList(123, 234)))
                .iterator();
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
                .filter(or()
                        .add(lt("budget", 10000))
                        .add(gt("budget", 12)))
                .iterator();
    }

    @Test
    public void testRand() {
        checkMinServerVersion(Version.valueOf("4.4.2"));
        int count = 100;
        List<Document> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(new Document("_id", i).append("r", 0));
        }
        String collectionName = "rand";
        InsertManyResult bulk = getDatabase().getCollection(collectionName).insertMany(list, new InsertManyOptions().ordered(false));
        assertEquals(bulk.getInsertedIds().size(), count);
        long matches = getDs().find(collectionName, Document.class)
                .filter(expr(ComparisonExpressions.lt(value(0.5), rand())))
                .count();
        assertTrue(matches < 100);
    }

    @Test
    public void testSampleRate() {
        checkMinServerVersion(Version.valueOf("4.4.3"));
        int count = 100;
        List<Document> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(new Document("_id", i).append("r", 0));
        }
        String collectionName = "sampleRate";
        InsertManyResult bulk = getDatabase().getCollection(collectionName).insertMany(list, new InsertManyOptions().ordered(false));
        assertEquals(bulk.getInsertedIds().size(), count);
        Document matches = getDs().aggregate(collectionName)
                .match(Miscellaneous.sampleRate(0.33))
                .count("numMatches")
                .execute(Document.class)
                .next();
        assertTrue(matches.getInteger("numMatches") < 100);
    }

    @Test
    public void testSize() {
        getDs().save(List.of(new User("John", LocalDate.now(), "puppies", "kittens", "heavy metal"),
                new User("Janice", LocalDate.now(), "Chandler", "NYC")));

        User likes = getDs().find(User.class)
                .filter(size("likes", 3)).iterator()
                .next();

        assertEquals(likes.name, "John");

        likes = getDs().find(User.class)
                .filter(size("likes", 2)).iterator()
                .next();

        assertEquals(likes.name, "Janice");

        likes = getDs().find(User.class)
                .filter(size("likes", 20)).iterator()
                .tryNext();

        assertNull(likes);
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

        assertEquals(player.name, "Anya");
    }

    @Entity(value = "players", useDiscriminator = false)
    private static class Player {
        @Id
        private int id;
        String name;
        String username;
        String first_login;
    }

    @Entity(value = "eqs", useDiscriminator = false)
    private static class EqItem {
        @Id
        private int id;
        List<Document> e;
    }
}
