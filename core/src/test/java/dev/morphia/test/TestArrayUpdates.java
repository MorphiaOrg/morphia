package dev.morphia.test;

import java.util.List;

import dev.morphia.Datastore;
import dev.morphia.UpdateOptions;
import dev.morphia.query.Query;
import dev.morphia.test.models.Grade;
import dev.morphia.test.models.Student;

import org.bson.Document;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.gte;
import static dev.morphia.query.filters.Filters.lt;
import static dev.morphia.query.updates.UpdateOperators.inc;
import static java.util.Collections.singletonMap;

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

        Assertions.assertNotNull(grade80.find().iterator().tryNext());
        Assertions.assertNotNull(grade90.find().iterator().tryNext());

        Query<Student> student = datastore.find(Student.class).filter(eq("_id", 1L));

        student.update(new UpdateOptions()
                .arrayFilter(lt("elem.marks", 90)),
                inc("grades.$[elem].marks", 5));

        Assertions.assertNull(grade80.find().iterator().tryNext());
        Assertions.assertNotNull(grade90.find().iterator().tryNext());

        Assertions.assertNotNull(datastore.find(Student.class)
                .filter(eq("_id", 1L),
                        eq("grades.marks", 85))
                .find().iterator()
                .tryNext());
        Assertions.assertNotNull(grade90.find().iterator().tryNext());

        student.update(new UpdateOptions()
                .arrayFilter(lt("elem.marks", 90).not()),
                inc("grades.$[elem].marks", 5));

        Assertions.assertNull(grade90.find().iterator().tryNext());
        Assertions.assertNotNull(datastore.find(Student.class)
                .filter(eq("_id", 1L),
                        eq("grades.marks", 95))
                .find().iterator()
                .tryNext());

    }

    @Test
    public void testArrayFilterWithSeveralConditions() {
        // The server takes one array filter per identifier, so both conditions on elem go in one filter.
        UpdateOptions options = new UpdateOptions().arrayFilter(gte("elem.marks", 80), lt("elem.marks", 90).not(),
                gte("elem.weight", 2));
        Assertions.assertEquals(List.of(new Document("elem.marks", new Document("$gte", 80).append("$not", new Document("$lt", 90)))
                .append("elem.weight", new Document("$gte", 2))), options.getArrayFilters());
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> new UpdateOptions().arrayFilter(gte("elem.marks", 80), gte("elem.marks", 85)));

        Datastore datastore = getDs();
        datastore.save(new Student(2L, new Grade(80, singletonMap("name", "Homework")),
                new Grade(85, singletonMap("name", "Quiz")), new Grade(95, singletonMap("name", "Test"))));
        datastore.find(Student.class).filter(eq("_id", 2L))
                .update(new UpdateOptions().arrayFilter(gte("elem.marks", 80), lt("elem.marks", 90)),
                        inc("grades.$[elem].marks", 1));
        for (int marks : List.of(81, 86, 95)) {
            Assertions.assertNotNull(datastore.find(Student.class).filter(eq("_id", 2L), eq("grades.marks", marks)).find().first(),
                    "marks " + marks);
        }
    }
}
