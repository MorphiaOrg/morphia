package dev.morphia.test.query;

import java.util.List;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Field;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Index;
import dev.morphia.annotations.Indexes;
import dev.morphia.mapping.IndexType;
import dev.morphia.query.FindOptions;
import dev.morphia.query.Meta;
import dev.morphia.query.Sort;
import dev.morphia.test.TestBase;
import dev.morphia.test.models.Book;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.text;
import static java.util.Arrays.asList;

public class TestTextSearching extends TestBase {
    @Test
    public void testTextSearch() {
        getMapper().map(Greeting.class);
        getDs().applyIndexes();

        getDs().save(new Greeting("good morning", "english"));
        getDs().save(new Greeting("good afternoon", "english"));
        getDs().save(new Greeting("good night", "english"));
        getDs().save(new Greeting("good riddance", "english"));

        getDs().save(new Greeting("guten Morgen", "german"));
        getDs().save(new Greeting("guten Tag", "german"));
        getDs().save(new Greeting("gute Nacht", "german"));

        getDs().save(new Greeting("buenos días", "spanish"));
        getDs().save(new Greeting("buenas tardes", "spanish"));
        getDs().save(new Greeting("buenos noches", "spanish"));

        List<Greeting> good = getDs().find(Greeting.class, new FindOptions().sort(ascending("_id")))
                .filter(text("good"))
                .iterator()
                .toList();
        Assertions.assertEquals(4, good.size());
        Assertions.assertEquals("good morning", good.get(0).value);
        Assertions.assertEquals("good afternoon", good.get(1).value);
        Assertions.assertEquals("good night", good.get(2).value);
        Assertions.assertEquals("good riddance", good.get(3).value);

        good = getDs().find(Greeting.class, new FindOptions().sort(ascending("_id")))
                .filter(text("good")
                        .language("english"))
                .iterator()
                .toList();
        Assertions.assertEquals(4, good.size());
        Assertions.assertEquals("good morning", good.get(0).value);
        Assertions.assertEquals("good afternoon", good.get(1).value);
        Assertions.assertEquals("good night", good.get(2).value);
        Assertions.assertEquals("good riddance", good.get(3).value);

        Assertions.assertEquals(1, getDs().find(Greeting.class)
                .filter(text("riddance"))
                .iterator().toList().size());
        Assertions.assertEquals(1, getDs().find(Greeting.class)
                .filter(text("noches")
                        .language("spanish"))
                .iterator().toList().size());
        Assertions.assertEquals(1, getDs().find(Greeting.class)
                .filter(text("Tag"))
                .iterator().toList().size());
    }

    @Test
    public void testTextSearchSorting() {
        getMapper().map(Book.class);
        getDs().applyIndexes();

        getDs().save(asList(new Book("The Banquet", "Dante"),
                new Book("Divine Comedy", "Dante"),
                new Book("Eclogues", "Dante"),
                new Book("The Odyssey", "Homer"),
                new Book("Iliad", "Homer")));

        List<Book> books = getDs().find(Book.class,
                new FindOptions().sort(Meta.textScore("score")))
                .filter(text("Dante Comedy"))
                .iterator()
                .toList();
        Assertions.assertEquals(3, books.size());
        Assertions.assertEquals("Divine Comedy", books.get(0).title);
    }

    @Test
    public void testSortByMetaWithoutProjectingIt() {
        getMapper().map(Book.class);
        getDs().applyIndexes();

        getDs().save(asList(new Book("The Banquet", "Dante"),
                new Book("Divine Comedy", "Dante"),
                new Book("Eclogues", "Dante"),
                new Book("The Odyssey", "Homer"),
                new Book("Iliad", "Homer")));

        // The metadata sorts beside another key, in the order given, and isn't projected.
        FindOptions options = new FindOptions().sort(ascending("authorString"), Sort.meta(Meta.textScore("score")));
        Assertions.assertNull(options.projection().map(getMapper(), Book.class));
        List<Book> books = getDs().find(Book.class, options)
                .filter(text("Dante Comedy"))
                .iterator()
                .toList();
        Assertions.assertEquals(3, books.size());
        Assertions.assertEquals("Divine Comedy", books.get(0).title);
    }

    @Test
    public void testMetaSortIsFindOnly() {
        // The aggregation and update codecs write a sort's order as a number, which a $meta sort has none of.
        Assertions.assertThrows(UnsupportedOperationException.class, () -> Sort.meta(Meta.textScore("score")).getOrder());
        Assertions.assertEquals(new Document("$meta", "textScore"), Sort.meta(Meta.textScore("score")).getValue());
    }

    @Test
    public void testTextSearchValidationFailed() {
        getMapper().map(Book.class);
        getDs().applyIndexes();

        getDs().save(asList(new Book("The Banquet", "Dante"),
                new Book("Divine Comedy", "Dante"),
                new Book("Eclogues", "Dante"),
                new Book("The Odyssey", "Homer"),
                new Book("Iliad", "Homer")));

        List<Book> books = getDs().find(Book.class,
                new FindOptions().sort(Meta.textScore("score")))
                .filter(text("Dante"))
                .iterator()
                .toList();
        Assertions.assertEquals(3, books.size());
        Assertions.assertEquals("Dante", books.get(0).authorString);
    }

    @Test
    public void testTextSearchWithMeta() {
        getMapper().map(Book.class);
        getDs().applyIndexes();

        getDs().save(asList(new Book("The Banquet", "Dante"),
                new Book("Divine Comedy", "Dante"),
                new Book("Eclogues", "Dante"),
                new Book("The Odyssey", "Homer"),
                new Book("Iliad", "Homer")));

        List<Book> books = getDs().find(Book.class,
                new FindOptions().sort(Meta.textScore("score")))
                .filter(text("Dante"))
                .iterator()
                .toList();
        Assertions.assertEquals(3, books.size());
        for (Book book : books) {
            Assertions.assertEquals("Dante", book.authorString);
        }
    }

    @Entity
    @Indexes(@Index(fields = @Field(value = "$**", type = IndexType.TEXT)))
    private static class Greeting {
        @Id
        private ObjectId id;
        private String value;
        private String language;

        Greeting() {
        }

        private Greeting(String value, String language) {
            this.language = language;
            this.value = value;
        }
    }
}
