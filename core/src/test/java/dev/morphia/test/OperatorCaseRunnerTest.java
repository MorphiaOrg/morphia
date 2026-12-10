package dev.morphia.test;

import java.util.ArrayList;
import java.util.List;

import dev.morphia.UpdateOptions;
import dev.morphia.aggregation.stages.Set;
import dev.morphia.query.FindOptions;
import dev.morphia.query.Sort;
import dev.morphia.query.filters.Filters;

import org.bson.BsonDocument;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;
import org.opentest4j.TestAbortedException;

import static dev.morphia.aggregation.expressions.ArrayExpressions.size;
import static dev.morphia.aggregation.expressions.ComparisonExpressions.gt;
import static dev.morphia.aggregation.expressions.MathExpressions.add;
import static dev.morphia.aggregation.expressions.MathExpressions.multiply;
import static dev.morphia.aggregation.expressions.MathExpressions.round;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.query.filters.Filters.expr;
import static dev.morphia.query.filters.Filters.ne;
import static dev.morphia.query.updates.UpdateOperators.inc;
import static dev.morphia.query.updates.UpdateOperators.max;
import static dev.morphia.query.updates.UpdateOperators.set;
import static dev.morphia.query.updates.UpdateOperators.unset;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class OperatorCaseRunnerTest extends TestBase {
    private static final OperatorCase ROUND = OperatorCase
            .of("/dev/morphia/test/runner/roundExpressionOperator/scenario.json");

    /** The $round example with a minimum server no test server meets, and a prelude that would leave a collection behind. */
    private static final OperatorCase NEWER_SERVER = OperatorCase.of("/dev/morphia/test/runner/newerServerOnly/scenario.json");

    private static final OperatorCase SORTED = OperatorCase.of("/dev/morphia/test/runner/sortedLimitedFind/scenario.json");

    /** A sample-dataset case whose command the server refuses even with no data: it names an undefined variable. */
    private static final OperatorCase DATASET_UNDEFINED = OperatorCase
            .of("/dev/morphia/test/runner/datasetUndefinedVariable/scenario.json");

    /** The same case, with a reviewed behavior skip in place of the dataset's own. */
    private static final OperatorCase DATASET_REVIEWED = OperatorCase.of("/dev/morphia/test/runner/datasetReviewedSkip/scenario.json");

    private final OperatorCaseRunner runner = new OperatorCaseRunner(this);

    @Test
    public void aDifferentOperationFailsSerialization() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.aggregate(ROUND, (aggregation) -> aggregation.pipeline(project().include("roundedValue",
                        round("$value", 2)))));
        assertTrue(failure.getMessage().contains("serialization differs"), failure.getMessage());
    }

    @Test
    public void anOlderServerStillChecksSerialization() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.aggregate(NEWER_SERVER, (aggregation) -> aggregation.pipeline(project().include("roundedValue",
                        round("$value", 2)))));
        assertTrue(failure.getMessage().contains("serialization differs"), failure.getMessage());
    }

    @Test
    public void anOlderServerSkipsTheRunOnceSerializationPasses() {
        assertThrows(TestAbortedException.class,
                () -> runner.aggregate(NEWER_SERVER, (aggregation) -> aggregation.pipeline(project().include("roundedValue",
                        round("$value", 1)))));
        List<String> collections = getDatabase().listCollectionNames().into(new ArrayList<>());
        assertFalse(collections.contains("samples"), "the case was seeded: " + collections);
        assertFalse(collections.contains("preludeTarget"), "the prelude ran: " + collections);
    }

    @Test
    public void aSampleDatasetCaseStillRunsMorphiasCommand() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.aggregate(DATASET_UNDEFINED,
                        (aggregation) -> aggregation.pipeline(project().include("rank", add("$$NOPE", 1)))));
        assertTrue(failure.getMessage().contains("the server rejects Morphia's command"), failure.getMessage());
    }

    @Test
    public void aReviewedBehaviorSkipRunsNothing() {
        runner.aggregate(DATASET_REVIEWED, (aggregation) -> aggregation.pipeline(project().include("rank", add("$$NOPE", 1))));
    }

    @Test
    public void stagesNamingAnotherDatabaseAreRejected() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.aggregate(OperatorCase.of(
                        "/dev/morphia/test/runner/crossDatabase/scenario.json"),
                        (aggregation) -> aggregation));
        assertTrue(failure.getMessage().contains("a stage naming another database"), failure.getMessage());
    }

    @Test
    public void anAlternativeNamingAnotherDatabaseIsRejected() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.aggregate(OperatorCase.of(
                        "/dev/morphia/test/runner/crossDatabaseAlternative/scenario.json"),
                        (aggregation) -> aggregation));
        assertTrue(failure.getMessage().contains("a stage naming another database"), failure.getMessage());
    }

    @Test
    public void onlyNamespaceArgumentsNameADatabase() {
        assertFalse(OperatorCaseRunner.namesADatabase(BsonDocument.parse("{$match: {db: 'sales'}}")));
        assertFalse(OperatorCaseRunner.namesADatabase(BsonDocument.parse("{$project: {db: 1}}")));
        assertFalse(OperatorCaseRunner.namesADatabase(BsonDocument.parse("{$out: 'copy'}")));
        assertTrue(OperatorCaseRunner.namesADatabase(BsonDocument.parse("{$out: {db: 'other', coll: 'copy'}}")));
        assertTrue(OperatorCaseRunner.namesADatabase(BsonDocument.parse("{$merge: {into: {db: 'other', coll: 'copy'}}}")));
        assertTrue(OperatorCaseRunner.namesADatabase(BsonDocument.parse("{$lookup: {from: {db: 'other', coll: 'c'}, as: 'x'}}")));
        assertTrue(OperatorCaseRunner.namesADatabase(
                BsonDocument.parse("{$facet: {a: [{$unionWith: {db: 'other', coll: 'c'}}]}}")));
        assertFalse(OperatorCaseRunner.namesADatabase(BsonDocument.parse("{$project: {x: {$literal: {$out: {db: 'sales'}}}}}")));
    }

    @Test
    public void resultsMustSatisfyThePrintedResults() {
        // mongosh prints a Long as Long("4"), so a stored Long cannot be the printed 4.
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.aggregate(OperatorCase.of(
                        "/dev/morphia/test/runner/printedMismatch/scenario.json"),
                        (aggregation) -> aggregation.pipeline(project().include("v"))));
        assertTrue(failure.getMessage().contains("results differ from the printed results at /0/v"), failure.getMessage());
    }

    @Test
    public void aWritesReadIsTheOneCompared() {
        // The page prints the whole collection after the update; with its read, that is what both sides return.
        runner.update(OperatorCase.of("/dev/morphia/test/runner/readAfterUpdate/scenario.json"),
                (query) -> query.filter(ne("grades", 100)), inc("grades.$[]", 10));
    }

    @Test
    public void thePreludeRunsBeforeTheAction() {
        // The prelude raised the score to 950, so $max with 870 leaves it; without the prelude it would be 870. Its
        // insert and its upsert name no _id, and both databases still hold the same players.
        runner.update(OperatorCase.of("/dev/morphia/test/runner/preludeBeforeUpdate/scenario.json"),
                (query) -> query.filter(Filters.eq("_id", 1)), max("highScore", 870));
    }

    @Test
    public void aPreludeWriteTheRunnerCannotRunIsNotSupported() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.update(OperatorCase.of("/dev/morphia/test/runner/unsupportedPrelude/scenario.json"),
                        (query) -> query.filter(Filters.eq("_id", 1)), max("highScore", 870)));
        assertTrue(failure.getMessage().contains("prelude write"), failure.getMessage());
    }

    @Test
    public void aWritesReadReplacesTheFiltersQuery() {
        // After the update the filter's $size has no array to read, so querying it again would fail; only the read runs.
        runner.update(OperatorCase.of("/dev/morphia/test/runner/readAfterUnset/scenario.json"),
                (query) -> query.filter(expr(gt(size("$tags"), 0))), unset("tags"));
    }

    @Test
    public void withoutAReadAnUpdateReturnsWhatItsFilterMatches() {
        // The same update without its read: the filter no longer matches the document whose grades reached 100.
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.update(OperatorCase.of("/dev/morphia/test/runner/filterAfterUpdate/scenario.json"),
                        (query) -> query.filter(ne("grades", 100)), inc("grades.$[]", 10)));
        assertTrue(failure.getMessage().contains("results differ from the documented results"), failure.getMessage());
    }

    @Test
    public void aFindsSortSkipAndLimitRunOnBothSides() {
        // Only the sort, then the skip, then the limit leave the 80: an unsorted or unlimited find returns others.
        runner.find(SORTED, (query) -> query.filter(Filters.gt("score", 65)),
                new FindOptions().sort(Sort.descending("score")).skip(1).limit(1));
    }

    @Test
    public void aMissingLimitFailsTheOptionsCheck() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.find(SORTED, (query) -> query.filter(Filters.gt("score", 65)),
                        new FindOptions().sort(Sort.descending("score")).skip(1)));
        assertTrue(failure.getMessage().contains("options differ"), failure.getMessage());
    }

    @Test
    public void aPipelineUpdateRunsOnBothSides() {
        runner.update(OperatorCase.of("/dev/morphia/test/runner/pipelineUpdate/scenario.json"),
                (query) -> query.filter(Filters.eq("_id", 1)), new UpdateOptions(),
                Set.set().field("status", "D").field("doubled", multiply("$score", 2)));
    }

    @Test
    public void anUpdatePipelineStageWithSeveralOperatorsIsNotSupported() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.update(OperatorCase.of("/dev/morphia/test/runner/malformedUpdatePipeline/scenario.json"),
                        (query) -> query.filter(Filters.eq("_id", 1)), new UpdateOptions(), Set.set().field("status", "D")));
        assertTrue(failure.getMessage().contains("not supported by this runner: [update"), failure.getMessage());
    }

    @Test
    public void optionsOutOfOrderAreNotSupported() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.find(OperatorCase.of("/dev/morphia/test/runner/findOptionsOutOfOrder/scenario.json"),
                        (query) -> query.filter(Filters.gt("score", 65)),
                        new FindOptions().sort(Sort.descending("score")).limit(1)));
        assertTrue(failure.getMessage().contains("not supported by this runner: [options"), failure.getMessage());
    }

    @Test
    public void aMissingArrayFilterFailsTheOptionsCheck() {
        AssertionFailedError failure = assertThrows(AssertionFailedError.class,
                () -> runner.update(OperatorCase.of(
                        "/dev/morphia/test/query/updates/positionalFiltered/updateAllArrayElementsThatMatchArrayFilters/scenario.json"),
                        (query) -> query, new UpdateOptions(), set("grades.$[element]", 100)));
        assertTrue(failure.getMessage().contains("options differ"), failure.getMessage());
    }

    @Test
    public void onlyGeneratedScenarioResourcesAreAccepted() {
        assertThrows(IllegalArgumentException.class,
                () -> OperatorCase.of("/dev/morphia/test/aggregation/expressions/abs/absoluteValue/action.json"));
        assertThrows(IllegalArgumentException.class,
                () -> OperatorCase.of("/dev/morphia/test/aggregation/expressions/abs/scenario.json"));
    }

    @Test
    public void aLongReferenceDatabaseNameFitsTheServersLimit() {
        assertEquals("test_short_reference", OperatorCaseRunner.referenceName("test_short"));
        String database = "test_aggregation_expressions_TestConcatArraysExpression";
        String reference = OperatorCaseRunner.referenceName(database);
        assertTrue(reference.length() <= 63, reference);
        assertTrue(reference.startsWith("test_aggregation_expressions_Test"), reference);
        assertNotEquals(reference, OperatorCaseRunner.referenceName("test_aggregation_expressions_TestMergeObjectsExpression"));
    }
}
