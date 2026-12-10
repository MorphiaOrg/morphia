package dev.morphia.test;

import java.time.LocalDate;

import com.mongodb.client.MongoChangeStreamCursor;
import com.mongodb.client.model.changestream.ChangeStreamDocument;
import com.mongodb.client.model.changestream.FullDocument;
import com.mongodb.client.model.changestream.OperationType;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Reference;
import dev.morphia.test.models.User;

import org.bson.BsonDocument;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.updates.UpdateOperators.set;

public class TestWatch extends TestBase {
    @BeforeEach
    public void requireReplicaSet() {
        checkForReplicaSet();
    }

    @Test
    public void mapsFullDocument() {
        try (MongoChangeStreamCursor<ChangeStreamDocument<User>> cursor = getDs().watch(User.class).cursor()) {
            User user = new User("Jim Halpert", LocalDate.of(2005, 3, 24));
            getDs().save(user);

            ChangeStreamDocument<User> event = cursor.next();
            Assertions.assertEquals(OperationType.INSERT, event.getOperationType());
            User watched = event.getFullDocument();
            Assertions.assertNotNull(watched);
            Assertions.assertEquals(user.getId(), watched.getId());
            Assertions.assertEquals("Jim Halpert", watched.name);
            Assertions.assertEquals(user.getJoined(), watched.getJoined());
            Assertions.assertNotNull(cursor.getResumeToken());
        }
    }

    @Test
    public void appliesPipeline() {
        try (MongoChangeStreamCursor<ChangeStreamDocument<User>> cursor = getDs()
                .watch(User.class, match(eq("operationType", "update")))
                .fullDocument(FullDocument.UPDATE_LOOKUP)
                .cursor()) {
            User user = getDs().save(new User("Pam Beesley", LocalDate.of(2005, 3, 24)));
            getDs().find(User.class).filter(eq("_id", user.getId())).update(set("name", "Pam Halpert"));

            ChangeStreamDocument<User> event = cursor.next();
            Assertions.assertEquals(OperationType.UPDATE, event.getOperationType());
            Assertions.assertEquals("Pam Halpert", event.getFullDocument().name);
        }
    }

    @Test
    public void resumes() {
        BsonDocument token;
        try (MongoChangeStreamCursor<ChangeStreamDocument<User>> cursor = getDs().watch(User.class).cursor()) {
            getDs().save(new User("Michael Scott", LocalDate.of(2005, 3, 24)));
            getDs().save(new User("Dwight Schrute", LocalDate.of(2005, 3, 24)));
            Assertions.assertEquals("Michael Scott", cursor.next().getFullDocument().name);
            token = cursor.getResumeToken();
        }

        try (MongoChangeStreamCursor<ChangeStreamDocument<User>> cursor = getDs().watch(User.class).resumeAfter(token).cursor()) {
            Assertions.assertEquals("Dwight Schrute", cursor.next().getFullDocument().name);
        }
    }

    @Test
    public void watchesInSession() {
        getDs().withSession(session -> {
            try (MongoChangeStreamCursor<ChangeStreamDocument<User>> cursor = session.watch(User.class).cursor()) {
                session.save(new User("Angela Martin", LocalDate.of(2005, 3, 24)));
                Assertions.assertEquals("Angela Martin", cursor.next().getFullDocument().name);
            }
            return null;
        });
    }

    @Test
    public void resolvesReferencesInSession() {
        Company company = getDs().save(new Company());
        getDs().withSession(session -> {
            try (MongoChangeStreamCursor<ChangeStreamDocument<Employee>> cursor = session.watch(Employee.class).cursor()) {
                Employee employee = new Employee();
                employee.company = company;
                session.save(employee);
                Assertions.assertEquals(company.id, cursor.next().getFullDocument().company.id);
            }
            return null;
        });
    }

    @Entity
    private static class Company {
        @Id
        private ObjectId id;
    }

    @Entity
    private static class Employee {
        @Id
        private ObjectId id;
        @Reference
        private Company company;
    }
}
