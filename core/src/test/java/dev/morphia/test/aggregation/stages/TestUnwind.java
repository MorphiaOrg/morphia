package dev.morphia.test.aggregation.stages;

import java.time.format.DateTimeFormatter;
import java.util.Iterator;

import dev.morphia.test.aggregation.AggregationTest;
import dev.morphia.test.models.User;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Unwind.unwind;
import static java.time.LocalDate.parse;
import static java.time.format.DateTimeFormatter.ofPattern;
import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class TestUnwind extends AggregationTest {
    @Test
    public void testUnwind() {
        DateTimeFormatter format = ofPattern("yyyy-MM-dd");
        getDs().save(asList(new User("jane", parse("2011-03-02", format), "golf", "racquetball"),
                new User("joe", parse("2012-07-02", format), "tennis", "golf", "swimming"),
                new User("john", parse("2012-07-02", format))));

        Iterator<User> aggregate = getDs().aggregate(User.class)
                .project(project()
                        .include("name")
                        .include("joined")
                        .include("likes"))
                .unwind(unwind("likes"))
                .execute(User.class);
        int count = 0;
        while (aggregate.hasNext()) {
            User user = aggregate.next();
            switch (count) {
                case 0:
                    assertEquals("jane", user.name);
                    assertEquals("golf", user.likes.get(0));
                    break;
                case 1:
                    assertEquals("jane", user.name);
                    assertEquals("racquetball", user.likes.get(0));
                    break;
                case 2:
                    assertEquals("joe", user.name);
                    assertEquals("tennis", user.likes.get(0));
                    break;
                case 3:
                    assertEquals("joe", user.name);
                    assertEquals("golf", user.likes.get(0));
                    break;
                case 4:
                    assertEquals("joe", user.name);
                    assertEquals("swimming", user.likes.get(0));
                    break;
                default:
                    Assertions.fail("Should only find 5 elements");
            }
            count++;
        }

        aggregate = getDs().aggregate(User.class)
                .project(project()
                        .include("name")
                        .include("joined")
                        .include("likes"))
                .unwind(unwind("likes")
                        .preserveNullAndEmptyArrays(true))
                .execute(User.class);
        count = 0;
        while (aggregate.hasNext()) {
            User user = aggregate.next();
            switch (count) {
                case 0:
                    assertEquals("jane", user.name);
                    assertEquals("golf", user.likes.get(0));
                    break;
                case 1:
                    assertEquals("jane", user.name);
                    assertEquals("racquetball", user.likes.get(0));
                    break;
                case 2:
                    assertEquals("joe", user.name);
                    assertEquals("tennis", user.likes.get(0));
                    break;
                case 3:
                    assertEquals("joe", user.name);
                    assertEquals("golf", user.likes.get(0));
                    break;
                case 4:
                    assertEquals("joe", user.name);
                    assertEquals("swimming", user.likes.get(0));
                    break;
                case 5:
                    assertEquals("john", user.name);
                    Assertions.assertNull(user.likes);
                    break;
                default:
                    Assertions.fail("Should only find 6 elements");
            }
            count++;
        }
    }

}
