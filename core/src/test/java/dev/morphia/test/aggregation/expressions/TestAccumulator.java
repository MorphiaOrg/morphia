package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.query.Type;
import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.accumulator;
import static dev.morphia.aggregation.expressions.AccumulatorExpressions.avg;
import static dev.morphia.aggregation.expressions.Expressions.document;
import static dev.morphia.aggregation.stages.Group.group;
import static dev.morphia.aggregation.stages.Group.id;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.filters.Filters.in;
import static dev.morphia.query.filters.Filters.type;

public class TestAccumulator extends TemplatedTestBase {

    @Test
    @DisplayName("Comparison with $avg")
    public void testComparisonWithAvg() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("rated", List.of("G", "PG", "PG-13", "R")), type("imdb.rating", Type.DOUBLE)),
                group(id("$rated")).field("avgRating", avg("$imdb.rating")),
                sort().ascending("_id")));
    }

    @Test
    @DisplayName("Use $accumulator to Implement the $avg Operator")
    public void testUseAccumulatorToImplementTheAvgOperator() {
        // The function bodies are the page's text, comments and indentation included.
        String init = """
                function() {                          // Set the initial state
                                  return { count: 0, sum: 0 }
                               }""";
        String accumulate = """
                function(state, rating) {       // Define how to update the state
                                  return {
                                     count: state.count + 1,
                                     sum: state.sum + rating
                                  }
                               }""";
        String merge = """
                function(state1, state2) {           // When the operator performs a merge,
                                  return {                                 // add the fields from the two states
                                     count: state1.count + state2.count,
                                     sum: state1.sum + state2.sum
                                  }
                               }""";
        String finalize = """
                function(state) {                 // After collecting the results from all documents,
                                  return (state.sum / state.count)         // calculate the average
                               }""";
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("rated", List.of("G", "PG", "PG-13", "R")), type("imdb.rating", Type.DOUBLE)),
                group(id("$rated")).field("avgRating",
                        accumulator(init, accumulate, List.of("$imdb.rating"), merge)
                                .finalizeFunction(finalize)),
                sort().ascending("_id")));
    }

    @Test
    @DisplayName("Use initArgs to Vary the Initial State by Group")
    public void testUseInitArgsToVaryTheInitialStateByGroup() {
        // The function bodies are the page's text, comments and indentation included.
        String init = """
                function(rated, userProfileRated) {    // Set the initial state
                                  return {
                                     max: rated === userProfileRated ? 3 : 1, // If the group matches the user's rating,
                                     movies: []                               // return 3 movies. Otherwise, return 1.
                                  }
                               }""";
        String accumulate = """
                function(state, movieTitle) {    // Define how to update the state
                                  if (state.movies.length < state.max) {
                                     state.movies.push(movieTitle);
                                  }
                                  return state;
                               }""";
        String merge = """
                function(state1, state2) {
                                  return {
                                     max: state1.max,
                                     movies: state1.movies.concat(state2.movies).slice(0, state1.max)
                                  }
                               }""";
        String finalize = """
                function(state) {                  // Adjust the state to only return the field we need
                                  return state.movies
                               }""";
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("rated", List.of("G", "PG", "PG-13", "R")), type("imdb.rating", Type.DOUBLE)),
                sort().descending("imdb.rating").ascending("title"),
                group(id(document().field("rated", "$rated"))).field("movies",
                        accumulator(init, accumulate, List.of("$title"), merge)
                                .initArgs(List.of("$rated", "PG-13"))
                                .finalizeFunction(finalize)),
                sort().ascending("_id.rated")));
    }
}
