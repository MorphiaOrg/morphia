package dev.morphia.test.aggregation;

import java.util.List;
import java.util.function.Function;

import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.geojson.Point;
import com.mongodb.client.model.geojson.Position;

import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Reference;
import dev.morphia.query.ValidationException;
import dev.morphia.query.filters.Filter;
import dev.morphia.test.TestBase;
import dev.morphia.test.models.Author;
import dev.morphia.test.models.Book;
import dev.morphia.test.models.User;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.AccumulatorExpressions.first;
import static dev.morphia.aggregation.stages.AddFields.addFields;
import static dev.morphia.aggregation.stages.GeoNear.geoNear;
import static dev.morphia.aggregation.stages.GraphLookup.graphLookup;
import static dev.morphia.aggregation.stages.Group.group;
import static dev.morphia.aggregation.stages.Group.id;
import static dev.morphia.aggregation.stages.Lookup.lookup;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.RankFusion.rankFusion;
import static dev.morphia.aggregation.stages.ReplaceRoot.replaceRoot;
import static dev.morphia.aggregation.stages.UnionWith.unionWith;
import static dev.morphia.aggregation.stages.Unwind.unwind;
import static dev.morphia.aggregation.stages.VectorSearch.vectorSearch;
import static dev.morphia.query.filters.Filters.and;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.gt;
import static dev.morphia.query.filters.Filters.gte;
import static dev.morphia.query.filters.Filters.lt;
import static dev.morphia.query.filters.Filters.or;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * An aggregation maps the field names in its filters to their stored names while its documents still have the entity's shape.
 * {@code Book.title} is stored as {@code name}.
 */
public class TestFilterMapping extends TestBase {
    @Test
    public void testSameFieldFilters() {
        getDatabase().getCollection(getMapper().getEntityModel(User.class).collectionName()).insertMany(List.of(
                Document.parse("{_id: 1, tags: ['red'], age: 5}"),
                Document.parse("{_id: 2, tags: ['blue'], age: 60}"),
                Document.parse("{_id: 3, tags: ['red', 'blue'], age: 200}")));

        assertSameFieldFilters(filters -> ids(match(filters)));
    }

    @Test
    public void testSameFieldGeoNearQuery() {
        var collection = getDatabase().getCollection(getMapper().getEntityModel(User.class).collectionName());
        collection.createIndex(Indexes.geo2dsphere("location"));
        collection.insertMany(List.of(
                Document.parse("{_id: 1, location: [1, 1], tags: ['red'], age: 5}"),
                Document.parse("{_id: 2, location: [1, 1], tags: ['blue'], age: 60}"),
                Document.parse("{_id: 3, location: [1, 1], tags: ['red', 'blue'], age: 200}")));

        assertSameFieldFilters(filters -> ids(geoNear(new Point(new Position(1, 1))).distanceField("distance").query(filters)));
    }

    @Test
    public void testSameFieldGraphLookupRestriction() {
        getDatabase().getCollection(getMapper().getEntityModel(User.class).collectionName()).insertOne(Document.parse("{_id: 0}"));
        getDatabase().getCollection("nodes").insertMany(List.of(
                Document.parse("{_id: 1, root: 0, tags: ['red'], age: 5}"),
                Document.parse("{_id: 2, root: 0, tags: ['blue'], age: 60}"),
                Document.parse("{_id: 3, root: 0, tags: ['red', 'blue'], age: 200}")));

        assertSameFieldFilters(filters -> ids(
                graphLookup("nodes").startWith("$_id").connectFromField("_id").connectToField("root").as("found").restrict(filters),
                unwind("found"),
                replaceRoot("$found")));
    }

    private void assertSameFieldFilters(Function<Filter[], List<Integer>> ids) {
        assertEquals(List.of(3), ids.apply(new Filter[] { eq("tags", "red"), eq("tags", "blue") }));
        assertEquals(List.of(3), ids.apply(new Filter[] { gt("age", 100), gt("age", 50) }));
        assertEquals(List.of(1), ids.apply(new Filter[] { eq("age", 5), gt("age", 3) }));
    }

    private List<Integer> ids(Stage... stages) {
        return getDs().aggregate(User.class, Document.class).pipeline(stages).toList().stream()
                .map(document -> document.getInteger("_id"))
                .sorted()
                .toList();
    }

    @Test
    public void testMatchFilters() {
        // names that aren't entity fields, such as "rating", are sent as given
        assertEquals(List.of(Document.parse("""
                { $match: { name: { $gte: 'Dune' }, $or: [ { name: 'Emma' }, { name: { $lt: 'Kim' } } ], rating: { $gt: 3 } } }""")),
                pipeline(match(gte("title", "Dune"), or(eq("title", "Emma"), lt("title", "Kim")), gt("rating", 3))));
    }

    @Test
    public void testGeoNearQuery() {
        Document stage = pipeline(geoNear(new double[] { 1, 2 }).distanceField("distance").query(gte("title", "Dune"))).get(0);

        assertEquals(Document.parse("{ name: { $gte: 'Dune' } }"), stage.get("$geoNear", Document.class).get("query"));
    }

    @Test
    public void testStagesKeepingTheShape() {
        // $addFields keeps the stored fields, so a later $match still maps
        assertEquals(Document.parse("{ $match: { name: { $gte: 'Dune' } } }"),
                pipeline(addFields().field("rating", 5), match(gte("title", "Dune"))).get(1));
    }

    @Test
    public void testStagesChangingTheShape() {
        // after $group or $project, "title" is a name the pipeline made, not the entity's field
        assertEquals(Document.parse("{ $match: { title: { $gte: 'Dune' } } }"),
                pipeline(group(id("$author")).field("title", first("$name")), match(gte("title", "Dune"))).get(1));
        assertEquals(Document.parse("{ $match: { title: 'Dune' } }"),
                pipeline(project().include("title", "$name"), match(gte("rating", 3)), match(eq("title", "Dune"))).get(2));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testShapeChangesAcrossPipelineCalls() {
        AggregationImpl<Book> aggregation = (AggregationImpl<Book>) getDs().aggregate(Book.class)
                .pipeline(match(eq("title", "Dune")), project().include("title", "$name"));
        aggregation.pipeline(addFields().field("rating", 5), match(eq("title", "Dune")));

        List<Document> pipeline = aggregation.pipeline();
        assertEquals(Document.parse("{ $match: { name: 'Dune' } }"), pipeline.get(0));
        assertEquals(Document.parse("{ $match: { title: 'Dune' } }"), pipeline.get(3));
    }

    @Test
    public void testLookup() {
        // a $lookup into a new field keeps the entity's shape
        assertEquals(Document.parse("{ $match: { name: 'Dune' } }"),
                pipeline(lookup("authors").localField("author").foreignField("_id").as("authors"), match(eq("title", "Dune"))).get(1));
        // one written over the @Reference property replaces it with the authors, so "author.name" is a path into them
        assertEquals(Document.parse("{ $match: { 'author.name': 'Herbert', title: 'Dune' } }"),
                pipeline(lookup("authors").localField("author").foreignField("_id").as("author"),
                        match(eq("author.name", "Herbert"), eq("title", "Dune"))).get(1));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testLookupOverSubtypeProperty() {
        // filters resolve names against mapped subtypes, so a $lookup over a subtype's @Reference property ends mapping too
        getMapper().map(Shelf.class, AuthorShelf.class);
        AggregationImpl<Shelf> aggregation = (AggregationImpl<Shelf>) getDs().aggregate(Shelf.class)
                .pipeline(lookup("authors").localField("owner").foreignField("_id").as("owner"), match(gt("owner.age", 40)));

        assertEquals(Document.parse("{ $match: { 'owner.age': { $gt: 40 } } }"), aggregation.pipeline().get(1));
    }

    @Test
    public void testPathThroughReference() {
        // as in a query: Book.author is a @Reference, so its fields aren't in the book's document
        assertThrows(ValidationException.class, () -> pipeline(match(gt("author.age", 40))));
    }

    @Test
    public void testUnionWith() {
        // the other collection's documents can have any shape
        assertEquals(Document.parse("{ $match: { title: 'Dune' } }"),
                pipeline(unionWith("other", project().include("title", "$name")), match(eq("title", "Dune"))).get(1));
    }

    @Test
    public void testFusionInputPipelines() {
        List<Document> pipeline = pipeline(rankFusion()
                .pipeline("near", geoNear(new double[] { 1, 2 }).distanceField("distance").query(eq("title", "Emma")))
                .pipeline("vector", vectorSearch("vector_index", "embedding", 10)
                        .queryVector(0.5, 1.0)
                        .filter(or(and(eq("title", "Emma"), gt("rating", 3)), eq("title", "Kim")))
                        .parentFilter(eq("title", "Dune"))),
                match(eq("title", "Dune")));

        Document pipelines = pipeline.get(0).get("$rankFusion", Document.class).get("input", Document.class).get("pipelines",
                Document.class);
        assertEquals(new Document("name", "Emma"),
                pipelines.getList("near", Document.class).get(0).get("$geoNear", Document.class).get("query"));
        Document vectorSearch = pipelines.getList("vector", Document.class).get(0).get("$vectorSearch", Document.class);
        assertEquals(Document.parse("{ $or: [ { $and: [ { name: 'Emma' }, { rating: { $gt: 3 } } ] }, { name: 'Kim' } ] }"),
                vectorSearch.get("filter"));
        assertEquals(new Document("name", "Dune"), vectorSearch.get("parentFilter"));
        // a fusion stage returns the collection's documents
        assertEquals(Document.parse("{ $match: { name: 'Dune' } }"), pipeline.get(1));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testCollectionAggregation() {
        // without an entity type there's nothing to map
        AggregationImpl<Document> aggregation = (AggregationImpl<Document>) getDs()
                .aggregate(aggregationOptions().collection("books"))
                .pipeline(match(gte("title", "Dune")));

        assertEquals(Document.parse("{ $match: { title: { $gte: 'Dune' } } }"), aggregation.pipeline().get(0));
    }

    @SuppressWarnings("unchecked")
    private List<Document> pipeline(Stage... stages) {
        return ((AggregationImpl<Book>) getDs().aggregate(Book.class).pipeline(stages)).pipeline();
    }

    @Entity("shelves")
    private static class Shelf {
        @Id
        private ObjectId id;
    }

    @Entity("shelves")
    private static class AuthorShelf extends Shelf {
        @Reference
        private Author owner;
    }
}
