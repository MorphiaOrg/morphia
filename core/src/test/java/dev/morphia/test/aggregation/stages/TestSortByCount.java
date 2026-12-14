package dev.morphia.test.aggregation.stages;

import java.util.Iterator;

import dev.morphia.test.aggregation.AggregationTest;
import dev.morphia.test.aggregation.model.Book;
import dev.morphia.test.aggregation.model.SortByCountResult;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.Expressions.field;
import static java.util.Arrays.asList;

public class TestSortByCount extends AggregationTest {
    @Test
    public void testSortByCount() {
        getDs().save(asList(new Book("The Banquet", "Dante", 2),
                new Book("Divine Comedy", "Dante", 1),
                new Book("Eclogues", "Dante", 2),
                new Book("The Odyssey", "Homer", 10),
                new Book("Iliad", "Homer", 10)));

        Iterator<SortByCountResult> aggregate = getDs().aggregate(Book.class)
                .sortByCount(field("author"))
                .execute(SortByCountResult.class);
        SortByCountResult result1 = aggregate.next();
        Assertions.assertEquals("Dante", result1.getId());
        Assertions.assertEquals(3, result1.getCount());

        SortByCountResult result2 = aggregate.next();
        Assertions.assertEquals("Homer", result2.getId());
        Assertions.assertEquals(2, result2.getCount());

    }

}
