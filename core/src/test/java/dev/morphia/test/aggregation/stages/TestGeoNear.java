package dev.morphia.test.aggregation.stages;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.stages.GeoNear.geoNear;
import static dev.morphia.query.filters.Filters.eq;

public class TestGeoNear extends TemplatedTestBase {

    /**
     * test data: dev/morphia/test/aggregation/stages/geoNear/geoNearWithTheLetOption
     */
    @Test
    @DisplayName("$geoNear with the let option")
    public void testGeoNearWithTheLetOption() {
        testPipeline((aggregation) -> aggregation.pipeline(
                geoNear("$$pt")
                        .distanceField("distance")
                        .maxDistance(2)
                        .query(eq("category", "Parks"))
                        .includeLocs("dist.location")
                        .spherical(true)),
                new Document("pt", List.of(-73.99279, 40.719296)));
    }
}
