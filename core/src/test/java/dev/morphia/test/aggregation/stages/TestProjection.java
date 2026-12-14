package dev.morphia.test.aggregation.stages;

import java.util.List;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.query.MorphiaCursor;
import dev.morphia.test.aggregation.AggregationTest;
import dev.morphia.test.aggregation.model.Book;
import dev.morphia.test.aggregation.model.ProjectedBook;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.stages.Projection.project;
import static org.bson.Document.parse;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class TestProjection extends AggregationTest {
    @Test
    public void testProjection() {

        insert("books", List.of(
                parse("{'_id' : 1, title: 'abc123', isbn: '0001122223334', author: { last: 'zzz', first: 'aaa' }, copies: 5,\n"
                        + "  lastModified: '2016-07-28'}")));
        Aggregation<Book> pipeline = getDs().aggregate(Book.class)
                .project(project()
                        .include("title")
                        .include("author"));
        MorphiaCursor<ProjectedBook> aggregate = pipeline.execute(ProjectedBook.class);
        assertEquals(new ProjectedBook(1, "abc123", "zzz", "aaa"), aggregate.next());

        pipeline = getDs().aggregate(Book.class)
                .project(project()
                        .suppressId()
                        .include("title")
                        .include("author"));
        aggregate = pipeline.execute(ProjectedBook.class);

        assertEquals(new ProjectedBook(null, "abc123", "zzz", "aaa"), aggregate.next());

        pipeline = getDs().aggregate(Book.class)
                .project(project()
                        .exclude("lastModified"));
        final MorphiaCursor<Document> docAgg = pipeline.execute(Document.class);

        assertEquals(parse("{'_id' : 1, title: 'abc123', isbn: '0001122223334', author: { last: 'zzz', first: 'aaa' }, copies: 5}"),
                docAgg.next());
    }

}
