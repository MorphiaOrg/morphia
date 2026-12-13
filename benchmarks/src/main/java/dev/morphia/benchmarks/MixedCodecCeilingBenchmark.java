package dev.morphia.benchmarks;

import java.util.List;
import java.util.concurrent.TimeUnit;

import com.mongodb.client.MongoClient;

import org.bson.codecs.Codec;
import org.bson.codecs.configuration.CodecRegistry;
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
import org.openjdk.jmh.infra.Blackhole;

/**
 * {@link CodecCeilingBenchmark}'s models all in one JVM, one of each per operation, as {@link MixedCodecBenchmark} does:
 * shows whether Morphia's shared codec paths lose more to megamorphic call sites than per-entity codecs would.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 3, time = 1)
@Fork(5)
@State(Scope.Benchmark)
public class MixedCodecCeilingBenchmark {
    @Param({ "handwritten", "designed", "designed-direct", "designed-prim", "designed-plain", "designed-all", "designed-dispatch",
            "reflection",
            "critter", "critter-runtime" })
    public String variant;

    private MongoClient client;
    private List<Codec<Object>> codecs;
    private List<Object> entities;
    private List<byte[]> encoded;

    @Setup(Level.Trial)
    public void setup() {
        client = Fixtures.offlineClient();
        CodecRegistry registry = CodecCeilingSupport.morphiaRegistry(variant, client);
        codecs = HandwrittenCodecs.MODELS.stream().map(model -> CodecCeilingSupport.codec(variant, registry, model)).toList();
        entities = HandwrittenCodecs.MODELS.stream().map(Models::sample).toList();
        encoded = new java.util.ArrayList<>();
        for (int i = 0; i < codecs.size(); i++) {
            encoded.add(CodecCeilingSupport.encode(codecs.get(i), entities.get(i)));
        }
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        client.close();
    }

    @Benchmark
    public void encode(Blackhole blackhole) {
        for (int i = 0; i < codecs.size(); i++) {
            blackhole.consume(CodecCeilingSupport.encode(codecs.get(i), entities.get(i)));
        }
    }

    @Benchmark
    public void decode(Blackhole blackhole) {
        for (int i = 0; i < codecs.size(); i++) {
            blackhole.consume(CodecCeilingSupport.decode(codecs.get(i), encoded.get(i)));
        }
    }
}
