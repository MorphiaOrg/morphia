# PR 0: design-shaped encode ceiling (`design/generated-codecs.md` §8) at `59f625128f1`

Core is unchanged from `59f625128f1` (#4818's branch); only this PR's benchmark classes were added.
`jmh-ceiling-designed.json` is `CodecCeilingBenchmark` and `MixedCodecCeilingBenchmark` for `handwritten`,
`designed` and `critter` (AOT), all in one run, with JMH's per-iteration raw data removed. Same machine, JVM and
settings as `a1-4d75f5c70ac` (i9-11900H, Temurin 17.0.17, JMH 1.37, `-prof gc`, 5 forks × 3 iterations), on a
quieter machine: load average 1.1–1.3 (`run.log`) against A1's 1.8–4.4. The `handwritten` and `critter` rows are
4–21% lower than A1's, so compare within this run.

```bash
./mvnw install -Dbenchmarks -pl :morphia-benchmarks -am -DskipTests -Ddeploy.skip=true -Dinvoker.skip=true
cd benchmarks/target
java -cp morphia-benchmarks-critter-aot.jar:morphia-benchmarks.jar org.openjdk.jmh.Main CodecCeiling \
    -p variant=handwritten,designed,critter -prof gc -rf json -rff jmh-ceiling-designed.json
```

`designed` is `DesignedEncoders`: hand-written encoders shaped like the design's §1 renderings and installed on
Morphia's own codecs through `setEncoder`. Each slot's property, accessor, plan codec and name are bound into final
fields, each slot has its own call sites, and codecs are called directly. Nested and subtype values reach their
own designed encoders through the plan's codecs. They are checked byte for byte against critter's encoders at
setup. They are encoders only. A design-shaped decoder needs the core changes of #4819's PR 1 and PR 3, so the
`designed` decode rows run Morphia's shared decoder, and LIFECYCLE keeps the lifecycle encoder as the design does
until #4745.

## Encode (ns/op)

| | critter | designed | hand-written | gap recovered |
|---|---:|---:|---:|---:|
| SIMPLE | 685 ± 7 | 615 ± 11 | 338 ± 3 | 20% |
| NESTED | 2,156 ± 40 | 1,994 ± 30 | 1,293 ± 31 | 19% |
| POLYMORPHIC | 3,923 ± 58 | 3,593 ± 57 | 1,994 ± 43 | 17% |
| LIFECYCLE (not designed) | 338 ± 5 | 344 ± 6 | 192 ± 3 | — |
| mixed (4 models) | 7,798 ± 193 | 6,922 ± 90 | 3,951 ± 75 | 23% |

"Gap recovered" is (critter − designed) / (critter − hand-written). Allocation is unchanged by the designed
encoders (e.g. SIMPLE 1,216 B on both).

**The PR 0 gate fails.** §9 says that if `designed` isn't at least a third of the way from `critter` to
`handwritten` on the generated encode rows, the design can't pass PR 2's gate, and §1 is revisited before PR 2. It
recovers 17–20% per model. Per-slot call sites and direct codec calls are worth about 10% of encode time. Most of
the gap is in what §1 defers or keeps: boxed accessors and codec calls for scalar slots, per-value
`shouldSerialize`, names written separately from values, the `encodesDirectly` check, and the `MorphiaCodec` hop for
each nested entity.

A one-fork async-profiler run (itimer) attributed most SIMPLE encode samples to critter's generated accessors. A
generated `AgeAccessor.get` is a cast, the woven `__readAge()` and `Integer.valueOf`. That is a hint for where to
look, not a measurement: itimer samples can be charged to the wrong frame.

## Decode

`designed` decodes with the shared decoder, so its rows match `critter` within noise (e.g. SIMPLE 701 vs 704,
mixed 7,949 vs 7,966). They are in the JSON only for completeness.
