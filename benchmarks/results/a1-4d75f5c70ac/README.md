# A1: generated-codec gate (game plan Phase 6 #24) at `4d75f5c70ac`

`jmh-<variant>.json` is the full suite per mapper and `jmh-ceiling*.json` the ceiling runs, with JMH's per-iteration raw data removed; `run.log` has the timings and load. Same machine, JVM and settings as `baseline-bd70cba8d20` (i9-11900H, Temurin 17.0.17, JMH 1.37, `-prof gc`). Run
2026-12-09 with load average 2–4 from parallel Maven builds; rows with wide errors (reflection COLLECTIONS,
POLYMORPHIC, NESTED encode; critter mixed decode) are noisy, not regressions.

`CodecCeilingBenchmark`/`MixedCodecCeilingBenchmark` compare Morphia with `HandwrittenCodecs`, checked byte for
byte against Morphia at setup. The hand-written codecs skip the decode session, conversions and the schema-drift
fallback, so the gap is an upper bound on what generated codecs could save.

## Ceiling (critter AOT vs hand-written, ns/op)

| | critter | hand-written | ratio | saved | alloc critter → hand |
|---|---:|---:|---:|---:|---|
| decode SIMPLE | 838 | 488 | 1.72× | 350 | 1,608 → 1,040 B |
| decode NESTED | 2,477 | 1,717 | 1.44× | 760 | 4,459 → 2,832 B |
| decode POLYMORPHIC | 4,178 | 2,597 | 1.61× | 1,581 | 6,890 → 4,664 B |
| decode LIFECYCLE | 486 | 205 | 2.37× | 281 | 1,253 → 576 B |
| encode SIMPLE | 805 | 428 | 1.88× | 377 | 1,216 → 1,192 B |
| encode NESTED | 2,622 | 1,509 | 1.74× | 1,113 | same |
| encode POLYMORPHIC | 4,786 | 2,512 | 1.91× | 2,274 | 4,200 → 3,822 B |
| encode LIFECYCLE | 414 | 245 | 1.69× | 169 | 1,144 → 1,104 B |
| mixed decode (4 models) | 9,729 | 5,994 | 1.62× | 3,735 | 14,168 → 9,112 B |
| mixed encode (4 models) | 9,181 | 4,494 | 2.04× | 4,687 | 8,480 → 7,944 B |

Reflection is within noise of critter on every row except LIFECYCLE encode, where it is ~6% slower (438 ± 4 vs
414 ± 5 ns). Encode allocates almost the same on both sides, so the encode gap is dispatch and per-property overhead
that a generated codec would remove. Decode allocates ~570–2,230 B more in Morphia (POLYMORPHIC is the largest); about 500–850 B of that matches the session/peekId/`_t` costs the October probe measured, which a
generated codec still has to pay, so expect to recover less of the decode gap than of the encode gap.

## Since October (`jmh-<variant>.json` vs the baseline)

Critter AOT: decode 0.37–0.85× of October across models (SIMPLE 0.56×, POLYMORPHIC 0.58×, LIFECYCLE 0.38×), encode
0.32–0.98×, mixed decode 0.71×, mixed encode 0.99×. Phases 2–4 mostly sped up decode; encode is nearly unchanged
outside LIFECYCLE and ARRAYS.
