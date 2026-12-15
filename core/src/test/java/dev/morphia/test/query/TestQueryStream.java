package dev.morphia.test.query;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.query.FindOptions;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * The cursor of a {@link Stream} of a query, which the driver closes of its own accord only once the cursor is exhausted.
 *
 * @see <a href="https://github.com/MorphiaOrg/morphia/issues/4842">#4842</a>
 */
@Tag("query")
public class TestQueryStream extends TestBase {
    @Test
    public void closingTheStreamClosesItsCursor() {
        getMapper().map(Numbered.class);
        List<Numbered> numbers = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            numbers.add(new Numbered(i));
        }
        getDs().save(numbers);

        // more documents than one batch, so the server keeps the cursor after the first element
        Stream<Numbered> stream = getDs().find(Numbered.class, new FindOptions().batchSize(2)).stream();
        Optional<Numbered> first = stream.findFirst();

        Assertions.assertTrue(first.isPresent());
        Assertions.assertEquals(1, idleCursors(), "the query holds its cursor while the stream is open");

        stream.close();

        Assertions.assertEquals(0, idleCursors(), "closing the stream closes the cursor of the query");
    }

    /**
     * @return the number of cursors the server holds for the collection of {@link Numbered}
     */
    private int idleCursors() {
        String namespace = getDatabase().getName() + "." + getMapper().getEntityModel(Numbered.class).collectionName();
        List<Document> pipeline = List.of(
                new Document("$currentOp", new Document("idleCursors", true).append("allUsers", true)),
                new Document("$match", new Document("type", "idleCursor").append("ns", namespace)));
        return getMongoClient().getDatabase("admin")
                .aggregate(pipeline)
                .into(new ArrayList<>())
                .size();
    }

    @Entity
    private static class Numbered {
        @Id
        private int id;

        private Numbered() {
        }

        private Numbered(int id) {
            this.id = id;
        }
    }
}
