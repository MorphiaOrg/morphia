package dev.morphia.test.aggregation.stages;

import java.util.ArrayList;
import java.util.List;

import dev.morphia.aggregation.stages.Fill.Method;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.MathExpressions.add;
import static dev.morphia.aggregation.expressions.SystemVariables.KEEP;
import static dev.morphia.aggregation.expressions.SystemVariables.PRUNE;
import static dev.morphia.aggregation.expressions.SystemVariables.ROOT;
import static dev.morphia.aggregation.expressions.VariableExpressions.let;
import static dev.morphia.aggregation.stages.Fill.fill;
import static dev.morphia.aggregation.stages.Limit.limit;
import static dev.morphia.aggregation.stages.Merge.merge;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Redact.redact;
import static dev.morphia.aggregation.stages.ReplaceRoot.replaceRoot;
import static dev.morphia.aggregation.stages.Set.set;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.Sort.ascending;
import static org.bson.Document.parse;

/**
 * Builders that used to take only an expression, given a system variable or a field reference instead. The
 * {@code SystemVariables} constants are strings in 3.0, so these builders have to take a plain value to accept one.
 */
public class TestObjectArguments extends TestBase {
    @BeforeEach
    public void seed() {
        getDatabase().getCollection("items").insertMany(List.of(
                parse("{ _id: 1, team: 'a', score: 5 }"),
                parse("{ _id: 2, team: 'a' }"),
                parse("{ _id: 3, team: 'b', score: 7 }")));
    }

    @Test
    public void replaceRootFieldFromASystemVariable() {
        assertDocumentListEquals(List.of(
                parse("{ original: { _id: 1, team: 'a', score: 5 }, team: 'a' }"),
                parse("{ original: { _id: 2, team: 'a' }, team: 'a' }"),
                parse("{ original: { _id: 3, team: 'b', score: 7 }, team: 'b' }")),
                items(sort().ascending("_id"), replaceRoot().field("original", ROOT).field("team", "$team")));
    }

    @Test
    public void redactFromASystemVariable() {
        assertDocumentListEquals(List.of(
                parse("{ _id: 1, team: 'a', score: 5 }"),
                parse("{ _id: 2, team: 'a' }"),
                parse("{ _id: 3, team: 'b', score: 7 }")),
                items(sort().ascending("_id"), redact(KEEP)));
        assertDocumentListEquals(List.of(), items(redact(PRUNE)));
    }

    @Test
    public void mergeLetFromASystemVariable() {
        getDatabase().getCollection("merged").insertOne(parse("{ _id: 1, team: 'old' }"));

        items(merge("merged").on("_id").let("incoming", ROOT).whenMatched(set().field("team", "$$incoming.team")));

        assertDocumentListEquals(List.of(
                parse("{ _id: 1, team: 'a' }"),
                parse("{ _id: 2, team: 'a' }"),
                parse("{ _id: 3, team: 'b', score: 7 }")),
                getDatabase().getCollection("merged").find().sort(parse("{ _id: 1 }")).into(new ArrayList<>()));
    }

    @Test
    public void fillPartitionByFromAFieldReference() {
        assertDocumentListEquals(List.of(
                parse("{ _id: 1, team: 'a', score: 5 }"),
                parse("{ _id: 2, team: 'a', score: 5 }"),
                parse("{ _id: 3, team: 'b', score: 7 }")),
                items(fill().sortBy(ascending("_id")).partitionBy("$team").field("score", Method.LOCF),
                        sort().ascending("_id")));
    }

    @Test
    public void letInFromAVariableReference() {
        assertDocumentListEquals(List.of(parse("{ _id: 1, next: 6 }")),
                items(sort().ascending("_id"), limit(1),
                        project().include("next", let("$$next").variable("next", add("$score", 1)))));
    }

    private List<Document> items(Stage... stages) {
        return getDs().aggregate(aggregationOptions().collection("items")).pipeline(stages).toList();
    }
}
