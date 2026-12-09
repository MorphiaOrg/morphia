package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.ServerVersion;
import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.WindowExpressions.documentNumber;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.*;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.query.Sort.*;

public class TestDocumentNumber extends TemplatedTestBase {

    @BeforeEach
    public void versionCheck() {
        checkMinServerVersion(ServerVersion.V5_0);
    }

    /**
     * test data: dev/morphia/test/aggregation/expressions/documentNumber/documentNumberForEachState
     * 
     */
    @Test
    @DisplayName("Document Number for Each State")
    public void testDocumentNumberForEachState() {
        testPipeline((aggregation) -> aggregation.pipeline(setWindowFields().partitionBy("$state")
                .sortBy(descending("quantity")).output(output("documentNumberForState").operator(documentNumber()))));
    }

    /**
     * test data: dev/morphia/test/aggregation/expressions/documentNumber/documentNumberForDuplicateNullAndMissingValues
     * 
     */
    @Test
    @DisplayName("Document Number for Duplicate, Null, and Missing Values")
    public void testDocumentNumberForDuplicateNullAndMissingValues() {
        testPipeline((aggregation) -> aggregation.pipeline(setWindowFields().partitionBy("$state")
                .sortBy(descending("quantity")).output(output("documentNumberForState").operator(documentNumber()))));
    }

}
