package dev.morphia.test.aggregation.stages;

import java.time.LocalDate;

import com.mongodb.client.model.Collation;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationOptions;
import dev.morphia.test.aggregation.AggregationTest;
import dev.morphia.test.models.User;

import org.junit.jupiter.api.Test;

import static com.mongodb.client.model.CollationStrength.SECONDARY;
import static dev.morphia.query.filters.Filters.eq;
import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class TestCollation extends AggregationTest {
    @Test
    public void testCollation() {
        getDs().save(asList(new User("john doe", LocalDate.now()), new User("John Doe", LocalDate.now())));

        Aggregation<User> pipeline = getDs()
                .aggregate(User.class)
                .match(eq("name", "john doe"));
        assertEquals(1, countResults(pipeline.execute(User.class)));

        assertEquals(2,
                countResults(pipeline.execute(User.class,
                        new AggregationOptions()
                                .collation(Collation.builder()
                                        .locale("en")
                                        .collationStrength(SECONDARY)
                                        .build()))));
    }

}
