package dev.morphia.test;

import java.time.LocalDate;
import java.util.List;

import com.mongodb.MongoQueryException;
import com.mongodb.TransactionOptions;
import com.mongodb.client.result.DeleteResult;

import dev.morphia.aggregation.stages.Lookup;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Reference;
import dev.morphia.query.filters.Filters;
import dev.morphia.test.mapping.lazy.TestLazyCircularReference.ReferencedEntity;
import dev.morphia.test.mapping.lazy.TestLazyCircularReference.RootEntity;
import dev.morphia.test.models.Rectangle;
import dev.morphia.test.models.User;
import dev.morphia.transactions.MorphiaSession;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.mongodb.ClientSessionOptions.builder;
import static com.mongodb.WriteConcern.MAJORITY;
import static dev.morphia.query.updates.UpdateOperators.inc;
import static dev.morphia.query.updates.UpdateOperators.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

//@Tags(@Tag("transactions"))
public class TestTransactions extends TemplatedTestBase {
    @BeforeEach
    public void before() {
        checkMinServerVersion("4.0.0");
        checkForReplicaSet();
        getDs().save(new Rectangle(1, 1));
        getDs().find(Rectangle.class).findAndDelete();
        getDs().save(new User("", LocalDate.now()));
        getDs().find(User.class).findAndDelete();
    }

    @Test
    public void delete() {
        Rectangle rectangle = new Rectangle(1, 1);
        getDs().save(rectangle);

        getDs().withTransaction(builder()
                .defaultTransactionOptions(TransactionOptions.builder()
                        .writeConcern(MAJORITY)
                        .build())
                .build(), session -> {

                    assertNotNull(getDs().find(Rectangle.class).first());
                    assertNotNull(session.find(Rectangle.class).first());

                    session.delete(rectangle);

                    assertNotNull(getDs().find(Rectangle.class).first());
                    assertNull(session.find(Rectangle.class).first());
                    return null;
                });

    }

    @Test
    public void insert() {
        Rectangle rectangle = new Rectangle(1, 1);

        getDs().withTransaction(session -> {
            session.insert(rectangle);

            assertNull(getDs().find(Rectangle.class).first());
            assertEquals(1, session.find(Rectangle.class).count());

            return null;
        });

        assertNotNull(getDs().find(Rectangle.class).first());
    }

    @Test
    public void insertList() {
        List<Rectangle> rectangles = List.of(new Rectangle(5, 7),
                new Rectangle(1, 1));

        getDs().withTransaction(session -> {
            session.insert(rectangles);

            assertNull(getDs().find(Rectangle.class).first());
            assertEquals(rectangles, session.find(Rectangle.class).iterator().toList());

            return null;
        });

        assertEquals(2, getDs().find(Rectangle.class).count());
    }

    @Test
    public void refreshSeesUpdateInTransaction() {
        Rectangle rectangle = getDs().save(new Rectangle(1, 1));

        getDs().withTransaction(session -> {
            session.find(Rectangle.class)
                    .update(set("width", 5.0))
                    .execute();

            session.refresh(rectangle);
            assertEquals(5.0, rectangle.getWidth());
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
            assertEquals(1.0, rectangle.getWidth());
            return null;
        });
    }

    @Test
    public void manual() {
        boolean success = false;
        int count = 0;
        while (!success && count < 5) {
            try (MorphiaSession session = getDs().startSession()) {
                session.startTransaction();

                Rectangle rectangle = new Rectangle(1, 1);
                session.save(rectangle);

                session.save(new User("transactions", LocalDate.now()));

                assertNull(getDs().find(Rectangle.class).first());
                assertNull(getDs().find(User.class).first());
                assertNotNull(session.find(Rectangle.class).first());
                assertNotNull(session.find(User.class).first());

                session.commitTransaction();
                success = true;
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

        assertNotNull(getDs().find(Rectangle.class).first());
        assertNotNull(getDs().find(User.class).first());
    }

    @Test
    public void merge() {
        Rectangle rectangle = new Rectangle(1, 1);

        getDs().save(rectangle);
        assertEquals(1, getDs().find(Rectangle.class).count());

        getDs().withTransaction(session -> {

            assertEquals(new Rectangle(1, 1), getDs().find(Rectangle.class).first());
            assertEquals(new Rectangle(1, 1), session.find(Rectangle.class).first());

            rectangle.setWidth(20);
            session.merge(rectangle);

            assertEquals(1, getDs().find(Rectangle.class).first().getWidth(), 0.5);
            assertEquals(20, session.find(Rectangle.class).first().getWidth(), 0.5);

            return null;
        });

        assertEquals(20, getDs().find(Rectangle.class).first().getWidth(), 0.5);
    }

    @Test
    public void aggregation() {
        getDs().withTransaction(session -> {
            testPipeline("0.0.0", "", false, false,
                    aggregation -> {
                        loadData("aggTest2", "data2.json");
                        return aggregation
                                .lookup(Lookup.lookup("aggTest2")
                                        .localField("item")
                                        .foreignField("sku")
                                        .as("inventory_docs"));
                    });
            return null;
        });
    }

    @Test
    public void modify() {
        Rectangle rectangle = new Rectangle(1, 1);

        getDs().withTransaction(session -> {
            session.save(rectangle);

            assertNull(getDs().find(Rectangle.class).first());

            Rectangle modified = session.find(Rectangle.class)
                    .modify(inc("width", 13))
                    .execute();

            assertNull(getDs().find(Rectangle.class).first());
            assertEquals(rectangle.getWidth(), modified.getWidth(), 0.5);
            assertEquals(rectangle.getWidth() + 13, session.find(Rectangle.class)
                    .first().getWidth(), 0.5);

            return null;
        });

        assertEquals(rectangle.getWidth() + 13, getDs().find(Rectangle.class).first().getWidth(), 0.5);
    }

    @Test
    public void remove() {
        Rectangle rectangle = new Rectangle(1, 1);
        getDs().save(rectangle);

        getDs().withTransaction(session -> {

            assertNotNull(getDs().find(Rectangle.class).first());
            assertNotNull(session.find(Rectangle.class).first());

            session.find(Rectangle.class)
                    .delete();

            assertNotNull(getDs().find(Rectangle.class).first());
            assertNull(session.find(Rectangle.class).first());
            return null;
        });

        assertNull(getDs().find(Rectangle.class).first());
    }

    @Test
    public void save() {
        Rectangle rectangle = new Rectangle(1, 1);

        getDs().withTransaction(session -> {
            session.save(rectangle);

            assertNull(getDs().find(Rectangle.class).first());
            assertNotNull(session.find(Rectangle.class).first());

            rectangle.setWidth(42);
            session.save(rectangle);

            assertNull(getDs().find(Rectangle.class).first());
            assertEquals(42, session.find(Rectangle.class).first().getWidth(), 0.5);

            return null;
        });

        assertNotNull(getDs().find(Rectangle.class).first());
    }

    @Test
    public void saveList() {
        List<Rectangle> rectangles = List.of(new Rectangle(5, 7),
                new Rectangle(1, 1));

        getDs().withTransaction(session -> {
            session.save(rectangles);

            assertNull(getDs().find(Rectangle.class).first());
            assertEquals(2, session.find(Rectangle.class).count());

            return null;
        });

        assertEquals(2, getDs().find(Rectangle.class).count());
    }

    @Test
    public void testTransactions() {
        checkMinServerVersion("5.0.0");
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

            assertEquals(1, list.size());

            return null;
        });
    }

    @Test
    @DisplayName("Eager references resolve on every session read path (nested queries during decode)")
    public void referencesInSessionReads() {
        checkMinServerVersion("5.0.0");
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
                    .match(Filters.eq("email", "first@test.com"))
                    .execute(Employee.class)
                    .toList()
                    .forEach(TestTransactions::assertCompany);
            assertCompany(session.find(Employee.class)
                    .filter(Filters.eq("email", "first@test.com"))
                    .modify(set("email", "updated@test.com"))
                    .execute());
            assertCompany(session.find(Employee.class)
                    .filter(Filters.eq("email", "second@test.com"))
                    .findAndDelete());

            return null;
        });
    }

    private static void assertCompany(Employee employee) {
        assertNotNull(employee);
        assertNotNull(employee.company);
        assertEquals("test", employee.company.name);
    }

    @Test
    public void update() {
        Rectangle rectangle = new Rectangle(1, 1);

        getDs().withTransaction(session -> {
            session.save(rectangle);

            assertNull(getDs().find(Rectangle.class).first());

            session.find(Rectangle.class)
                    .update(inc("width", 13))
                    .execute();

            assertEquals(rectangle.getWidth() + 13, session.find(Rectangle.class).first().getWidth(), 0.5);

            assertNull(getDs().find(Rectangle.class).first());
            return null;
        });

        assertEquals(rectangle.getWidth() + 13, getDs().find(Rectangle.class).first().getWidth(), 0.5);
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
