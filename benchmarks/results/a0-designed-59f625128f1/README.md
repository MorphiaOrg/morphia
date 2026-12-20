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

## Section 1's deferred specializations (`jmh-options.json`)

Each variant adds one specialization to `designed`. `benchmarks/bin/generate-designed-encoders` writes them all,
and each is checked byte for byte against critter's encoders at setup. Encode only, one run, same settings.

- `designed-direct`: String, int, long, double and boolean slots, and the ObjectId id, whose plan codec is the
  driver default are written with the matching `BsonWriter` call, still read boxed through the accessor.
- `designed-prim`: those slots are also read without boxing, through a static final `VarHandle` standing in for a
  generated primitive getter. A primitive is never null, so these slots also skip `shouldSerialize` when the
  property's rules are the defaults.
- `designed-plain`: a null check replaces `shouldSerialize` on scalar slots whose rules are the defaults.
- `designed-all`: all three. For these models every scalar slot has the default codec and rules, so it runs the
  same code as `designed-prim`, and the difference between those two columns is noise.

| ns/op (gap recovered) | critter | designed | direct | prim | plain | all | hand-written |
|---|---:|---:|---:|---:|---:|---:|---:|
| SIMPLE | 768 | 666 (26%) | 649 (30%) | 469 (75%) | 482 (72%) | 472 (74%) | 369 |
| NESTED | 2,249 | 2,089 (18%) | 2,050 (23%) | 1,548 (79%) | 1,581 (75%) | 1,549 (79%) | 1,363 |
| POLYMORPHIC | 4,021 | 3,653 (19%) | 3,652 (19%) | 2,725 (67%) | 2,810 (63%) | 2,737 (67%) | 2,092 |
| mixed | 8,016 | 7,094 (23%) | 7,072 (24%) | 5,209 (71%) | 5,433 (65%) | 5,258 (69%) | 4,035 |

Direct writes recover 0–4 more points of the gap (up to 2.5% of encode time). `prim` beats `plain` by 3–6
points, but that comparison also includes the direct writes, so unboxing alone is at most that. Almost all of the
rest is `shouldSerialize`, and the two big wins don't add up because `prim` drops it too. The cost isn't the rules themselves. It is the
`instanceof Map` and `instanceof Collection` checks on every non-null value, in one method that sees every
property's values, so the JIT can't specialize them (on JDK 17, also JDK-8180450's secondary-supers cache).

## With the shared `shouldSerialize` fix (`jmh-options-fixed.json`)

That points at a fix in the shared path rather than in generated code. A per-property cache of the last value
class known to be neither a Map nor a Collection skips the interface checks, and the results stay the same. In a
separate `CodecBenchmark` run against master (not committed here), it made encode 18–41% faster under both
mappers. Re-running the ceiling
with it in core (not committed here):

| ns/op (gap recovered) | critter | designed | direct | prim | all | hand-written |
|---|---:|---:|---:|---:|---:|---:|
| SIMPLE | 437 | 387 (62%) | 386 (63%) | 381 (69%) | 369 (83%) | 356 |
| NESTED | 1,607 | 1,475 (47%) | 1,411 (70%) | 1,411 (70%) | 1,435 (62%) | 1,327 |
| POLYMORPHIC | 3,051 | 2,821 (23%) | 2,785 (27%) | 2,699 (36%) | 2,681 (38%) | 2,065 |
| mixed | 5,787 | 5,116 (38%) | 5,074 (40%) | 4,881 (51%) | 4,920 (49%) | 4,014 |

The shared fix takes critter from 685 to 437 ns on SIMPLE (critter's 685 is from the first run above). With
it, the design as written passes the one-third gate on SIMPLE, NESTED and mixed but not on POLYMORPHIC. In
absolute terms generated encoders then save 7–12% of encode time, or 11–15% with every specialization.
POLYMORPHIC's variants leave 616–756 ns. These runs don't isolate it, but the likely place is the shared
collection codec and subtype handoff, which hand-written code skips and every variant keeps.

## Subtype dispatch (`jmh-subtype-*.json`)

Profiling POLYMORPHIC encode on a core with the `shouldSerialize` fix put 20% of `designed-all`'s time in
`EntityEncoder.encodesDirectly`. Each list element reaches the base type's (`Shape`) encoder first, which asks the
mapper whether the value's class is its own (`MAPPED_AS`, two map lookups, a model compare) before handing it to
the subtype's codec. Each element takes two codec hops through shared call sites. Two fixes were tested, both on a
core with the `shouldSerialize` fix:

- **A cheaper shared lookup** (core, not committed here): `EntityEncoder.encode` first checks the codec's cache of
  subtypes it has already handed off to, skipping the mapper for those classes, and keeps one call site for the
  handoff. `critter` measures it; the designed encoders do their own handoff and don't use it.
- **A per-base dispatcher** (`designed-dispatch`): `designed-all` plus a `Shape` encoder that switches on the
  concrete class and calls `Circle`'s, `Square`'s or `Rectangle`'s encoder through its own call site, the way a
  generated base encoder could.

Kept with per-fork scores (`rawData`), since an earlier per-encoder handoff cache that added a second call site gave
bimodal forks. These are stable: every fork is within about 5% of its run's score.

| encode ns/op | SIMPLE | NESTED | POLYMORPHIC | mixed |
|---|---:|---:|---:|---:|
| critter, fix only (2 rounds) | 407 / 419 | 1,517 / 1,563 | 2,934 / 2,961 | 5,500 / 5,606 |
| critter, fix + shared lookup (2 rounds) | 414 / 424 | 1,528 / 1,552 | 2,457 / 2,484 | 5,146 / 5,108 |
| designed-all | 358 | 1,372 | 2,654 | 4,860 |
| designed-dispatch | 367 | 1,372 | 2,113 | 4,265 |
| hand-written | 337 | 1,275 | 1,980 | 3,865 |

The shared lookup makes POLYMORPHIC 16% and mixed 6–9% faster without generated code, and leaves the other models
unchanged. The dispatcher takes POLYMORPHIC to within 7% of hand-written: 20% faster than `designed-all` and 14%
faster than critter with the shared lookup.
