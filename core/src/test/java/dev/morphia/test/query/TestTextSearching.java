package dev.morphia.test.query;

import java.util.List;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Field;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Index;
import dev.morphia.annotations.Indexes;
import dev.morphia.query.FindOptions;
import dev.morphia.query.Meta;
import dev.morphia.test.TestBase;
import dev.morphia.utils.IndexType;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;

import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.text;
import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class TestTextSearching extends TestBase {
    @Test
    public void testTextSearch() {
        getMapper().map(Greeting.class);
        getDs().ensureIndexes();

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

        List<Greeting> good = getDs().find(Greeting.class)
                .filter(text("good"))
                .iterator(new FindOptions().sort(ascending("_id")))
                .toList();
        assertEquals(4, good.size());
        assertEquals("good morning", good.get(0).value);
        assertEquals("good afternoon", good.get(1).value);
        assertEquals("good night", good.get(2).value);
        assertEquals("good riddance", good.get(3).value);

        good = getDs().find(Greeting.class)
                .filter(text("good")
                        .language("english"))
                .iterator(new FindOptions().sort(ascending("_id")))
                .toList();
        assertEquals(4, good.size());
        assertEquals("good morning", good.get(0).value);
        assertEquals("good afternoon", good.get(1).value);
        assertEquals("good night", good.get(2).value);
        assertEquals("good riddance", good.get(3).value);

        assertEquals(1, getDs().find(Greeting.class)
                .filter(text("riddance"))
                .iterator().toList().size());
        assertEquals(1, getDs().find(Greeting.class)
                .filter(text("noches")
                        .language("spanish"))
                .iterator().toList().size());
        assertEquals(1, getDs().find(Greeting.class)
                .filter(text("Tag"))
                .iterator().toList().size());
    }

    @Test
    public void testTextSearchSorting() {
        getMapper().map(Book.class);
        getDs().ensureIndexes();

        getDs().save(asList(new Book("The Banquet", "Dante"),
                new Book("Divine Comedy", "Dante"),
                new Book("Eclogues", "Dante"),
                new Book("The Odyssey", "Homer"),
                new Book("Iliad", "Homer")));

        List<Book> books = getDs().find(Book.class)
                .filter(text("Dante Comedy"))
                .iterator(new FindOptions().sort(Meta.textScore("score")))
                .toList();
        assertEquals(3, books.size());
        assertEquals("Divine Comedy", books.get(0).title);
    }

    @Test
    public void testTextSearchValidationFailed() {
        getMapper().map(Book.class);
        getDs().ensureIndexes();

        getDs().save(asList(new Book("The Banquet", "Dante"),
                new Book("Divine Comedy", "Dante"),
                new Book("Eclogues", "Dante"),
                new Book("The Odyssey", "Homer"),
                new Book("Iliad", "Homer")));

        List<Book> books = getDs().find(Book.class)
                .filter(text("Dante"))
                .iterator(new FindOptions().sort(Meta.textScore("score")))
                .toList();
        assertEquals(3, books.size());
        assertEquals("Dante", books.get(0).author);
    }

    @Test
    public void testTextSearchWithMeta() {
        getMapper().map(Book.class);
        getDs().ensureIndexes();

        getDs().save(asList(new Book("The Banquet", "Dante"),
                new Book("Divine Comedy", "Dante"),
                new Book("Eclogues", "Dante"),
                new Book("The Odyssey", "Homer"),
                new Book("Iliad", "Homer")));

        List<Book> books = getDs().find(Book.class)
                .filter(text("Dante"))
                .iterator(new FindOptions().sort(Meta.textScore("score")))
                .toList();
        assertEquals(3, books.size());
        for (Book book : books) {
            assertEquals("Dante", book.author);
        }
    }

    @Entity
    @Indexes(@Index(fields = @Field(value = "$**", type = IndexType.TEXT)))
    private static class Book {
        @Id
        private ObjectId id;
        private String title;
        private String author;

        Book() {
        }

        private Book(String title, String author) {
            this.author = author;
            this.title = title;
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
