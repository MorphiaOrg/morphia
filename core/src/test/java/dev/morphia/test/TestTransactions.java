package dev.morphia.test;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCommandException;
import com.mongodb.MongoQueryException;
import com.mongodb.TransactionOptions;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.result.DeleteResult;

import dev.morphia.Datastore;
import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.Lookup;
import dev.morphia.aggregation.stages.Match;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Reference;
import dev.morphia.query.filters.Filters;
import dev.morphia.test.mapping.lazy.TestLazyCircularReference.ReferencedEntity;
import dev.morphia.test.mapping.lazy.TestLazyCircularReference.RootEntity;
import dev.morphia.test.models.Rectangle;
import dev.morphia.test.models.User;
import dev.morphia.test.models.versioned.Versioned;
import dev.morphia.transactions.MorphiaSession;

import org.bson.Document;
import org.bson.UuidRepresentation;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.mongodb.ClientSessionOptions.builder;
import static com.mongodb.WriteConcern.MAJORITY;
import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.query.updates.UpdateOperators.inc;
import static dev.morphia.query.updates.UpdateOperators.set;
import static org.bson.Document.parse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/*@Tags(@Tag("transactions"))*/
public class TestTransactions extends TestBase {
    @BeforeEach
    public void before() {
        checkForReplicaSet();
        getDs().save(new Rectangle(1, 1));
        getDs().find(Rectangle.class).findAndDelete();
        getDs().save(new User("", LocalDate.now()));
        getDs().find(User.class).findAndDelete();
    }

    @Test
    public void delete() {
        Rectangle rectangle = new Rectangle(1, 1);
        Datastore datastore = getDs();
        datastore.save(rectangle);

        datastore.withTransaction(builder()
                .defaultTransactionOptions(TransactionOptions.builder()
                        .writeConcern(MAJORITY)
                        .build())
                .build(), session -> {

                    Assertions.assertNotNull(datastore.find(Rectangle.class).first());
                    Assertions.assertNotNull(session.find(Rectangle.class).first());

                    session.delete(rectangle);

                    Assertions.assertNotNull(datastore.find(Rectangle.class).first());
                    Assertions.assertNull(session.find(Rectangle.class).first());
                    return null;
                });

    }

    @Test
    public void insert() {
        Rectangle rectangle = new Rectangle(1, 1);

        getDs().withTransaction(session -> {
            session.insert(rectangle);

            Assertions.assertNull(getDs().find(Rectangle.class).first());
            Assertions.assertEquals(1, session.find(Rectangle.class).count());

            return null;
        });

        Assertions.assertNotNull(getDs().find(Rectangle.class).first());
    }

    @Test
    public void insertList() {
        List<Rectangle> rectangles = List.of(new Rectangle(5, 7),
                new Rectangle(1, 1));

        getDs().withTransaction(session -> {
            session.insert(rectangles);

            Assertions.assertNull(getDs().find(Rectangle.class).first());
            Assertions.assertEquals(rectangles, session.find(Rectangle.class).iterator().toList());

            return null;
        });

        Assertions.assertEquals(2, getDs().find(Rectangle.class).count());
    }

    @Test
    public void refreshSeesUpdateInTransaction() {
        Rectangle rectangle = getDs().save(new Rectangle(1, 1));

        getDs().withTransaction(session -> {
            session.find(Rectangle.class).update(set("width", 5.0));

            session.refresh(rectangle);
            Assertions.assertEquals(5.0, rectangle.getWidth());
            return null;
        });
    }

    @Test
    public void refreshSeesInsertInTransaction() {
        Rectangle rectangle = new Rectangle(1, 1);

        getDs().withTransaction(session -> {
            session.insert(rectangle);
            rectangle.setWidth(5);

            session.refresh(rectangle);
            Assertions.assertEquals(1.0, rectangle.getWidth());
            return null;
        });
    }

    @Test
    public void withSession() {
        MorphiaSession used = getDs().withSession(builder().causallyConsistent(false).build(), session -> {
            // false isn't the driver's default, so this shows the options reached the session
            Assertions.assertFalse(session.isCausallyConsistent());
            Assertions.assertFalse(session.hasActiveTransaction());
            session.save(new Rectangle(1, 1));
            // no transaction, so the write is visible outside the session at once
            Assertions.assertNotNull(getDs().find(Rectangle.class).first());
            Assertions.assertNotNull(session.find(Rectangle.class).first());
            return session;
        });

        // the driver refuses any use of a closed session
        Assertions.assertThrows(IllegalStateException.class, used::getServerSession);
    }

    @Test
    public void withSessionAbortsOpenTransactionWhenBodyThrows() {
        MorphiaSession[] used = new MorphiaSession[1];
        Assertions.assertThrows(IllegalArgumentException.class, () -> getDs().withSession(session -> {
            used[0] = session;
            session.startTransaction();
            session.save(new Rectangle(1, 1));
            throw new IllegalArgumentException("body failed");
        }));

        Assertions.assertNull(getDs().find(Rectangle.class).first());
        Assertions.assertThrows(IllegalStateException.class, used[0]::getServerSession);
    }

    @Test
    public void versionedSaveRetriesAfterCommitFails() {
        Versioned entity = new Versioned();
        getDs().save(entity);

        withFailPoint("commitTransaction", datastore -> assertEquals(2, saveInTransaction(datastore, entity)));

        assertEquals(2L, entity.getVersion());
        assertEquals(2L, getDs().find(Versioned.class).first().getVersion());
    }

    @Test
    public void versionedSaveRetriesAfterWriteFails() {
        Versioned entity = new Versioned();
        getDs().save(entity);

        withFailPoint("update", datastore -> assertEquals(2, saveInTransaction(datastore, entity)));

        assertEquals(2L, entity.getVersion());
        assertEquals(2L, getDs().find(Versioned.class).first().getVersion());
    }

    @Test
    public void newVersionedEntityRetries() {
        Versioned entity = new Versioned();

        withFailPoint("commitTransaction", datastore -> assertEquals(2, saveInTransaction(datastore, entity)));

        assertEquals(1L, entity.getVersion());
        assertEquals(1, getDs().find(Versioned.class).count());
        Versioned stored = getDs().find(Versioned.class).first();
        assertEquals(entity.getId(), stored.getId());
        assertEquals(1L, stored.getVersion());
    }

    @Test
    public void versionedSaveAfterAbort() {
        Versioned entity = new Versioned();
        getDs().save(entity);
        Versioned fresh = new Versioned();

        getDs().withSession(session -> {
            session.startTransaction();
            session.save(entity);
            session.save(fresh);
            session.abortTransaction();
            return null;
        });
        assertEquals(1L, entity.getVersion());
        assertNull(fresh.getId());
        assertNull(fresh.getVersion());

        getDs().save(entity);
        getDs().save(fresh);
        assertEquals(2L, getDs().find(Versioned.class).filter(Filters.eq("_id", entity.getId())).first().getVersion());
        assertEquals(1L, getDs().find(Versioned.class).filter(Filters.eq("_id", fresh.getId())).first().getVersion());
    }

    @Test
    public void versionedSaveAfterSessionClosesTransaction() {
        Versioned entity = new Versioned();
        getDs().save(entity);

        getDs().withSession(session -> {
            session.startTransaction();
            session.save(entity);
            return null;
        });
        assertEquals(1L, entity.getVersion());

        getDs().save(entity);
        assertEquals(2L, getDs().find(Versioned.class).first().getVersion());
    }

    /**
     * @return how many times the transaction body ran
     */
    private static int saveInTransaction(Datastore datastore, Versioned entity) {
        int[] attempts = { 0 };
        datastore.withTransaction(session -> {
            attempts[0]++;
            session.save(entity);
            return null;
        });
        return attempts[0];
    }

    /**
     * Runs the test against a datastore whose first {@code command} fails with a write conflict labeled
     * TransientTransactionError, so the driver retries the transaction once. The fail point only applies to that
     * datastore's own client, so tests running concurrently aren't affected.
     */
    private void withFailPoint(String command, Consumer<Datastore> test) {
        String appName = "fail-" + command + "-" + new ObjectId();
        Document admin = new Document("configureFailPoint", "failCommand")
                .append("mode", new Document("times", 1))
                .append("data", new Document("failCommands", List.of(command))
                        .append("appName", appName)
                        .append("errorCode", 112)
                        .append("errorLabels", List.of("TransientTransactionError")));
        try {
            getMongoClient().getDatabase("admin").runCommand(admin);
        } catch (MongoCommandException e) {
            assumeTrue(false, "the server doesn't allow fail points: " + e.getErrorMessage());
        }
        try (MongoClient client = MongoClients.create(MongoClientSettings.builder()
                .uuidRepresentation(UuidRepresentation.STANDARD)
                .applyToClusterSettings(b -> b.applySettings(getMongoClient().getClusterDescription().getClusterSettings()))
                .applicationName(appName)
                .build())) {
            test.accept(new MorphiaDatastore(client, getDs().getMapper().getConfig()));
        } finally {
            getMongoClient().getDatabase("admin").runCommand(new Document("configureFailPoint", "failCommand").append("mode", "off"));
        }
    }

    @Test
    public void manual() {
        boolean success = false;
        int count = 0;
        while (!success && count < 5) {
            try {
                success = getDs().withSession(session -> {
                    session.startTransaction();

                    Rectangle rectangle = new Rectangle(1, 1);
                    session.save(rectangle);

                    session.save(new User("transactions", LocalDate.now()));

                    Assertions.assertNull(getDs().find(Rectangle.class).first());
                    Assertions.assertNull(getDs().find(User.class).first());
                    Assertions.assertNotNull(session.find(Rectangle.class).first());
                    Assertions.assertNotNull(session.find(User.class).first());

                    session.commitTransaction();
                    return true;
                });
            } catch (MongoQueryException e) {
                if (e.getErrorCode() == 251 && e.getErrorMessage().contains("has been aborted")) {
                    count++;
                } else {
                    throw e;
                }
            } catch (RuntimeException e) {
                throw e;
            }
        }

        Assertions.assertNotNull(getDs().find(Rectangle.class).first());
        Assertions.assertNotNull(getDs().find(User.class).first());
    }

    @Test
    public void merge() {
        Rectangle rectangle = new Rectangle(1, 1);

        getDs().save(rectangle);
        Assertions.assertEquals(1, getDs().find(Rectangle.class).count());

        getDs().withTransaction(session -> {

            Assertions.assertEquals(new Rectangle(1, 1), getDs().find(Rectangle.class).first());
            Assertions.assertEquals(new Rectangle(1, 1), session.find(Rectangle.class).first());

            rectangle.setWidth(20);
            session.merge(rectangle);

            Assertions.assertEquals(1, getDs().find(Rectangle.class).first().getWidth(), 0.5);
            Assertions.assertEquals(20, session.find(Rectangle.class).first().getWidth(), 0.5);

            return null;
        });

        Assertions.assertEquals(20, getDs().find(Rectangle.class).first().getWidth(), 0.5);
    }

    @Test
    @DisplayName("transactional aggregations")
    public void aggregation() {
        getDatabase().getCollection("orders").insertMany(List.of(
                parse("{ '_id' : 1, 'item' : 'almonds', 'price' : 12, 'quantity' : 2 }"),
                parse("{ '_id' : 2, 'item' : 'pecans', 'price' : 20, 'quantity' : 1 }"),
                parse("{ '_id' : 3  }")));
        getDatabase().getCollection("inventory").insertMany(List.of(
                parse("{ '_id' : 1, 'sku' : 'almonds', 'description': 'product 1', 'instock' : 120 }"),
                parse("{ '_id' : 2, 'sku' : 'bread', 'description': 'product 2', 'instock' : 80 }"),
                parse("{ '_id' : 3, 'sku' : 'cashews', 'description': 'product 3', 'instock' : 60 }"),
                parse("{ '_id' : 4, 'sku' : 'pecans', 'description': 'product 4', 'instock' : 70 }"),
                parse("{ '_id' : 5, 'sku': null, 'description': 'Incomplete' }"),
                parse("{ '_id' : 6 }")));
        List<Document> expected = List.of(
                parse("{'_id' : 1, 'item' : 'almonds', 'price' : 12, 'quantity' : 2, 'inventory_docs' : [{ '_id' : 1, 'sku' : 'almonds', 'description' : 'product 1', 'instock' : 120 }]}"),
                parse("{'_id' : 2, 'item' : 'pecans', 'price' : 20, 'quantity' : 1, 'inventory_docs' : [{ '_id' : 4, 'sku' : 'pecans', 'description' : 'product 4', 'instock' : 70 }]}"),
                parse("{'_id' : 3, 'inventory_docs' : [{ '_id' : 5, 'sku' : null, 'description' : 'Incomplete' }, { '_id' : 6 }]}"));

        List<Document> actual = getDs().withTransaction(session -> session
                .aggregate(aggregationOptions().collection("orders"))
                .pipeline(Lookup.lookup("inventory").localField("item").foreignField("sku").as("inventory_docs"))
                .toList());

        assertDocumentListEquals(expected, actual, false);
    }

    @Test
    public void modify() {
        Rectangle rectangle = new Rectangle(1, 1);

        getDs().withTransaction(session -> {
            session.save(rectangle);

            Assertions.assertNull(getDs().find(Rectangle.class).first());

            Rectangle modified = session.find(Rectangle.class)
                    .modify(inc("width", 13));

            Assertions.assertNull(getDs().find(Rectangle.class).first());
            Assertions.assertEquals(modified.getWidth(), rectangle.getWidth(), 0.5);
            Assertions.assertEquals(session.find(Rectangle.class)
                    .first().getWidth(), rectangle.getWidth() + 13, 0.5);

            return null;
        });

        Assertions.assertEquals(rectangle.getWidth() + 13, getDs().find(Rectangle.class).first().getWidth(), 0.5);
    }

    @Test
    public void remove() {
        Rectangle rectangle = new Rectangle(1, 1);
        getDs().save(rectangle);

        getDs().withTransaction(session -> {

            Assertions.assertNotNull(getDs().find(Rectangle.class).first());
            Assertions.assertNotNull(session.find(Rectangle.class).first());

            session.find(Rectangle.class)
                    .delete();

            Assertions.assertNotNull(getDs().find(Rectangle.class).first());
            Assertions.assertNull(session.find(Rectangle.class).first());
            return null;
        });

        Assertions.assertNull(getDs().find(Rectangle.class).first());
    }

    @Test
    public void save() {
        Rectangle rectangle = new Rectangle(1, 1);

        getDs().withTransaction(session -> {
            session.save(rectangle);

            Assertions.assertNull(getDs().find(Rectangle.class).first());
            Assertions.assertNotNull(session.find(Rectangle.class).first());

            rectangle.setWidth(42);
            session.save(rectangle);

            Assertions.assertNull(getDs().find(Rectangle.class).first());
            Assertions.assertEquals(42, session.find(Rectangle.class).first().getWidth(), 0.5);

            return null;
        });

        Assertions.assertNotNull(getDs().find(Rectangle.class).first());
    }

    @Test
    public void saveList() {
        List<Rectangle> rectangles = List.of(new Rectangle(5, 7),
                new Rectangle(1, 1));

        getDs().withTransaction(session -> {
            session.save(rectangles);

            Assertions.assertNull(getDs().find(Rectangle.class).first());
            Assertions.assertEquals(2, session.find(Rectangle.class).count());

            return null;
        });

        Assertions.assertEquals(2, getDs().find(Rectangle.class).count());
    }

    @Test
    public void testTransactions() {
        getDs().withTransaction(session -> {
            // save company
            Company company = new Company();
            company.name = "test";
            company = session.save(company);

            // save employee with reference to company
            Employee employee = new Employee();
            employee.email = "test@test.com";
            employee.company = company;
            session.save(employee);

            var list = session.find(Employee.class).iterator().toList();

            Assertions.assertEquals(1, list.size());

            return null;
        });
    }

    @Test
    @DisplayName("Eager references resolve on every session read path (nested queries during decode)")
    public void referencesInSessionReads() {
        getDs().withTransaction(session -> {
            Company company = new Company();
            company.name = "test";
            company = session.save(company);

            for (String email : List.of("first@test.com", "second@test.com")) {
                Employee employee = new Employee();
                employee.email = email;
                employee.company = company;
                session.save(employee);
            }

            assertCompany(session.find(Employee.class).first());
            session.find(Employee.class).iterator().toList().forEach(TestTransactions::assertCompany);
            session.aggregate(Employee.class)
                    .pipeline(Match.match(Filters.eq("email", "first@test.com")))
                    .toList()
                    .forEach(TestTransactions::assertCompany);
            assertCompany(session.find(Employee.class)
                    .filter(Filters.eq("email", "first@test.com"))
                    .modify(set("email", "updated@test.com")));
            assertCompany(session.find(Employee.class)
                    .filter(Filters.eq("email", "second@test.com"))
                    .findAndDelete());

            return null;
        });
    }

    private static void assertCompany(Employee employee) {
        Assertions.assertNotNull(employee);
        Assertions.assertNotNull(employee.company);
        Assertions.assertEquals("test", employee.company.name);
    }

    @Test
    public void update() {
        Rectangle rectangle = new Rectangle(1, 1);

        getDs().withTransaction(session -> {
            session.save(rectangle);

            Assertions.assertNull(getDs().find(Rectangle.class).first());

            session.find(Rectangle.class)
                    .update(inc("width", 13));

            Assertions.assertEquals(rectangle.getWidth() + 13, session.find(Rectangle.class).first().getWidth(), 0.5);

            Assertions.assertNull(getDs().find(Rectangle.class).first());
            return null;
        });

        Assertions.assertEquals(rectangle.getWidth() + 13, getDs().find(Rectangle.class).first().getWidth(), 0.5);
    }

    @Test
    public void testFetchAfterTransactionalDelete() {
        checkForProxyTypes();
        checkForReplicaSet();

        RootEntity root = new RootEntity();
        final ReferencedEntity ref = new ReferencedEntity();
        ref.setFoo("bar");

        root.setR(ref);

        final ObjectId refId = getDs().save(ref).getId();
        final ObjectId rootId = getDs().save(root).getId();

        root = getDs().find(RootEntity.class).filter(Filters.eq("_id", rootId)).first();

        final DeleteResult deleteResult = getDs().withTransaction((session) -> session.find(RootEntity.class).delete());
        Assertions.assertEquals(1, deleteResult.getDeletedCount());

        Assertions.assertEquals(refId, root.getR().getId());
    }

    @Entity
    private static class Company {
        @Id
        private ObjectId id;
        String name;
    }

    @Entity
    private static class Employee {
        @Id
        private ObjectId id;
        String email;
        @Reference
        Company company;
    }
}
