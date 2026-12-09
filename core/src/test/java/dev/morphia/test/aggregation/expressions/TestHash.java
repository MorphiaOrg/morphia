package dev.morphia.test.aggregation.expressions;

import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.HashAlgorithm.MD5;
import static dev.morphia.aggregation.expressions.HashAlgorithm.SHA256;
import static dev.morphia.aggregation.expressions.HashAlgorithm.XXH64;
import static dev.morphia.aggregation.expressions.Miscellaneous.hash;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Sort.sort;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@code $hash} has no documented example in the audited docs yet, so this test checks the stage Morphia emits and, on a
 * server that has the operator, the digests it returns. The SHA-256 of {@code report.pdf} and the xxh64 of {@code hello}
 * are the values the manual's {@code $hash} page prints.
 */
public class TestHash extends TestBase {
    @Test
    @DisplayName("Hash a field value with each algorithm")
    public void testHashAFieldValue() throws Exception {
        getDatabase().getCollection("files").insertMany(List.of(
                new Document("_id", 1).append("filename", "report.pdf").append("data", new Binary("hello".getBytes(UTF_8))),
                new Document("_id", 2)));

        Aggregation<Document> aggregation = getDs().aggregate(aggregationOptions().collection("files"))
                .pipeline(project()
                        .include("filename")
                        .include("sha256", hash("$filename", SHA256))
                        .include("md5", hash("$filename", MD5))
                        .include("xxh64", hash("hello", XXH64))
                        .include("binary", hash("$data", SHA256)),
                        sort().ascending("_id"));

        assertEquals(List.of(Document.parse("""
                {$project: {
                    filename: 1,
                    sha256: {$hash: {input: "$filename", algorithm: "sha256"}},
                    md5: {$hash: {input: "$filename", algorithm: "md5"}},
                    xxh64: {$hash: {input: "hello", algorithm: "xxh64"}},
                    binary: {$hash: {input: "$data", algorithm: "sha256"}}
                }}"""), Document.parse("{$sort: {_id: 1}}")),
                ((AggregationImpl<Document>) aggregation).pipeline());

        checkMinServerVersion(ServerVersion.V8_3);
        List<Document> results = aggregation.toList();
        Document hashed = results.get(0);
        assertArrayEquals(HexFormat.of().parseHex("6466E450A16B77B865C5829D6B6C56D9F892956475642DBEB9CCC4340FE01B15"),
                hashed.get("sha256", Binary.class).getData());
        assertArrayEquals(MessageDigest.getInstance("MD5").digest("report.pdf".getBytes(UTF_8)),
                hashed.get("md5", Binary.class).getData());
        assertArrayEquals(Base64.getDecoder().decode("JseCfYifbaM="), hashed.get("xxh64", Binary.class).getData());
        assertArrayEquals(MessageDigest.getInstance("SHA-256").digest("hello".getBytes(UTF_8)),
                hashed.get("binary", Binary.class).getData());

        Document missing = results.get(1);
        assertNull(missing.get("sha256"));
        assertNull(missing.get("binary"));
    }
}
