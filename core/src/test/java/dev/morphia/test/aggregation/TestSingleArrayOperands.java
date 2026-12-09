package dev.morphia.test.aggregation;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.ArrayExpressions.array;
import static dev.morphia.aggregation.expressions.ArrayExpressions.concatArrays;
import static dev.morphia.aggregation.expressions.Expressions.literal;
import static dev.morphia.aggregation.expressions.SetExpressions.setUnion;
import static dev.morphia.aggregation.stages.AutoBucket.autoBucket;
import static dev.morphia.aggregation.stages.Group.group;
import static dev.morphia.aggregation.stages.Group.id;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.query.Sort.ascending;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@code concatArrays()} and {@code setUnion()} given one operand: as a window function or a {@code $group} accumulator the server
 * reads an array of it as an array of arrays, so Morphia writes it as itself there (#4750); as an expression it stays one array
 * among the arrays.
 */
public class TestSingleArrayOperands extends TestBase {
    @BeforeEach
    public void seed() {
        getDatabase().getCollection("genres").insertMany(List.of(
                new Document("_id", 1).append("year", 1).append("g", List.of("a", "b")),
                new Document("_id", 2).append("year", 1).append("g", List.of("b", "c"))));
    }

    @Test
    public void windowFunctionsCombineTheArraysThemselves() {
        checkMinServerVersion(ServerVersion.V8_1);
        List<Document> results = getDs().aggregate(aggregationOptions().collection("genres"))
                .pipeline(setWindowFields().sortBy(ascending("_id"))
                        .output(output("concatenated").operator(concatArrays("$g")).window().documents("unbounded", "current"),
                                output("union").operator(setUnion("$g")).window().documents("unbounded", "current")))
                .toList();
        Document second = results.get(1);
        assertEquals(List.of("a", "b", "b", "c"), second.getList("concatenated", String.class));
        assertEquals(Set.of("a", "b", "c"), new HashSet<>(second.getList("union", String.class)));
    }

    @Test
    public void groupAccumulatorsCombineTheArraysThemselves() {
        checkMinServerVersion(ServerVersion.V8_1);
        Document grouped = getDs().aggregate(aggregationOptions().collection("genres"))
                .pipeline(group(id("$year")).field("concatenated", concatArrays("$g")).field("union", setUnion("$g")))
                .toList().get(0);
        assertEquals(Set.of("a", "b", "c"), new HashSet<>(grouped.getList("union", String.class)));
        assertEquals(4, grouped.getList("concatenated", String.class).size());
    }

    @Test
    public void bucketOutputsCombineTheArraysThemselves() {
        checkMinServerVersion(ServerVersion.V8_1);
        Document bucket = getDs().aggregate(aggregationOptions().collection("genres"))
                .pipeline(autoBucket().groupBy("$year").buckets(1).outputField("union", setUnion("$g")))
                .toList().get(0);
        assertEquals(Set.of("a", "b", "c"), new HashSet<>(bucket.getList("union", String.class)));
    }

    @Test
    public void anArrayLiteralIsTheArrayAccumulated() {
        checkMinServerVersion(ServerVersion.V8_1);
        List<Document> windowed = getDs().aggregate(aggregationOptions().collection("genres"))
                .pipeline(setWindowFields().sortBy(ascending("_id"))
                        .output(output("concatenated").operator(concatArrays(array("x", "y"))).window().documents("unbounded",
                                "current")))
                .toList();
        assertEquals(List.of("x", "y", "x", "y"), windowed.get(1).getList("concatenated", String.class));
        // A $group accumulator rejects an array operand; a constant array goes through $literal.
        Document grouped = getDs().aggregate(aggregationOptions().collection("genres"))
                .pipeline(group(id("$year")).field("union", setUnion(literal(List.of("x", "y")))))
                .toList().get(0);
        assertEquals(Set.of("x", "y"), new HashSet<>(grouped.getList("union", String.class)));
    }

    @Test
    public void anArrayLiteralIsStillOneArray() {
        Document projected = getDs().aggregate(aggregationOptions().collection("genres"))
                .pipeline(project().suppressId().include("literal", concatArrays(array("x", "y"))).include("union",
                        setUnion(array("x", "x"))))
                .toList().get(0);
        assertEquals(List.of("x", "y"), projected.getList("literal", String.class));
        assertEquals(List.of("x"), projected.getList("union", String.class));
    }

    @Test
    public void aJavaArrayOrIterableIsStillOneArray() {
        Iterable<String> iterable = () -> List.of("x", "y").iterator();
        Document projected = getDs().aggregate(aggregationOptions().collection("genres"))
                .pipeline(project().suppressId().include("array", concatArrays(new String[] { "x", "y" }))
                        .include("set", setUnion(Set.of("x"))).include("iterable", concatArrays(iterable)))
                .toList().get(0);
        assertEquals(List.of("x", "y"), projected.getList("array", String.class));
        assertEquals(List.of("x"), projected.getList("set", String.class));
        assertEquals(List.of("x", "y"), projected.getList("iterable", String.class));
    }
}
