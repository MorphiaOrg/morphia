package dev.morphia.benchmarks;

import java.util.concurrent.TimeUnit;

import com.mongodb.client.MongoClient;

import org.bson.codecs.Codec;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/**
 * Morphia's codecs against hand-written ones ({@link HandwrittenCodecs}) for the same models, in the same harness as
 * {@link CodecBenchmark}. The {@code handwritten} variant is the ceiling for a generated-codec backend (game plan
 * Phase 6 #24): the gap to it bounds what generating codecs per entity could save.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 3, time = 1)
@Fork(5)
@State(Scope.Benchmark)
public class CodecCeilingBenchmark {
    @Param({ "handwritten", "designed", "designed-direct", "designed-prim", "designed-plain", "designed-all", "designed-dispatch",
            "reflection",
            "critter", "critter-runtime" })
    public String variant;

    @Param({ "SIMPLE", "NESTED", "POLYMORPHIC", "LIFECYCLE" })
    public Models model;

    private MongoClient client;
    private Codec<Object> codec;
    private Object entity;
    private byte[] encoded;

    @Setup(Level.Trial)
    public void setup() {
        client = Fixtures.offlineClient();
        codec = CodecCeilingSupport.codec(variant, CodecCeilingSupport.morphiaRegistry(variant, client), model);
        entity = model.sample();
        encoded = encode();
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        client.close();
    }

    @Benchmark
    public byte[] encode() {
        return CodecCeilingSupport.encode(codec, entity);
    }

    @Benchmark
    public Object decode() {
        return CodecCeilingSupport.decode(codec, encoded);
    }
}
