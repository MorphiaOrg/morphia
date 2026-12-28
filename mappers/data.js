window.BENCHMARK_DATA = {
  "lastUpdate": 1798478194448,
  "repoUrl": "https://github.com/MorphiaOrg/morphia",
  "entries": {
    "Mapper: reflection": [
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "cc32cd505db2989982b1bfe1004f58698c4fa5fd",
          "message": "Fix critter decode building a new Conversions per property (#4338)\n\n## Problem\nCritter-mapped entities decoded about 10× slower than reflective ones\nand allocated about 15× more per decode. The new mapper benchmarks\n(#4336) surfaced this.\n\nJFR showed almost all the time and allocation inside\n`Conversions.<init>`, called from `PropertyModel.setValue`:\n\n```java\nConversions c = conversions != null ? conversions\n        : new Conversions(Thread.currentThread().getContextClassLoader());\n```\n\nReflective property models get `.conversions(mapper.getConversions())`\nfrom `FieldDiscovery` / `MethodDiscovery`. Critter's generated property\nmodels never had it set. Every property set during decode therefore\nrebuilt the whole conversions registry: a few dozen map entries and\nlambdas.\n\n## Fix\n`CritterEntityModel.configureProperties(mapper)` now also sets\n`property.conversions(mapper.getConversions())`. That method already\nruns at the end of every generated entity-model constructor, AOT and\nruntime alike. Existing AOT output picks up the fix without\nregeneration.\n\n## Results\nIn-memory JMH benchmarks from #4336, JDK 21, short warmed runs:\n\n| decode | reflection | critter before | critter after |\n|---|---:|---:|---:|\n| SIMPLE | 2.6 µs, 3,080 B/op | 25 µs, 46,089 B/op | 2.4 µs, 3,144 B/op\n|\n| NESTED | 12.1 µs, 28,944 B/op | 62 µs, 136,562 B/op | 12.0 µs, 28,864\nB/op |\n\nCOLLECTIONS, POLYMORPHIC and LIFECYCLE also now match reflection for\nboth critter AOT and critter runtime. Encode was never affected.\n\n## Testing\n- Full `morphia-core` suite (Testcontainers MongoDB 8.0.0):\n- `-Dmorphia.mapper=critter`: 1,274 tests, 0 failures, 0 errors, 17\nskipped.\n- `-Dmorphia.mapper=reflection`: 1,274 tests, 0 failures, 0 errors, 17\nskipped.\n- `spotless:apply` makes no changes.\n\n🤖 Generated with [Claude Code](https://claude.com/claude-code)\n\nhttps://claude.ai/code/session_01MExceZHKD4HFFCDa6tXn8g\n\nCo-authored-by: Claude <noreply@anthropic.com>",
          "timestamp": "2026-10-04T01:02:07Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/cc32cd505db2989982b1bfe1004f58698c4fa5fd"
        },
        "date": 1791082000986,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 884.0998608277247,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 5316.671475155827,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 15727.321269263017,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 10762.224970590509,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 722.1365534780847,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 954.8966847670395,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 3054.9946841635415,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 9411.647659901346,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 6446.113584374877,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 852.8012661943634,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 58.29638400101929,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 146.9839048,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "6853f62f6b5e4968779a8476a3736cecb71402d1",
          "message": "Create the critter class loader lazily and drop its ByteBuddy base class (#4344)\n\n## Problem\n\nAfter #4342 and #4343, every benchmark model loads from AOT, but\ncritter's `coldStart` was still about 12% slower than reflection. The\ncause was `CritterMapper`'s constructor, which always creates a\n`CritterClassLoader`, even when every model is pre-generated and the\nloader is never used.\n\n`CritterClassLoader` extended ByteBuddy's\n`ByteArrayClassLoader.ChildFirst`, so creating one initialized a large\npart of ByteBuddy on every cold start. Diffing the classes loaded by a\ncold `mappedMapper` call against reflection showed 79 ByteBuddy classes,\nplus JDK dynamic proxies and classes like `Process`, `Console` and\n`ResourceBundle` that nothing else needs. Constructing a\n`CritterClassLoader` alone cost about 43–60 ms in a fresh JVM.\n\n## Fix\n\n- **Lazy loader:** `CritterMapper` creates its `CritterClassLoader` the\nfirst time a model has to be generated at runtime. Copies of a mapper\nshare one holder, so they still share one loader.\n- **No ByteBuddy base class:** `CritterClassLoader` is now a plain\n`ClassLoader`. It keeps the behavior that generated code relies on:\n- registered classes and `dev.morphia.critter.*` classes load\nchild-first; everything else goes to the parent\n- a class's bytes are released once it is defined, as with ByteBuddy's\ndefault `LATENT` persistence\n- `getResource`/`getResourceAsStream` return `null` for the `.class`\nfile of a registered or child-defined class; `getResources` still lists\nthe parent's copy, as before\n\nByteBuddy is still a dependency because `ReferenceCodec` uses it for\nlazy reference proxies.\n\n`CritterClassLoaderTest` pins this contract. I wrote it first and\nconfirmed it passes against the old ByteBuddy-based loader, then against\nthe new one.\n\nOne behavior change: the no-arg-loader constructor used to pass the\n`CritterClassLoader` to `AbstractMapper` as the mapper's class loader,\nwhich is used for `Conversions`, `DiscriminatorLookup` and package\nscanning. It now passes the context class loader directly. Most classes\nresolve the same way, because the old loader delegated them to the\nparent. `dev.morphia.critter.*` classes looked up by name are the\nexception: the old loader would have returned a second copy of those,\ndistinct from the mapped class.\n\n## Results\n\nJMH `MappingBenchmark.coldStart`, 20 forks:\n\n| | master | this PR |\n|---|---:|---:|\n| critter | 224.8 ± 8.1 ms | **197.5 ± 4.5 ms** |\n| critter-runtime | 241.4 ± 5.3 ms | 229.6 ± 19.1 ms |\n| reflection | 133.8 ± 4.1 ms | n/a |\n\nOn master alone most of the critter gap is the types that still fall\nback to runtime generation, which #4342 and #4343 fix. With all three\nchanges combined, critter's `coldStart` measured 125.4 ± 1.5 ms against\n128.6 ± 2.7 ms for reflection. A control run without the lazy loader\nmeasured 160.9 ± 16.8 ms. That combined measurement used the lazy loader\nwith the old ByteBuddy base class; once the loader is never created, the\nbase class makes no difference there.\n\n## Testing\n\n- New `CritterClassLoaderTest`: passes against both the old and new\nloader.\n- Full `morphia-core` suite with regenerated AOT test models and\n`-Dmorphia.mapper=critter`: 1279 run, 0 failures. The 33 AOT-skipped\ntest entities go through runtime generation, so this exercises the new\nloader.\n- Full `morphia-core` suite with `-Dmorphia.mapper=reflection`: 1279\nrun, 0 failures.\n- critter-maven unit tests (5) and invoker ITs (3) pass.",
          "timestamp": "2026-10-04T22:40:04Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/6853f62f6b5e4968779a8476a3736cecb71402d1"
        },
        "date": 1791154340862,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1502.2520990320213,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 8137.362519138843,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 22474.84117851645,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 16701.58986772008,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 1067.4266426017903,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1253.0481293494531,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 4179.061675083916,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 12516.706595303864,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 8221.729036301937,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 1310.5536485669552,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 82.37285138559352,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 231.3253822,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "0a5812f93e9bff88cdb6e7a51d3712fec43d349d",
          "message": "Test critter's pre-generated models in pull-request CI (#4370)\n\nAdds a **Critter (AOT)** job to the Pull Requests workflow, so pull\nrequests exercise critter's pre-generated models and not only runtime\ngeneration.\n\n### Why\n- **Today's PR job:** the shared workflow behind `Build` runs a plain\n`install -Dmorphia.mapper=critter`. Core's build doesn't run\ncritter-maven, so there are no pre-generated models and critter\ngenerates every model at runtime. That's how #4366's AOT record tests\nfailed in PR CI.\n- **Push builds:** branches pushed to this repo also run `build.yml`.\nThat workflow generates the models and tests against them, so same-repo\nPRs did get AOT coverage there.\n- **Forks:** pull requests from forks only run this workflow, so they\nnever tested the AOT path.\n\n### What the job does\nIt mirrors `build.yml`:\n1. `install -DskipTests`\n2. `generate-test-models` in `core`\n3. `surefire:test -Dmorphia.mapper=critter`, which doesn't recompile.\nRecompiling would replace the woven classes and leave stale models\n(`NoSuchMethodError: __readXxx`).\n\nThe existing `Build` job is unchanged. It keeps running critter with\nruntime generation for every model, which, together with `Coverage\nReport (critter)` in `build.yml`, is the only full-suite run of the\nruntime tier. The two jobs cover the two critter tiers.\n\n### Verified locally\n- The workflow parses.\n- I ran the job's three commands as written: `BUILD SUCCESS` across the\nreactor.\n- Core ran 1313 tests against the generated models (0 failures, 16\nskipped). The `Aot*` record fixtures got their models, and their\nAOT-tier checks passed.\n\nThis PR's own CI runs the new job, since `pull_request` uses the\nworkflow from the PR.\n\nThe new job isn't a required check. If it should block merges, add\n`Critter (AOT)` to master's required status checks.\n\nFixes #4369",
          "timestamp": "2026-10-06T04:17:28Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/0a5812f93e9bff88cdb6e7a51d3712fec43d349d"
        },
        "date": 1791260729131,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1221.7358540110286,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 3532.9530469818756,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 11928.474910322686,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 6563.963782833551,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 1023.6527167304172,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 900.5459493369652,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2909.4881795491874,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 9671.261438539419,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 5084.53870736479,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 963.1744298268067,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 77.08749902087719,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 212.98954829999997,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "30554c3d4561e2db62ccbe1b45bd138b69a48bee",
          "message": "Cache entity codecs in a ConcurrentHashMap (plan item 2.8) (#4397)\n\nPlan item **2.8** (review D8). This completes the Phase 2 fixes. 2.5\nships with 3.8, as the plan says.\n\n## The bug\n`MorphiaCodecProvider.codecs` was a plain `HashMap`, and `get` mutated\nit on every miss. With concurrent first use of an entity type, a\n`HashMap` can be corrupted. Even when it isn't, every thread that missed\nbuilt its own `MorphiaCodec` and stored it, overwriting the others, so\ncallers ended up holding different codec instances for the same type.\n\n## Change\n`codecs` is a `ConcurrentHashMap`. On a miss, `get` builds the codec and\nstores it with `putIfAbsent`. If another thread stored one first, it\nreturns that one, so every caller shares a single codec per type.\n\nIt doesn't use `computeIfAbsent`, as the plan says: building a codec\nlooks up other codecs, and those lookups can land back in this provider,\nwhich isn't allowed inside a `ConcurrentHashMap` compute.\n\n## Tests\n`CodecHarnessTest.concurrentCodecLookupsShareOneCodec` runs under both\nmappers. For 20 fresh providers, 8 threads released together call\n`provider.get(HarnessScalars.class, registry)`, and the test asserts\nthat all of them get the same codec. It failed before the fix:\n*\"REFLECTION: every lookup should get the one cached codec\"*.\n\nThe core and Kotlin suites pass with `-Dmorphia.mapper=critter` and with\nreflection: 1483 + 5 tests, 0 failures.\n\n## Decisions to review\n1. **Recursive self-lookups now keep the inner codec.** If building a\ntype's codec recursively looks up that same type, the inner lookup\nstores its codec first, and the outer one is discarded. Before, the\nouter one overwrote it. Both are fully built codecs for the same model.",
          "timestamp": "2026-10-15T12:51:23Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/30554c3d4561e2db62ccbe1b45bd138b69a48bee"
        },
        "date": 1792078857992,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1565.7032959828123,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 4055.963590978036,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 12355.551148231783,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 7608.29424452816,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 1307.2210366770857,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 82029.9588570652,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 3460.3216334451768,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 3858.5359144235795,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1595.4719446932866,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 4106.673349806412,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 12845.275039209724,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 7758.970629413456,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 1322.702512036824,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 84020.02547621584,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 3485.3743042632796,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 3756.5882424900824,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 891.4416119298011,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2738.3170388265435,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 9799.168012314058,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4827.62063150282,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 952.1211671826889,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 123191.76172778939,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2642.3868230184803,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1963.22622258415,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"reflection\"} )",
            "value": 19.180649983625493,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"reflection\"} )",
            "value": 31.342343174032287,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"reflection\"} )",
            "value": 1570.682628269638,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"reflection\"} )",
            "value": 1621.716577558642,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"reflection\"} )",
            "value": 5954.922758158006,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 3605.1786200630168,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 17143.101595178006,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 3022.0792286452083,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 13178.210610028682,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 81.84382262914205,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 39570.75348462158,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 27071.281469943893,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"reflection\"} )",
            "value": 3829.042235061627,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"reflection\"} )",
            "value": 1164.2983817228617,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 227.8386251,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"reflection\"} )",
            "value": 3293.2668385999996,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"reflection\"} )",
            "value": 422.7550486,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "23772b843402736f12140e1b77298b2978746561",
          "message": "Read and write primitive arrays without boxing (plan item 3.16) (#4422)\n\nPlan item **3.16** (review B7).\n\n## The problem\n`TypedArrayCodec` handles `double[]`, `int[]`, `long[]`, `float[]`,\n`short[]`, `boolean[]` and `char[]`, plus the matching wrapper arrays.\nIt treated every element as an object:\n- **encode:** `Array.get` (boxes), then the boxed component codec;\n- **decode:** the boxed component codec, `ArrayList.add`, then\n`Array.set` for every element of a new array.\n\nFor a `double[1536]` embedding, that is 1,536 boxed `Double`s each way,\nplus the list.\n\n## Change\n- **`TypedArrayCodec.of(datastore, type)`** returns a specialized codec\nfor each primitive component type. `MorphiaTypesCodecProvider` uses it.\nWrapper component types keep the general codec.\n- **Encode** writes each element directly: `writeDouble`, `writeInt32`,\n`writeInt64`, `writeBoolean`, and `writeString` for `char`. This is\nexactly what the driver's `DoubleCodec`/`IntegerCodec`/… write,\nincluding `float` → `writeDouble` and `short` → `writeInt32`.\n- **Decode** reads an element stored as the component's native BSON type\nstraight into a primitive buffer: `DOUBLE` for `double`/`float`, `INT32`\nfor `int`/`short`, `INT64` for `long`.\n- **Any other BSON type** goes through the driver's codec for that\nelement, so numeric conversions (e.g. an `INT32` in a `double[]`, or a\nwhole-number `DOUBLE` in an `int[]`) and their errors are unchanged.\nThis is the boxed fallback the plan asks for.\n- The `float` and `short` fast paths repeat the range checks\n`FloatCodec`/`ShortCodec` make, with the same exception and message.\n  - `boolean[]` reads with `readBoolean`, as `BooleanCodec` does.\n- `char[]` still goes through `CharacterCodec`, which keeps its\nstring-length checks. `Character.valueOf` caches the ASCII range, so\nthis rarely allocates.\n- **The decode buffer starts at the length of the last array that codec\ndecoded,** capped at 65,536 elements. Arrays of one property tend to\nshare a length, such as an embedding's dimension, so the usual case\nallocates the result once, with no growth and no final copy.\n- **The fast paths apply only while the component codec is the driver's\nown class.** If an application registers its own codec for `double` (or\n`Double`) through `MorphiaConfig.codecProvider`, the array codec uses\nthe original boxed path through that codec.\n- **The general (wrapper) path** loops over `Object[]` instead of\ncalling `Array.get`, and builds the typed array with `list.toArray(T[])`\ninstead of `Array.set`.\n\n## Tests\n- **New `TestPrimitiveArrayCodecs`** compares the new codecs against a\ncopy of the old algorithm, for all 14 component types, primitive and\nwrapper:\n- **decode, element by element,** across 41 BSON values:\n`INT32`/`INT64`/`DOUBLE`/`DECIMAL128` at and past every type's range\nlimits, `-0.0`, NaN, ±∞, `Float.MAX_VALUE` × 2, fractional values,\n`null`, one- and two-character and empty strings, and booleans. Each has\nto give the same array, or **fail with the same exception class and\nmessage**.\n- **decode, whole arrays,** of sizes 0, 1, 15, 16, 17, 32 and 40+, using\nevery element that decodes on its own, mixed together. The sizes run in\nsequence on one codec, so the length hint grows and shrinks.\n- **encode** of sample arrays, including the extremes, NaN, `-0.0`,\n`char` `\\u0000`/`ï¿¿`, empty and 40-element arrays, and wrapper arrays\nwith `null`s. Each one is read back and compared with what the old\nalgorithm gives.\n- **a replaced component codec:** a `double` codec that stores tenths as\n`INT64` still sees every element, both ways.\n- It **passes on `master` too**, so it pins existing behavior. Dropping\nthe `short` range check makes it fail.\n- The harness's `HarnessArrays` fixtures and the existing `*MappingTest`\nprimitive tests are unchanged and pass.\n- The core and Kotlin suites pass with `-Dmorphia.mapper=critter` and\nwith reflection: 1532 + 5 tests, 0 failures.\n\n## JMH: `CodecBenchmark` ARRAYS, `master` (`26b10d99ec6`) vs this branch\n`ArraysEntity` holds a `double[1536]` and a `String[20]`, and only the\n`double[]` uses this codec. Same machine, `-prof gc`, master and this\nbranch alternating, two rounds each.\n| variant | benchmark | master ns/op (2 runs) | this branch ns/op (2\nruns) | master B/op | this branch B/op |\n|---|---|---|---|---:|---:|\n| reflection | encode | 97,456 ± 949, 99,591 ± 2,850 | 31,332 ± 350,\n31,637 ± 452 | 135,587 | 98,721 |\n| critter | encode | 97,780 ± 949, 97,990 ± 1,983 | 32,225 ± 503, 31,722\n± 498 | 139,875 | 98,721 |\n| reflection | decode | 68,485 ± 569, 68,547 ± 1,020 | 26,585 ± 321,\n26,434 ± 238 | 74,858 | 15,569 |\n| critter | decode | 68,580 ± 806, 67,753 ± 648 | 26,426 ± 268, 28,224 ±\n2,747 | 74,849–74,858 | 15,569 |\n\n- **Encode is 3.1× faster**, matching the review's 3.0×.\n- **Decode is 2.6× faster and allocates 79% less.** The review measured\n2.4×.\n- Without the length hint, decode was 2.25× faster at 48,337 B/op.\nNearly all of that was the buffer doubling from 16 to 2,048.\n- With the hint, what's left is essentially the `double[1536]` itself\n(12.3 KB) and the strings.\n- **`MixedCodecBenchmark`,** which has no primitive arrays, is unchanged\n(within noise) and serves as a control.\n\n## Decisions to review\n1. **The length hint.** Each primitive codec remembers the length of the\nlast array it decoded and starts its next buffer at that size, capped at\n65,536 elements. The field is a plain `int`: a value raced in from\nanother thread only costs a resize. The cap bounds the up-front\nover-allocation after a single huge array to 512 KB, for a `double[]`.\nIt is per codec, which means per datastore and component type, not per\nproperty, so two `double[]` properties of different lengths will share\nit and still grow. It's a one-line change to drop if you'd rather keep\nit simpler.\n2. **The fast path is skipped when the component codec isn't the\ndriver's.** It checks the exact class (`DoubleCodec.class`, …), so a\nsubclass also gets the boxed path. I'd rather give a custom codec the\nslow path than bypass it.\n3. **I left `ArrayCodec` alone.** It handles arrays of other types, e.g.\nthe benchmark's `String[]`, and the review suggested building its typed\narray directly. 3.5 already cached its component codec, and the plan\nitem scopes this to `TypedArrayCodec`.\n4. **The wrapper decode path uses `list.toArray(T[])`.** If a custom\ncomponent codec returned the wrong element type, that now throws\n`ArrayStoreException` where `Array.set` threw\n`IllegalArgumentException`. Driver codecs can't do this.\n5. **Two quirks that already exist** turned up while writing the\nround-trip test. They're unchanged, and the test pins them:\n- a wrapper array with `null` elements (e.g. `Integer[] {1, null}`)\nencodes the nulls, but can't be read back: the component codecs reject\n`NULL`;\n- a `float[]` holding ±∞ encodes, but `FloatCodec` rejects ±∞ on decode,\nwhile NaN passes.\n\n   Both would be separate issues if you want them fixed.",
          "timestamp": "2026-10-30T15:48:43Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/23772b843402736f12140e1b77298b2978746561"
        },
        "date": 1793381393940,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1214.5012440956139,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 3333.7482791425814,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 10752.065482094558,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 5931.965765878899,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 1220.8084036319667,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 34547.08802373746,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 3101.2257853967735,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2976.2226300829875,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1230.0280497374733,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 3372.674480964981,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 11139.010540811012,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 6205.94511214324,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 1188.3605600860799,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 35553.195554383594,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 3186.490611588463,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2979.187425722423,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 924.916109534012,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2679.5852526188205,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 9577.148009419376,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4724.263756912348,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 896.5514642186278,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 39559.45085212781,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2537.108184858321,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1929.5124906043793,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"reflection\"} )",
            "value": 19.161770622290458,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"reflection\"} )",
            "value": 29.44467956635837,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"reflection\"} )",
            "value": 1200.3603976939435,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"reflection\"} )",
            "value": 1354.9526876708119,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"reflection\"} )",
            "value": 5627.637084733125,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 2210.1321194161383,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 10176.805616876305,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1801.4718319275664,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 7426.408667932995,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 64.40647482309004,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 33043.940722437066,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 26549.472003896437,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"reflection\"} )",
            "value": 1682.9504940664053,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"reflection\"} )",
            "value": 375.84763018544913,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 244.05000179999996,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"reflection\"} )",
            "value": 1254.4757802,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"reflection\"} )",
            "value": 408.54437219999994,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "f283c310889dc25853d428fc60170f92e2c5043f",
          "message": "Recognize discriminators under an entity's own key in untyped values (#4470)\n\nCloses #4463. Follow-up to D12 (#4454).\n\n## Problem\n\nAn entity can store its discriminator under its own key with\n`@Entity(discriminatorKey = \"...\")`. `ObjectCodec` decides whether a\nstored document is an entity when nothing else says what type it is. It\nlooked only for the configured key (`MorphiaConfig.discriminatorKey()`,\n`_t` by default).\n\nThe issue asked for a test of each path first, to pin down where users\nsee this:\n- **Untyped values: broken.** An entity using its own key, held by a\nfield of type `Object`, a `List<Object>` or a `Map<String, Object>`,\nloaded back as a `Document`. The same entity under the configured key\nloaded as itself. The new `untypedValuesLoadAsTheirEntity` fails on\nmaster with `expected: <OwnKeyKind(a)> but was:\n<Document{{_kind=…OwnKeyKind, name=a}}>`.\n- **Ids stored as documents: worked.** That covers references (eager,\nlazy, id-only, collections), typed id fields, and reference cycles\nthrough such an id. Both the decode session's keys and the references'\nids left them as `Document`s, so the two sides matched.\n\n## Changes\n\n- **`DiscriminatorLookup`** records, as each model registers, the key it\nstores its discriminator under (for models that use one).\n- `isKey(configuredKey, name)`: whether a string under this field name\nmay be a discriminator.\n  - `lookup(configuredKey, name, value)`:\n- Under the configured key, it resolves exactly as before, including the\n`Class.forName` fallback and its error.\n- Under an entity's own key, it resolves only if the value is exactly\nthat entity's discriminator. Anything else returns `null`, so the\ndocument stays a document.\n- **`ObjectCodec`** uses it for untyped values, so an entity under its\nown key loads as itself.\n- **Ids stored as documents are deliberately unchanged.**\n`ObjectCodec.forIds(registry)` returns an id-mode codec that honors only\nthe configured key, which is the old behavior. Every place that reads an\nid stored as a document uses it:\n- the decode session's keys (`EntityDecoder`'s\n`readKey`/`scanForId`/`peekId`);\n  - `ReferenceCodec` for a single reference's id;\n  - `ReferenceCodec` for a `DBRef`'s id;\n- an id property typed `Object` (`@Id Object id`), whose codec in the\nplan is the id-mode one. Otherwise it would decode an own-key id as an\nentity while references look it up as a `Document` (found in Copilot's\nsecond round).\n\n`ReferenceCodec.processId` and `EntityDecoder.decodesAsEntity` are as on\nmaster.\n\n### Why ids are left alone (Copilot review, round 1)\n\nThe first version of this PR applied own keys to ids too, changing\n`ObjectCodec`, `processId` and `decodesAsEntity` together, as the issue\nproposed. Copilot found three ways that broke own-key ids that worked on\nmaster, and new tests confirm each:\n- **A lifecycle owner** whose id has its own key isn't registered in the\nsession before its properties decode. `decodesAsEntity` says not to read\nan entity id ahead, so an eager self-reference overflows the stack.\n- **An `idOnly` `Map` of references** looks up its values as raw\n`Document`s while the session now holds id instances, so the cycle never\ncloses and the stack overflows.\n- **An owner without callbacks** reads its own-key id as an entity once\nfor the session key and again for the property, so the id's `@PostLoad`\nruns twice.\n\nUsers don't hit any of these with own-key ids, because those ids stay\n`Document`s on both sides. Converting them to entities brings in\nproblems that ids under the **configured** key already have on master. A\nscratch run of the same three scenarios with `_t`-keyed compound ids\ngives two stack overflows and a doubled `@PostLoad`. Making ids entities\nsafely needs a design for session keys: probably a canonical raw form on\nboth sides, plus callback-safe key reads. That's a separate change,\ntracked in #4471, #4472 and #4473 for the configured-key cases. So this\nPR fixes the user-visible bug, untyped values, and keeps every id path\nexactly as it was.\n\n## ⚠️ Behavior change\n\n**An untyped document can now load as an entity where it used to stay a\n`Document`.** A stored document in an untyped place (`Object`,\n`List<Object>`, `Map<String, Object>`) loads as an entity when two\nthings hold:\n- it has a string field named like an entity's own discriminator key;\n- the field holds **exactly that entity's discriminator**.\n\nFor example, with `@Entity(discriminatorKey = \"type\", discriminator =\n\"PNG\") class Png` (`dev.morphia.test.models.Png` is one), `{type: \"PNG\",\n…}` in a `Map<String, Object>` now loads as a `Png`. That's the fix for\nentities stored there. But plain user data that happens to match would\nalso convert.\n\nThe match is deliberately narrow:\n- the field must be a key some mapped entity declares;\n- the value must be a string;\n- it must be that same entity's discriminator.\n\nA `type: \"something else\"`, a `type: 5`, or another entity's\ndiscriminator under that key leaves the document alone.\n`documentsWithAFieldOfThatNameStayDocuments` covers those three. This is\nthe rule that has always applied to the configured `_t` key, extended to\nthe keys entities choose themselves.\n\nMigration note: MorphiaOrg/morphia-docs#26 adds \"Untyped values and\nper-entity discriminator keys\" to the 3.0 migration page. It describes\nthis change and what to check. #4459 (the 2.5 → 3.0 audit) should pick\nit up too.\n\n## Decisions to review\n\n- **Untyped values only, not ids.** See above.\n- **Exact match on the entity's own key**, not any registered\ndiscriminator under any declared key. That keeps plain documents from\nconverting as far as possible.\n- **The configured key is unchanged,** in untyped values and in ids.\n- **Field order decides between two discriminators.** An untyped\ndocument holding discriminators under both the configured key and an\nentity's own key resolves by whichever comes first, as `ObjectCodec`\nalready stopped at the first match. Morphia never writes both for one\nentity. Since ids only honor the configured key, this can't make the\nsession and references disagree. Scanning every field to prefer one key\nwasn't worth the cost for documents Morphia doesn't produce.\n- **`ObjectCodec.forIds` only swaps in the id mode for Morphia's own\n`ObjectCodec`** (exact class). A subclass a provider supplies keeps\nreading ids its own way (found in Copilot's round 3; covered by\n`aCustomObjectCodecStillReadsIds`).\n- **Known limitation, not addressed:** an id typed as a `Map` whose\nvalues include an entity with its own key. The id property decodes such\na nested value as the entity, while the session key keeps it a\n`Document`. Copilot's third-round summary hinted at this without an\ninline comment, and I haven't reproduced it. It falls under the\nsession-key design in #4471–#4473.\n- **Only mapped entities are recognized.** A key is known once its\nentity is mapped, which with the default package scan happens at\nstartup.\n\n## Testing\n\nNew `TestOwnDiscriminatorKey`, run against a server:\n- `untypedValuesLoadAsTheirEntity`: an `Object` field, a `List<Object>`\nand a `Map<String, Object>` holding an entity with its own key, plus a\ncontrol under the configured key. **Fails on master.**\n- `documentsWithAFieldOfThatNameStayDocuments`: plain documents whose\n`_kind` field holds a non-discriminator string, a number, or another\nentity's discriminator all stay `Document`s.\n- Guards that own-key ids behave as on master. Each passes on master,\nand the last three **failed on this PR's first version**:\n- `referencesByAnIdWithItsOwnKey`: eager, lazy, id-only and list\nreferences;\n  - `anIdWithItsOwnKeyLoadsOnce`: a lifecycle owner;\n- `aLifecycleOwnerClosesACycleThroughAnIdWithItsOwnKey`: the review's\nfirst case;\n  - `aMapOfReferencesClosesACycleThroughAnIdWithItsOwnKey`: its second;\n  - `anIdWithItsOwnKeyLoadsOnceUnderAnOwnerWithoutCallbacks`: its third.\n- `aListOfReferencesFindsTargetsWithAnUntypedIdWithItsOwnKey`: an `@Id\nObject id` holding an own-key id, referenced only from a list. It came\nback empty on the second version (Copilot's round 2) and is found now.\n\nAlso:\n- `TestDiscriminatorResolution.discriminatorsResolveUnderTheirOwnKey`\nunit-tests `isKey`/`lookup` on both mappers.\n- `TestReferences.compoundIdsWithTheirOwnDiscriminatorKeyCloseCycles`\n(from D12) still passes.\n- Core suite passes with `critter` and with `reflection` (2,535 tests,\n16 skipped).\n- Local Copilot CLI review, one round, on the first version. It found a\nmisplaced javadoc and a configured-key inconsistency in\n`decodesAsEntity`. Both are moot now, since that code is back to master.\n\n## Benchmarks\n\nNone run. The changed code only runs for untyped values, meaning\n`ObjectCodec` on a document, and none of the benchmark models has one.\nIn the scan, the added cost per field is one `getCurrentBsonType()`,\nplus a set lookup for string fields. Id reads take the same path as\nbefore.",
          "timestamp": "2026-11-11T06:35:39Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/f283c310889dc25853d428fc60170f92e2c5043f"
        },
        "date": 1794380526918,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 695.7319101749093,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1961.526821131218,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 6638.513301812782,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 3326.98413800708,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 418.6220294025042,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 25610.31370538387,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2049.8080339233693,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2094.812291667045,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 758.0982139238306,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2089.8555320159066,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 6935.921902622781,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 3478.410129401552,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 437.8454077297476,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 25488.27893533125,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2149.2867059395503,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2267.16375820507,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 808.0168485421168,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2341.945376178505,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 8292.800284204235,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4435.451246310031,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 381.77851822684556,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 33403.704069139174,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2108.5999889557393,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1854.0878791458556,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"reflection\"} )",
            "value": 3.412681794097062,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"reflection\"} )",
            "value": 7.230427706161699,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"reflection\"} )",
            "value": 690.0683161215607,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"reflection\"} )",
            "value": 1051.3692227277581,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"reflection\"} )",
            "value": 3748.3992920810983,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1833.6046134839503,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 8363.994801473913,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 738.2378533556198,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2042.1546448874465,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1557.3194875088623,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 6041.863487032327,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 855.5604041553585,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2548.0547323114915,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 46.00097120774038,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 20050.04847774419,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 23195.983394955816,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"reflection\"} )",
            "value": 1340.5125546416834,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"reflection\"} )",
            "value": 316.6450363420048,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 180.54534199999998,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"reflection\"} )",
            "value": 942.587047,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"reflection\"} )",
            "value": 312.451037,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "1ff98e9eebbf9bf81680d3cd4c85f33167ba20c6",
          "message": "Fix stack overflow for recursive embedded types (#4510)\n\nPreserve the supplied codec registry during property resolution to retain cycle detection for recursive entity types. Add persistence regressions for recursive fields, containers, refresh, and custom codecs.",
          "timestamp": "2026-11-16T02:59:33Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/1ff98e9eebbf9bf81680d3cd4c85f33167ba20c6"
        },
        "date": 1794845356408,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 945.62024179776,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2803.8757283552645,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 9539.546908972123,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4806.0716367880905,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 563.0479352177289,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 34598.00763340986,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2794.863765481908,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2632.117076508539,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 27387.628184303157,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 25636.872195160766,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"reflection\"} )",
            "value": 1557.3908871433218,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"reflection\"} )",
            "value": 343.7008996194873,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 237.43061749999998,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"reflection\"} )",
            "value": 1211.9758934000001,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"reflection\"} )",
            "value": 402.75235340000006,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 967.6984661021113,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2809.9498138543295,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 10020.837595813535,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4796.898930696867,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 580.8837075708351,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 35349.62942203092,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2846.8755829999814,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2645.6942078854045,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 911.2583309420503,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2682.765696127235,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 9464.857758379729,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4688.095538945245,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 438.6822424664998,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 38795.42613254175,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2565.5270848897567,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1981.5998701546794,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"reflection\"} )",
            "value": 4.335496543813765,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"reflection\"} )",
            "value": 9.049915877596744,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"reflection\"} )",
            "value": 922.5703336700516,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"reflection\"} )",
            "value": 1388.1020095804465,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"reflection\"} )",
            "value": 5231.297759248413,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 2258.987294240436,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 10276.068772693576,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 989.4092047383452,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2979.428166037493,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1840.1233800894022,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 7457.3091529414405,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 953.1875060664571,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2854.408727923034,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 58.56567108719146,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "dependabot[bot]",
            "username": "dependabot[bot]",
            "email": "49699333+dependabot[bot]@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "05759847a73c50e1444ddf35163c18b7bea69bcf",
          "message": "Bump the maven-dependencies group with 4 updates (#4526)\n\nBumps the maven-dependencies group with 4 updates:\n[ch.qos.logback:logback-classic](https://github.com/qos-ch/logback),\n[com.google.devtools.ksp:symbol-processing-api](https://github.com/google/ksp),\n[com.google.devtools.ksp:symbol-processing-common-deps](https://github.com/google/ksp)\nand\n[com.google.devtools.ksp:symbol-processing-aa-embeddable](https://github.com/google/ksp).\n\nUpdates `ch.qos.logback:logback-classic` from 1.6.6 to 1.6.7\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/qos-ch/logback/releases\">ch.qos.logback:logback-classic's\nreleases</a>.</em></p>\n<blockquote>\n<h2>Logback 1.6.7</h2>\n<h3>2026-11-14 Release of logback version 1.6.7</h3>\n<p>• The <code>scan</code> attribute of the\n<code>&lt;propertiesConfigurator&gt;</code> element, when\nset, now takes precedence over the <code>scan</code> attribute of the\ntop-level\n<code>&lt;configuration&gt;</code> element, in both directions. With\n<code>scan=&quot;true&quot;</code>\nand scanning disabled or unset at the top level, the properties file\nis now actually monitored for changes. Previously, the file was\nadded to the watch list but no task ever polled it. The scan period\nis taken from the <code>scanPeriod</code> attribute of the top-level\n<code>&lt;configuration&gt;</code> element. Conversely, with\n<code>scan=&quot;false&quot;</code> and\n<code>scan=&quot;true&quot;</code> at the top level, the properties file\nis no longer\nmonitored. Moreover, when several <code>&lt;propertiesConfigurator\nscan=&quot;true&quot;&gt;</code>\nelements are present without top-level scanning, all\nthe referenced files are now monitored. Previously, only the last\none was.</p>\n<p>• Two new modules, <em>logback-core-kryo</em> and\n<em>logback-classic-kryo</em>,\nencode and decode logging events with the <a\nhref=\"https://github.com/EsotericSoftware/kryo\">Kryo 5</a> serialization\nlibrary. <a\nhref=\"https://logback.qos.ch/manual/encoders.html#KryoEncoder\"><code>KryoEncoder</code></a>\nwrites <code>ILoggingEvent</code> instances into a\n<strong>compact binary stream</strong> and <code>KryoDecoder</code>\nreads them back. The\nstream is framed so that the decoder can recover from torn or truncated\nwrites, for example after a crash of the application. Both modules\nrequire\nJava 11 and ship with JPMS module descriptors, namely\n<code>ch.qos.logback.core.kryo</code>\nand <code>ch.qos.logback.classic.kryo</code>. See also the relevant\ndocumentation\nat <a\nhref=\"https://logback.qos.ch/manual/encoders.html#KryoEncoder\">KryoEncoder</a>.</p>\n<p>• Added the <code>toBooleanObject(String, Boolean)</code> and\n<code>toLopsidedBooleanObject</code> methods in\n<code>OptionHelper</code>.</p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/8b97c2fe6dd0cfa298ed3c3dd4f500b942edc63a\"><code>8b97c2f</code></a>\nprepare release 1.6.7</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/764b5c4613edb5c0920edfe7ff2404e778a0f0f1\"><code>764b5c4</code></a>\nkryo: use stream version 0 when KryoEncoder is set to Vanilla</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/b29f465c3a3556a5432f768d37f0b3e127ebc076\"><code>b29f465</code></a>\nkryo: remove V3 and V4 stream encodings, keep Vanilla and V5</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/d42c0129146630e7d769e9e8c2261bb68a3c04e5\"><code>d42c012</code></a>\nadd logback-core-kryo and logback-classic-kryo modules</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/069d51abcd1549d67f872fc4a315d585150f8087\"><code>069d51a</code></a>\nremove dead code</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/271d89c82cad3b7071478610e2eea2013210bb6f\"><code>271d89c</code></a>\nhonor scan attribute of &lt;propertiesConfigurator&gt; in both\ndirections</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/b01611fddfddd58ff03be4c7cbb37b6a4e7161ca\"><code>b01611f</code></a>\nadded a OptionHelper#toLopsidedBooleanObject</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/b1267ca05580340c42aca3985394de6e9093e501\"><code>b1267ca</code></a>\nstart work on 1.6.7-SNAPSHOT</li>\n<li>See full diff in <a\nhref=\"https://github.com/qos-ch/logback/compare/v_1.6.6...v_1.6.7\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-api` from 2.3.13 to\n2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-api's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-common-deps` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-common-deps's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-aa-embeddable` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-aa-embeddable's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-common-deps` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-common-deps's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-aa-embeddable` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-aa-embeddable's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\n\nDependabot will resolve any conflicts with this PR as long as you don't\nalter it yourself. You can also trigger a rebase manually by commenting\n`@dependabot rebase`.\n\n[//]: # (dependabot-automerge-start)\n[//]: # (dependabot-automerge-end)\n\n---\n\n<details>\n<summary>Dependabot commands and options</summary>\n<br />\n\nYou can trigger Dependabot actions by commenting on this PR:\n- `@dependabot rebase` will rebase this PR\n- `@dependabot recreate` will recreate this PR, overwriting any edits\nthat have been made to it\n- `@dependabot show <dependency name> ignore conditions` will show all\nof the ignore conditions of the specified dependency\n- `@dependabot ignore <dependency name> major version` will close this\ngroup update PR and stop Dependabot creating any more for the specific\ndependency's major version (unless you unignore this specific\ndependency's major version or upgrade to it yourself)\n- `@dependabot ignore <dependency name> minor version` will close this\ngroup update PR and stop Dependabot creating any more for the specific\ndependency's minor version (unless you unignore this specific\ndependency's minor version or upgrade to it yourself)\n- `@dependabot ignore <dependency name>` will close this group update PR\nand stop Dependabot creating any more for the specific dependency\n(unless you unignore this specific dependency or upgrade to it yourself)\n- `@dependabot unignore <dependency name>` will remove all of the ignore\nconditions of the specified dependency\n- `@dependabot unignore <dependency name> <ignore condition>` will\nremove the ignore condition of the specified dependency and ignore\nconditions\n\n\n</details>\n\nSigned-off-by: dependabot[bot] <support@github.com>\nCo-authored-by: dependabot[bot] <49699333+dependabot[bot]@users.noreply.github.com>",
          "timestamp": "2026-11-20T10:00:13Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/05759847a73c50e1444ddf35163c18b7bea69bcf"
        },
        "date": 1795459356661,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 936.9954855175971,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2721.8565266328214,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 9600.773394142798,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4664.305278285562,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 588.2754002690302,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 34786.60133737804,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2775.472479695997,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2567.684937970138,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 27227.40546818489,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 25540.507998527566,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"reflection\"} )",
            "value": 1554.0688448909789,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"reflection\"} )",
            "value": 347.072979060448,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 240.55772019999995,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"reflection\"} )",
            "value": 1201.8622884000001,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"reflection\"} )",
            "value": 420.588527,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 959.175242490065,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2767.871954022093,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 10078.837091774574,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4759.1531368750175,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 570.4496094360986,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 35238.877803387535,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2842.734568377883,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2684.130997468001,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 911.6690725152336,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2685.531803699223,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 9549.071577261975,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4675.386404423633,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 439.3018365331038,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 40514.306346695026,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2572.0920120184737,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1970.6903611046966,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"reflection\"} )",
            "value": 4.284675425835612,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"reflection\"} )",
            "value": 8.847768337624824,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"reflection\"} )",
            "value": 917.752458563428,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"reflection\"} )",
            "value": 1376.381751033348,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"reflection\"} )",
            "value": 5152.485769842611,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 2216.431630505902,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 10238.391806898602,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 982.5147977294014,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2943.423637964981,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1841.5194707120334,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 7502.3915281465925,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 947.5491509792695,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2820.8577375156146,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 58.09972846872423,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "ca21864412958fac10390dbe74ee7c5831b435e1",
          "message": "Compare the moved mapping annotations in core's revapi check (#4646)\n\n## Problem\n\nIn 2.5, the mapping annotations (`@Entity`, `@Id`, `@Indexed`,\n`@Reference`, ...) lived inside `morphia-core`. In 3.0 they moved,\nkeeping their package and names, to the `morphia-annotations` artifact,\nwhich core depends on. Revapi only analyzes the jar being built, so\ncore's report (`-Dcode-audits`) treated those types as gone:\n\n- 22 annotations, including `@Id`, `@Entity` and `@Indexed`, were\nreported as `java.class.removed`. For users they weren't removed: they\ncome in transitively through core.\n- Because those types looked removed, revapi never compared their\nmembers, so real breaking changes went unreported. For example,\n`@Indexed.value()` now returns `dev.morphia.mapping.IndexDirection`\ninstead of `dev.morphia.utils.IndexDirection`.\n\n## Fix\n\nDeclare `morphia-annotations` as a `promotedDependency` of core's revapi\ncheck. Revapi then treats it as part of core's new API, so each moved\nannotation is compared with its 2.5.3 version.\n\nBefore and after, in core's `target/revapi.json`:\n\n| | before | after |\n|---|---|---|\n| annotation findings | 26 (all `class.removed`) | 10 |\n| false removals | 22 | 0 |\n\nChanges that are now reported:\n- `@Indexed.value()` and `@Field.type()` now return\n`dev.morphia.mapping.IndexDirection` / `IndexType` instead of the\n`dev.morphia.utils` types.\n- `@EntityListeners.value()` is now `Class<? extends\nEntityListener<?>>[]`, not `Class<?>[]`.\n- `@Reference` lost an annotation.\n\nThe four remaining annotation removals are genuine.\n\n## Decisions for review\n\n- **Core only.** Kotlin and validation never shipped the annotations in\ntheir 2.5.3 jars. Promoting the dependency there would report every\nannotation as newly added, which is just noise.\n- **Profile-level `<configuration>`.** The setting goes on core's\n`code-audits` plugin entry. Maven merges it with the root\n`pluginManagement` configuration, so the shared config file, the JSON\nreporter and the `verify` binding still apply.\n\nPart of #4485.",
          "timestamp": "2026-11-30T17:43:40Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/ca21864412958fac10390dbe74ee7c5831b435e1"
        },
        "date": 1796067475891,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 709.0128879188233,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2180.085124664863,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 7653.653314101567,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 3710.3875733240875,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 402.15257719547577,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 30066.273110967264,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2221.3149313452036,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2008.1268694665007,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 21509.505962033745,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 21123.3118967839,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"reflection\"} )",
            "value": 1220.6262734844008,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"reflection\"} )",
            "value": 270.8378012317895,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 195.8766019,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"reflection\"} )",
            "value": 999.746933,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"reflection\"} )",
            "value": 339.1610212,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 750.8733944710542,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2187.4697912395573,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 7972.928667316346,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 3820.920007813088,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 409.1377077435958,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 30623.98700388688,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2291.6936542012268,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2155.8569578590364,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 722.7969068023929,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2206.7621859833594,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 7706.639107256214,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 3943.887629176251,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 353.6027006602719,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 32694.84004696465,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 1966.8045874721129,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1561.4933122392367,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"reflection\"} )",
            "value": 3.386518490857667,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"reflection\"} )",
            "value": 6.400472449240687,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"reflection\"} )",
            "value": 710.720308836949,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"reflection\"} )",
            "value": 1091.0331666244913,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"reflection\"} )",
            "value": 3885.0749145626623,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1781.1879023505448,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 8243.257316657131,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 775.4373564302845,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2272.5143080608646,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1465.6641779417625,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 5884.155428371404,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 771.7744695655081,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2359.504345762978,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 43.40231725517744,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "a40e3fb2e6526d4180130ca3af8191995f1eeaf8",
          "message": "Remove the critter criteria plan and mark the design implemented (#4793)\n\nLast of the stacked PRs for the criteria design, on top of #4788 (the\ndesign and the plan). Merge it after the implementation PRs: #4789,\n#4790, #4791, #4792.\n\nThe implementation plan in `design/critter-criteria-plan.md` has been\ncarried out, so it is deleted; the design doc is what stays. The design\nis updated to say it is implemented and to correct what implementation\nshowed to be wrong:\n\n- **The example query** passed `FindOptions` to `iterator()`, which\n3.0's `Query` no longer takes.\n- **Generated list and map steps** hand their argument to\n`ListPropertyPath` and `MapPropertyPath`, so bad indexes, filter\nidentifiers and keys are rejected; the sample showed plain\nconcatenation.\n- **The id-field rule** is now one of the shared discovery rules, not\nsomething still to be moved.\n- Smaller points: a criteria-name clash split across processing rounds\ngets the \"already exists\" error; enums and annotation types get no\nclass; a property with no criteria to link to is a plain list or map\npath when it is a collection or map; raw superclasses, `concreteClass`\nnaming a container class, property names that are not identifiers, types\nthat resolve in a later round, Kotlin test entities needing `test-kapt`,\nand the all-digit name check being implemented.\n\nNothing else links to the plan file.",
          "timestamp": "2026-12-07T16:44:17Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/a40e3fb2e6526d4180130ca3af8191995f1eeaf8"
        },
        "date": 1796672667036,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 923.3960902949724,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2731.1368206403836,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 9478.950575552706,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4647.053334650997,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 553.8631079281656,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 34946.61161291583,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2841.016086651197,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2571.2422402130346,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 27426.645947007917,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 25730.918646839204,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"reflection\"} )",
            "value": 1491.9138312374644,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"reflection\"} )",
            "value": 353.3651106558819,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 232.79208920000002,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"reflection\"} )",
            "value": 1208.9292639999999,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"reflection\"} )",
            "value": 419.42083620000005,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 962.0572144711688,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2837.4633851023027,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 10051.763329379819,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4757.573998065561,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 567.643354838911,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 35438.32958095785,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2867.1518860243496,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 2650.8829652526388,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 915.1083082332822,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2687.8411192340936,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 9391.480929262965,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 4794.182903828254,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 437.778530619196,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 39987.07153473044,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 2553.513709080068,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1991.7720487641234,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"reflection\"} )",
            "value": 4.341427968073183,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"reflection\"} )",
            "value": 9.261881959099352,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"reflection\"} )",
            "value": 911.7761499389632,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"reflection\"} )",
            "value": 1390.6608717950141,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"reflection\"} )",
            "value": 5150.153697653906,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 2199.533846915956,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 10217.128367880858,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 978.6908784106805,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2951.942924188888,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1841.4532675822234,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 7537.416439457717,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 954.7177938530363,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 2831.7158271137955,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 59.79756086918848,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "b4b09f3e45cb4269ec6b48cbe5dfb1416c04d11b",
          "message": "Remember which subtypes an entity encoder hands off (#4831)\n\n## Problem\n\nWhen an entity's encoder gets a value whose class isn't the model's own, `EntityEncoder.encode` calls `encodesDirectly`. That asks the mapper whether the class is mapped as the model (a proxy or an anonymous subclass) before handing the value to the subtype's codec. The answer costs a `ClassValue` lookup, two map lookups and a model compare, and it never changes for a class. A polymorphic collection pays it for every element. For example, a `List<Shape>` holding circles, squares and rectangles goes to `Shape`'s codec first for each element. Profiling POLYMORPHIC encode put about 20% of the time in this decision (#4825).\n\n## Change\n\nEach `EntityEncoder` remembers the codecs it has handed subtypes to, and later values of those classes go straight to them. The handoff still has exactly one call site. An earlier version that added a second call site made the JIT unstable, with forks spread from 2,714 to 4,567 ns.\n\nThe cache is narrow on purpose (Codex review caught the first two):\n- **Per encoder, filled only by its own subtype branch.** An earlier version reused `MorphiaCodec`'s subtype-codec map. `codecForSubtype` is public, so calling it with a proxy or anonymous-subclass class could have cached the codec itself, and encoding that class would then recurse until it overflowed the stack. Classes encoded directly never enter this cache, and it never holds the encoder's own codec. Replacing the encoder through `setEncoder` starts a fresh cache.\n- **Only `EntityEncoder` and `LifecycleEncoder` use it.** Their `encodesDirectly` depends on the class alone. A subclass may override it to decide per value, so a subclass's encoder keeps asking every time.\n- **`LifecycleEncoder` isn't sped up.** It makes its own `encodesDirectly` check before calling `super.encode`, so its subtype values still pay for the lookup. It only reaches the cache for values it already decided to encode directly, and those never enter the cache.\n\n`TestSubtypeHandoff`, under both mappers, checks:\n- subtypes encode through their own codecs, the same as encoding them directly, including repeated and mixed classes;\n- an anonymous subclass still encodes as its base after `codecForSubtype` has been called for it;\n- a subclass encoder whose decision depends on the value is asked every time. A temporary mutation that enabled the cache for every encoder failed this test under both mappers.\n\nThe full `morphia-core` suite passes under critter, then reflection (2874 tests each).\n\n## Results (`CodecBenchmark` encode, critter, ns/op, interleaved rounds, 5 forks)\n\nBoth sides of this comparison include #4827's `shouldSerialize` fix. That's the base this change was measured on, and it's independent of this PR.\n\n| | without | with |\n|---|---:|---:|\n| POLYMORPHIC | 3,077 / 3,029 | 2,577 / 2,636 (−15%) |\n| mixed (8 models) | 17,954 / 17,857 | 17,326 / 17,118 (−4%) |\n| SIMPLE | 456 / 441 | 442 / 441 |\n| COLLECTIONS | 6,111 / 6,076 | 6,174 / 6,076 |\n\nEvery fork is within about 5% of its run's score, and allocation is unchanged.\n\n## Decisions to review\n\n- **Not merged with #4827.** The two changes are independent, so they're separate PRs. Their gains add up: POLYMORPHIC critter encode is about 4,100 ns on master, about 3,050 with #4827, and about 2,600 with both.\n- **Backports:** #4832 (2.5.x) and #4833 (2.4.x). The gain there is smaller (2–7% on a rough timing loop), because 2.x looked the subtype codec up in the registry rather than the mapper.",
          "timestamp": "2026-12-14T04:16:42Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/b4b09f3e45cb4269ec6b48cbe5dfb1416c04d11b"
        },
        "date": 1797300183940,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 621.3606386008747,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1695.380889683765,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 5769.920936768342,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 2894.4334860216713,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 373.7402771515711,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 22530.320930296744,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 1728.885624986358,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1812.3014988192606,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 959.8854058779041,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 4476.12447484735,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 431.1988235971634,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1520.708061975119,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 58.73398499671899,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 17742.76159983113,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 15348.368677460983,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 6422.945717822824,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 4789.736375665371,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"reflection\"} )",
            "value": 1139.0501675684186,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"reflection\"} )",
            "value": 295.38775004356273,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 165.1536411,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"reflection\"} )",
            "value": 812.7152674000001,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 670.6235290220586,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1803.5286184794065,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 6057.630089220804,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 3069.3737617841875,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 399.0646043533052,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 23199.92164654947,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 1862.468408579731,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1921.361202306529,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"reflection\"} )",
            "value": 274.38928440000007,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 348.39035769005056,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1259.7838557077375,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 5299.185542749178,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 2165.6075134407506,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 209.05868852576938,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 27733.995953068526,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 1757.352659281179,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1511.4121195321516,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 615.4232719026654,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1659.358629747719,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 2899.2416579965834,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 384.24925259899334,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 349.42935184891934,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1248.0544419947485,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 2138.4204304845293,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 200.87530761385278,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"reflection\"} )",
            "value": 2.7735740518059377,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"reflection\"} )",
            "value": 6.199904520664074,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"reflection\"} )",
            "value": 607.9139431143727,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"reflection\"} )",
            "value": 924.2289785064861,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"reflection\"} )",
            "value": 3154.8330262418876,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1632.9971811532564,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 7504.263349898706,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 663.9001983750929,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1877.3416525064415,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "b36e2a3010e717313c53daa1d7b6369dde9e405f",
          "message": "Reject an update that repeats an operator on a field (#4887)\n\nFixes #4884\n\n## Problem\n\nWhen one update used the same operator twice on a field, only the last\none was sent, with no error. The issue had seen this only for `$pull`.\nEncoding a repeated pair for every operator on unpatched code confirmed\nit for all of them, for example:\n\n| Update | Sent before |\n|---|---|\n| `inc(\"stars\", 1), inc(\"s\", 2)` (`stars` is stored as `s`) | `{$inc:\n{s: 2}}` |\n| `push(\"tags\", \"a\"), push(\"tags\", \"b\")` | `{$push: {tags: \"b\"}}` |\n| `pull(\"results\", eq(\"score\", 1)), pull(\"results\", eq(\"score\", 5))` |\n`{$pull: {results: {score: 5}}}` |\n| `and(\"stars\", 1), or(\"stars\", 2)` | `{$bit: {stars: {or: 2}}}` |\n\n## Fix\n\n`Operations.toDocument`, which builds the update for both `update(..)`\nand `modify(..)`, now throws a `ValidationException` when an operator's\nstored field path is already taken:\n\n> The update repeats $inc on 's'. An update can hold an operator only\nonce per field, so all but the last would be lost.\n\nIt throws while the update is being built, so nothing is sent, and the\nquery can be used again. The same operator on different fields still\nmerges.\n\n## Decisions to review\n\n- **`set` throws too**, as the issue asks. This is the case most likely\nto affect 2.x code, which may set a default and rely on a later `set`\noverriding it.\n- **`set(entity)` with `set(\"field\", ..)`** throws when the entity\nstores that field. Before, whichever came last won. If the entity has\nnothing to store for the field, both are sent, as today.\n- **`and`, `or` and `xor` on one field are now all sent**, as `{$bit:\n{n: {and: .., or: ..}}}`. They can be told apart from a repeat, nothing\nis lost, and a test checks that the server applies them in call order.\nUsing the same one twice throws, and so does mixing them with\n`bit(field, value)`. If you'd rather throw here as well, delete the\n`$bit` branch in `Operations.add`.\n- **Repeats that lose nothing also throw**, such as two `unset` calls on\none field, because the issue covers every operator. Repeating a name\ninside a single `unset(\"a\", \"a\")` is still accepted.\n- **`setOnInsert` with one map** holding both a property's Java name and\nits stored name throws too. It lost a value the same way, inside\n`SetOnInsertOperatorCodec`.\n\n## Operators Morphia adds itself\n\n- **Version `$inc`:** it's skipped when the update already increments\nthe version, so it never repeats.\n- **`merge`:** the default sends one `set(entity)`. With `unsetMissing`\nit sends one `$set` or `$unset` per mapped property. Neither can repeat,\nso a failed check can't leave a raised version on the entity.\n- **Bulk and replace paths** don't build updates this way.\n\n## Found, not fixed\n\n`merge(entity, new InsertOneOptions().unsetMissing(true))` always fails\nfor an entity with a version property: it sends both `$set` and `$inc`\nfor the version, and the server rejects that as a conflict (code 40). I\nreproduced it with this fix removed. It needs its own issue.\n\n## Tests\n\n- `TestUpdateOperations`: every operator repeated through its Java and\nstored names, via `update`, a multi upsert and `modify`, with the stored\ndocument unchanged afterwards; operators that don't repeat; mixed\nbitwise operators; and `set(entity)` with `set(field)`.\n- `TestVersioning`: versions after a rejected update, an explicit\nversion increment, `set(entity)` and `merge`.\n- Full `morphia-core` suite: 3036 tests each under critter and then\nreflection, 0 failures, 25 skipped\n\nNo public signatures or critter output change, and there's no recipe,\nsince fixing a repeat needs a decision about which value was meant. Both\n3.0 migration guides get an entry in\nhttps://github.com/MorphiaOrg/morphia-docs/pull/75 (draft).\n\n## Local review\n\n- Codex on the code, round 1: no findings. It couldn't run the Maven\ntests in its sandbox.\n- Codex on the docs: round 1 had three findings, all fixed; round 2 had\nnone\n- Copilot CLI: not run, because the monthly quota is used up.\n\n🤖 Generated with [Claude Code](https://claude.com/claude-code)",
          "timestamp": "2026-12-21T04:52:21Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/b36e2a3010e717313c53daa1d7b6369dde9e405f"
        },
        "date": 1797868619803,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 532.3240117880811,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1479.0958602636208,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 5311.364364500628,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 2762.9741371975133,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 297.8552369789644,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 21098.674350140933,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 1616.8566726605068,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1506.3922507999678,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 934.4941182053063,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 4053.068174538051,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 375.14405221426136,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1374.1265514985341,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 45.77565726425093,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 15339.675542578061,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 12378.606266332143,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 5664.681791048971,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 3932.4360222050445,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"reflection\"} )",
            "value": 938.9174031548822,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"reflection\"} )",
            "value": 193.37589468989873,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 169.73594599999998,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"reflection\"} )",
            "value": 810.8988670000001,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 533.3585972401381,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1574.7828672551757,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 5964.585399072789,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 2703.4910897594555,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 307.39052211470886,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 21257.928562908095,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 1808.4399463969846,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1563.162278829053,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"reflection\"} )",
            "value": 295.5830886,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 327.49953140752655,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1191.5869235180805,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 4475.539427483533,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 1805.4712660060713,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 196.04661177311198,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 21396.087508949844,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 1407.5069396497877,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1140.4540258326551,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 526.1444634443627,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1541.8952462546702,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 2567.774734320589,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 301.3205766853586,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 306.7118810470075,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1147.5518862327438,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 1770.983910134906,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 192.34750895999133,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"reflection\"} )",
            "value": 2.399464788673299,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"reflection\"} )",
            "value": 5.068244183217274,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"reflection\"} )",
            "value": 516.8868798987555,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"reflection\"} )",
            "value": 808.4200700608828,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"reflection\"} )",
            "value": 2943.494134837755,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1398.1889732154714,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 6363.807510100974,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 567.0692761657946,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1780.6585082764464,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Liu Hao",
            "username": "lll-hhh",
            "email": "169072815+lll-hhh@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "ac8f92984f941677946c342b2174d3b703910483",
          "message": "Advance DocumentReader after terminal BSON values (#4860)\n\n### Summary\n\nFixes #4859.\n\nWhen a load listener receives a `Document`, Morphia decodes entity\ndocuments through `DocumentReader`. The `readMinKey()`, `readMaxKey()`,\nand `readUndefined()` implementations were empty, so the reader remained\nin `State.VALUE`. The next property read then failed with:\n\n`IllegalStateException: readName can only be called when State is NAME,\nnot when State is VALUE.`\n\nThe same entity decodes normally without a listener, and the bug affects\nproperties declared as either the terminal BSON type or `Object` under\nboth the reflection and critter mappers.\n\n### What changed\n\n- Validate that the current BSON type matches `MIN_KEY`, `MAX_KEY`, or\n`UNDEFINED` before advancing the reader, matching the `BsonReader`\ncontract.\n- Throw `BsonInvalidOperationException` for a wrong type without\nconsuming the current value.\n- Add direct reader coverage and extend `CodecHarnessTest` with\n`MinKey`, `MaxKey`, and `BsonUndefined` properties (typed and `Object`\ndeclarations) so listener decoding is compared with plain codec\ndecoding.\n\nThe type-check helpers mirror the pattern proposed for other typed reads\nin #4504. That PR intentionally leaves these three terminal methods\nuntouched; this change stays scoped to #4859.\n\n### Validation\n\n- Before the fix, `DocumentReaderTerminalTest` reproduced 3 errors (the\nreader was not advanced for `MinKey`, `MaxKey`, and `Undefined`) and 1\nfailure (a wrong-type call was accepted).\n- `.\\mvnw.cmd -B -ntp test -pl :morphia-core\n\"-Dtest=CodecHarnessTest,DocumentReaderTerminalTest\"\n\"-Dmorphia.mapper=critter\" \"-Ddeploy.skip=true\"` — 901 passed, 0 failed.\n- The same command with `-Dmorphia.mapper=reflection` — 901 passed, 0\nfailed.\n- `.\\mvnw.cmd -B -ntp test -pl :morphia-core\n\"-Dtest=DocumentReaderTerminalTest\" \"-Ddeploy.skip=true\"` — 4 passed, 0\nfailed.\n- Spotless and `git diff --check` passed.\n\nFull `./mvnw verify` was not run locally; validation focused on the\naffected reader and codec harness parity.\n\nGenerated with [OpenAI Codex](https://openai.com/codex/)\n\n---------\n\nCo-authored-by: Justin Lee <evanchooly@users.noreply.github.com>",
          "timestamp": "2026-12-28T06:05:09Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/ac8f92984f941677946c342b2174d3b703910483"
        },
        "date": 1798478187900,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 624.4894008288096,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1705.0770103419895,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 5723.835184528569,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 2923.691797464855,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 387.57949450147345,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 22774.462941594516,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 1729.2545450412197,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1821.55447143778,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 950.259602021454,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 4486.173448138329,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 429.75764761396545,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1504.248948574468,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"reflection\"} )",
            "value": 59.15770667916944,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 17648.544298337183,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 15166.931356253031,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.decode ( {\"variant\":\"reflection\"} )",
            "value": 6430.217766784437,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.encode ( {\"variant\":\"reflection\"} )",
            "value": 4818.539367366297,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"reflection\"} )",
            "value": 1322.1183532902983,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"reflection\"} )",
            "value": 290.74050588713806,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"reflection\"} )",
            "value": 165.0041322,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"reflection\"} )",
            "value": 884.9925375999999,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 671.3492570799864,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1843.2785484763713,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 6098.007976398055,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 3100.2320370649095,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 407.2911162065658,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 23469.144823821982,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 1853.4979681604216,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1917.7960616737682,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"reflection\"} )",
            "value": 286.5472272,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 353.17236482153993,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1243.1192025908274,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 5280.514276692558,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 2171.6556130030035,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 205.83577265824653,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"reflection\"} )",
            "value": 28384.13957670242,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"reflection\"} )",
            "value": 1754.4090861258042,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"reflection\"} )",
            "value": 1515.3166604775827,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 620.0865008254349,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1670.8510912227132,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 2941.9073367127025,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 375.2400001761199,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 347.3551623508719,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1247.0678373061667,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"reflection\"} )",
            "value": 2145.771241665653,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"reflection\"} )",
            "value": 201.2378461389394,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"reflection\"} )",
            "value": 2.200131600883273,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"reflection\"} )",
            "value": 5.705373381535058,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"reflection\"} )",
            "value": 609.4373866558384,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"reflection\"} )",
            "value": 931.0567100408888,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"reflection\"} )",
            "value": 3164.4229972443327,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 1655.1169488823507,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 7716.799614728097,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"reflection\"} )",
            "value": 668.537549170122,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"reflection\"} )",
            "value": 1856.581863603794,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      }
    ],
    "Mapper: critter": [
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "cc32cd505db2989982b1bfe1004f58698c4fa5fd",
          "message": "Fix critter decode building a new Conversions per property (#4338)\n\n## Problem\nCritter-mapped entities decoded about 10× slower than reflective ones\nand allocated about 15× more per decode. The new mapper benchmarks\n(#4336) surfaced this.\n\nJFR showed almost all the time and allocation inside\n`Conversions.<init>`, called from `PropertyModel.setValue`:\n\n```java\nConversions c = conversions != null ? conversions\n        : new Conversions(Thread.currentThread().getContextClassLoader());\n```\n\nReflective property models get `.conversions(mapper.getConversions())`\nfrom `FieldDiscovery` / `MethodDiscovery`. Critter's generated property\nmodels never had it set. Every property set during decode therefore\nrebuilt the whole conversions registry: a few dozen map entries and\nlambdas.\n\n## Fix\n`CritterEntityModel.configureProperties(mapper)` now also sets\n`property.conversions(mapper.getConversions())`. That method already\nruns at the end of every generated entity-model constructor, AOT and\nruntime alike. Existing AOT output picks up the fix without\nregeneration.\n\n## Results\nIn-memory JMH benchmarks from #4336, JDK 21, short warmed runs:\n\n| decode | reflection | critter before | critter after |\n|---|---:|---:|---:|\n| SIMPLE | 2.6 µs, 3,080 B/op | 25 µs, 46,089 B/op | 2.4 µs, 3,144 B/op\n|\n| NESTED | 12.1 µs, 28,944 B/op | 62 µs, 136,562 B/op | 12.0 µs, 28,864\nB/op |\n\nCOLLECTIONS, POLYMORPHIC and LIFECYCLE also now match reflection for\nboth critter AOT and critter runtime. Encode was never affected.\n\n## Testing\n- Full `morphia-core` suite (Testcontainers MongoDB 8.0.0):\n- `-Dmorphia.mapper=critter`: 1,274 tests, 0 failures, 0 errors, 17\nskipped.\n- `-Dmorphia.mapper=reflection`: 1,274 tests, 0 failures, 0 errors, 17\nskipped.\n- `spotless:apply` makes no changes.\n\n🤖 Generated with [Claude Code](https://claude.com/claude-code)\n\nhttps://claude.ai/code/session_01MExceZHKD4HFFCDa6tXn8g\n\nCo-authored-by: Claude <noreply@anthropic.com>",
          "timestamp": "2026-10-04T01:02:07Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/cc32cd505db2989982b1bfe1004f58698c4fa5fd"
        },
        "date": 1791082003404,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 920.8526157450307,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 4670.580064221319,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 13082.725350475675,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 10128.72730217114,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 673.0829763956377,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 754.9703919329434,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2469.8264202817572,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 7097.051404640314,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4805.459637108781,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 777.1477699703448,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 2029.5478437392146,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 243.2483004,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "6853f62f6b5e4968779a8476a3736cecb71402d1",
          "message": "Create the critter class loader lazily and drop its ByteBuddy base class (#4344)\n\n## Problem\n\nAfter #4342 and #4343, every benchmark model loads from AOT, but\ncritter's `coldStart` was still about 12% slower than reflection. The\ncause was `CritterMapper`'s constructor, which always creates a\n`CritterClassLoader`, even when every model is pre-generated and the\nloader is never used.\n\n`CritterClassLoader` extended ByteBuddy's\n`ByteArrayClassLoader.ChildFirst`, so creating one initialized a large\npart of ByteBuddy on every cold start. Diffing the classes loaded by a\ncold `mappedMapper` call against reflection showed 79 ByteBuddy classes,\nplus JDK dynamic proxies and classes like `Process`, `Console` and\n`ResourceBundle` that nothing else needs. Constructing a\n`CritterClassLoader` alone cost about 43–60 ms in a fresh JVM.\n\n## Fix\n\n- **Lazy loader:** `CritterMapper` creates its `CritterClassLoader` the\nfirst time a model has to be generated at runtime. Copies of a mapper\nshare one holder, so they still share one loader.\n- **No ByteBuddy base class:** `CritterClassLoader` is now a plain\n`ClassLoader`. It keeps the behavior that generated code relies on:\n- registered classes and `dev.morphia.critter.*` classes load\nchild-first; everything else goes to the parent\n- a class's bytes are released once it is defined, as with ByteBuddy's\ndefault `LATENT` persistence\n- `getResource`/`getResourceAsStream` return `null` for the `.class`\nfile of a registered or child-defined class; `getResources` still lists\nthe parent's copy, as before\n\nByteBuddy is still a dependency because `ReferenceCodec` uses it for\nlazy reference proxies.\n\n`CritterClassLoaderTest` pins this contract. I wrote it first and\nconfirmed it passes against the old ByteBuddy-based loader, then against\nthe new one.\n\nOne behavior change: the no-arg-loader constructor used to pass the\n`CritterClassLoader` to `AbstractMapper` as the mapper's class loader,\nwhich is used for `Conversions`, `DiscriminatorLookup` and package\nscanning. It now passes the context class loader directly. Most classes\nresolve the same way, because the old loader delegated them to the\nparent. `dev.morphia.critter.*` classes looked up by name are the\nexception: the old loader would have returned a second copy of those,\ndistinct from the mapped class.\n\n## Results\n\nJMH `MappingBenchmark.coldStart`, 20 forks:\n\n| | master | this PR |\n|---|---:|---:|\n| critter | 224.8 ± 8.1 ms | **197.5 ± 4.5 ms** |\n| critter-runtime | 241.4 ± 5.3 ms | 229.6 ± 19.1 ms |\n| reflection | 133.8 ± 4.1 ms | n/a |\n\nOn master alone most of the critter gap is the types that still fall\nback to runtime generation, which #4342 and #4343 fix. With all three\nchanges combined, critter's `coldStart` measured 125.4 ± 1.5 ms against\n128.6 ± 2.7 ms for reflection. A control run without the lazy loader\nmeasured 160.9 ± 16.8 ms. That combined measurement used the lazy loader\nwith the old ByteBuddy base class; once the loader is never created, the\nbase class makes no difference there.\n\n## Testing\n\n- New `CritterClassLoaderTest`: passes against both the old and new\nloader.\n- Full `morphia-core` suite with regenerated AOT test models and\n`-Dmorphia.mapper=critter`: 1279 run, 0 failures. The 33 AOT-skipped\ntest entities go through runtime generation, so this exercises the new\nloader.\n- Full `morphia-core` suite with `-Dmorphia.mapper=reflection`: 1279\nrun, 0 failures.\n- critter-maven unit tests (5) and invoker ITs (3) pass.",
          "timestamp": "2026-10-04T22:40:04Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/6853f62f6b5e4968779a8476a3736cecb71402d1"
        },
        "date": 1791154343812,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1229.829400601801,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 6588.496939157238,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 17976.654965046644,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 13803.47911208432,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 844.251595615702,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 960.913828602408,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 3337.8902801313543,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9472.897559603065,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 6927.456396312493,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 982.2851686253099,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 33.177077577108626,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 173.68556569999998,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "0a5812f93e9bff88cdb6e7a51d3712fec43d349d",
          "message": "Test critter's pre-generated models in pull-request CI (#4370)\n\nAdds a **Critter (AOT)** job to the Pull Requests workflow, so pull\nrequests exercise critter's pre-generated models and not only runtime\ngeneration.\n\n### Why\n- **Today's PR job:** the shared workflow behind `Build` runs a plain\n`install -Dmorphia.mapper=critter`. Core's build doesn't run\ncritter-maven, so there are no pre-generated models and critter\ngenerates every model at runtime. That's how #4366's AOT record tests\nfailed in PR CI.\n- **Push builds:** branches pushed to this repo also run `build.yml`.\nThat workflow generates the models and tests against them, so same-repo\nPRs did get AOT coverage there.\n- **Forks:** pull requests from forks only run this workflow, so they\nnever tested the AOT path.\n\n### What the job does\nIt mirrors `build.yml`:\n1. `install -DskipTests`\n2. `generate-test-models` in `core`\n3. `surefire:test -Dmorphia.mapper=critter`, which doesn't recompile.\nRecompiling would replace the woven classes and leave stale models\n(`NoSuchMethodError: __readXxx`).\n\nThe existing `Build` job is unchanged. It keeps running critter with\nruntime generation for every model, which, together with `Coverage\nReport (critter)` in `build.yml`, is the only full-suite run of the\nruntime tier. The two jobs cover the two critter tiers.\n\n### Verified locally\n- The workflow parses.\n- I ran the job's three commands as written: `BUILD SUCCESS` across the\nreactor.\n- Core ran 1313 tests against the generated models (0 failures, 16\nskipped). The `Aot*` record fixtures got their models, and their\nAOT-tier checks passed.\n\nThis PR's own CI runs the new job, since `pull_request` uses the\nworkflow from the PR.\n\nThe new job isn't a required check. If it should block merges, add\n`Critter (AOT)` to master's required status checks.\n\nFixes #4369",
          "timestamp": "2026-10-06T04:17:28Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/0a5812f93e9bff88cdb6e7a51d3712fec43d349d"
        },
        "date": 1791260731893,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 955.1584054507649,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2930.062938758631,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9149.694673389207,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 5584.103156634913,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 821.3508778010213,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 689.763194805821,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2259.0833176543674,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 7492.747877047314,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4124.784895590767,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 755.6151809365316,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 32.55021344077561,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 180.0587418,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "30554c3d4561e2db62ccbe1b45bd138b69a48bee",
          "message": "Cache entity codecs in a ConcurrentHashMap (plan item 2.8) (#4397)\n\nPlan item **2.8** (review D8). This completes the Phase 2 fixes. 2.5\nships with 3.8, as the plan says.\n\n## The bug\n`MorphiaCodecProvider.codecs` was a plain `HashMap`, and `get` mutated\nit on every miss. With concurrent first use of an entity type, a\n`HashMap` can be corrupted. Even when it isn't, every thread that missed\nbuilt its own `MorphiaCodec` and stored it, overwriting the others, so\ncallers ended up holding different codec instances for the same type.\n\n## Change\n`codecs` is a `ConcurrentHashMap`. On a miss, `get` builds the codec and\nstores it with `putIfAbsent`. If another thread stored one first, it\nreturns that one, so every caller shares a single codec per type.\n\nIt doesn't use `computeIfAbsent`, as the plan says: building a codec\nlooks up other codecs, and those lookups can land back in this provider,\nwhich isn't allowed inside a `ConcurrentHashMap` compute.\n\n## Tests\n`CodecHarnessTest.concurrentCodecLookupsShareOneCodec` runs under both\nmappers. For 20 fresh providers, 8 threads released together call\n`provider.get(HarnessScalars.class, registry)`, and the test asserts\nthat all of them get the same codec. It failed before the fix:\n*\"REFLECTION: every lookup should get the one cached codec\"*.\n\nThe core and Kotlin suites pass with `-Dmorphia.mapper=critter` and with\nreflection: 1483 + 5 tests, 0 failures.\n\n## Decisions to review\n1. **Recursive self-lookups now keep the inner codec.** If building a\ntype's codec recursively looks up that same type, the inner lookup\nstores its codec first, and the outer one is discarded. Before, the\nouter one overwrote it. Both are fully built codecs for the same model.",
          "timestamp": "2026-10-15T12:51:23Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/30554c3d4561e2db62ccbe1b45bd138b69a48bee"
        },
        "date": 1792078860940,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1009.0704824831987,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2556.2406910036725,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 7193.910437956433,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4309.50681667942,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 833.0614130206525,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 56324.05140180404,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2167.178029479366,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2367.723807093472,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1006.7813986988222,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2572.1514996759956,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 7611.372481302718,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4678.279567734736,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 843.6120628259562,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 56010.93637931683,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2214.140613373402,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2406.094128953828,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 513.8333955706249,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1664.4870099866835,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 5401.9401034473985,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 2974.5914642417983,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 559.5601627343802,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 63730.10897567194,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1420.8888326559,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1145.582559513155,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter\"} )",
            "value": 18.647274639968405,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter\"} )",
            "value": 23.429602998457923,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter\"} )",
            "value": 1018.6856281234083,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter\"} )",
            "value": 1039.3529166113444,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter\"} )",
            "value": 3524.0899645482614,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 2221.5441312097387,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 10519.455270463915,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1843.6820238311648,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 7812.944788206371,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 27.504422270555885,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 23346.278324610037,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 15587.988871208485,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter\"} )",
            "value": 2276.5211403142844,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter\"} )",
            "value": 630.6640039586567,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 143.33285210000003,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter\"} )",
            "value": 1914.228388,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter\"} )",
            "value": 291.86428420000004,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "23772b843402736f12140e1b77298b2978746561",
          "message": "Read and write primitive arrays without boxing (plan item 3.16) (#4422)\n\nPlan item **3.16** (review B7).\n\n## The problem\n`TypedArrayCodec` handles `double[]`, `int[]`, `long[]`, `float[]`,\n`short[]`, `boolean[]` and `char[]`, plus the matching wrapper arrays.\nIt treated every element as an object:\n- **encode:** `Array.get` (boxes), then the boxed component codec;\n- **decode:** the boxed component codec, `ArrayList.add`, then\n`Array.set` for every element of a new array.\n\nFor a `double[1536]` embedding, that is 1,536 boxed `Double`s each way,\nplus the list.\n\n## Change\n- **`TypedArrayCodec.of(datastore, type)`** returns a specialized codec\nfor each primitive component type. `MorphiaTypesCodecProvider` uses it.\nWrapper component types keep the general codec.\n- **Encode** writes each element directly: `writeDouble`, `writeInt32`,\n`writeInt64`, `writeBoolean`, and `writeString` for `char`. This is\nexactly what the driver's `DoubleCodec`/`IntegerCodec`/… write,\nincluding `float` → `writeDouble` and `short` → `writeInt32`.\n- **Decode** reads an element stored as the component's native BSON type\nstraight into a primitive buffer: `DOUBLE` for `double`/`float`, `INT32`\nfor `int`/`short`, `INT64` for `long`.\n- **Any other BSON type** goes through the driver's codec for that\nelement, so numeric conversions (e.g. an `INT32` in a `double[]`, or a\nwhole-number `DOUBLE` in an `int[]`) and their errors are unchanged.\nThis is the boxed fallback the plan asks for.\n- The `float` and `short` fast paths repeat the range checks\n`FloatCodec`/`ShortCodec` make, with the same exception and message.\n  - `boolean[]` reads with `readBoolean`, as `BooleanCodec` does.\n- `char[]` still goes through `CharacterCodec`, which keeps its\nstring-length checks. `Character.valueOf` caches the ASCII range, so\nthis rarely allocates.\n- **The decode buffer starts at the length of the last array that codec\ndecoded,** capped at 65,536 elements. Arrays of one property tend to\nshare a length, such as an embedding's dimension, so the usual case\nallocates the result once, with no growth and no final copy.\n- **The fast paths apply only while the component codec is the driver's\nown class.** If an application registers its own codec for `double` (or\n`Double`) through `MorphiaConfig.codecProvider`, the array codec uses\nthe original boxed path through that codec.\n- **The general (wrapper) path** loops over `Object[]` instead of\ncalling `Array.get`, and builds the typed array with `list.toArray(T[])`\ninstead of `Array.set`.\n\n## Tests\n- **New `TestPrimitiveArrayCodecs`** compares the new codecs against a\ncopy of the old algorithm, for all 14 component types, primitive and\nwrapper:\n- **decode, element by element,** across 41 BSON values:\n`INT32`/`INT64`/`DOUBLE`/`DECIMAL128` at and past every type's range\nlimits, `-0.0`, NaN, ±∞, `Float.MAX_VALUE` × 2, fractional values,\n`null`, one- and two-character and empty strings, and booleans. Each has\nto give the same array, or **fail with the same exception class and\nmessage**.\n- **decode, whole arrays,** of sizes 0, 1, 15, 16, 17, 32 and 40+, using\nevery element that decodes on its own, mixed together. The sizes run in\nsequence on one codec, so the length hint grows and shrinks.\n- **encode** of sample arrays, including the extremes, NaN, `-0.0`,\n`char` `\\u0000`/`ï¿¿`, empty and 40-element arrays, and wrapper arrays\nwith `null`s. Each one is read back and compared with what the old\nalgorithm gives.\n- **a replaced component codec:** a `double` codec that stores tenths as\n`INT64` still sees every element, both ways.\n- It **passes on `master` too**, so it pins existing behavior. Dropping\nthe `short` range check makes it fail.\n- The harness's `HarnessArrays` fixtures and the existing `*MappingTest`\nprimitive tests are unchanged and pass.\n- The core and Kotlin suites pass with `-Dmorphia.mapper=critter` and\nwith reflection: 1532 + 5 tests, 0 failures.\n\n## JMH: `CodecBenchmark` ARRAYS, `master` (`26b10d99ec6`) vs this branch\n`ArraysEntity` holds a `double[1536]` and a `String[20]`, and only the\n`double[]` uses this codec. Same machine, `-prof gc`, master and this\nbranch alternating, two rounds each.\n| variant | benchmark | master ns/op (2 runs) | this branch ns/op (2\nruns) | master B/op | this branch B/op |\n|---|---|---|---|---:|---:|\n| reflection | encode | 97,456 ± 949, 99,591 ± 2,850 | 31,332 ± 350,\n31,637 ± 452 | 135,587 | 98,721 |\n| critter | encode | 97,780 ± 949, 97,990 ± 1,983 | 32,225 ± 503, 31,722\n± 498 | 139,875 | 98,721 |\n| reflection | decode | 68,485 ± 569, 68,547 ± 1,020 | 26,585 ± 321,\n26,434 ± 238 | 74,858 | 15,569 |\n| critter | decode | 68,580 ± 806, 67,753 ± 648 | 26,426 ± 268, 28,224 ±\n2,747 | 74,849–74,858 | 15,569 |\n\n- **Encode is 3.1× faster**, matching the review's 3.0×.\n- **Decode is 2.6× faster and allocates 79% less.** The review measured\n2.4×.\n- Without the length hint, decode was 2.25× faster at 48,337 B/op.\nNearly all of that was the buffer doubling from 16 to 2,048.\n- With the hint, what's left is essentially the `double[1536]` itself\n(12.3 KB) and the strings.\n- **`MixedCodecBenchmark`,** which has no primitive arrays, is unchanged\n(within noise) and serves as a control.\n\n## Decisions to review\n1. **The length hint.** Each primitive codec remembers the length of the\nlast array it decoded and starts its next buffer at that size, capped at\n65,536 elements. The field is a plain `int`: a value raced in from\nanother thread only costs a resize. The cap bounds the up-front\nover-allocation after a single huge array to 512 KB, for a `double[]`.\nIt is per codec, which means per datastore and component type, not per\nproperty, so two `double[]` properties of different lengths will share\nit and still grow. It's a one-line change to drop if you'd rather keep\nit simpler.\n2. **The fast path is skipped when the component codec isn't the\ndriver's.** It checks the exact class (`DoubleCodec.class`, …), so a\nsubclass also gets the boxed path. I'd rather give a custom codec the\nslow path than bypass it.\n3. **I left `ArrayCodec` alone.** It handles arrays of other types, e.g.\nthe benchmark's `String[]`, and the review suggested building its typed\narray directly. 3.5 already cached its component codec, and the plan\nitem scopes this to `TypedArrayCodec`.\n4. **The wrapper decode path uses `list.toArray(T[])`.** If a custom\ncomponent codec returned the wrong element type, that now throws\n`ArrayStoreException` where `Array.set` threw\n`IllegalArgumentException`. Driver codecs can't do this.\n5. **Two quirks that already exist** turned up while writing the\nround-trip test. They're unchanged, and the test pins them:\n- a wrapper array with `null` elements (e.g. `Integer[] {1, null}`)\nencodes the nulls, but can't be read back: the component codecs reject\n`NULL`;\n- a `float[]` holding ±∞ encodes, but `FloatCodec` rejects ±∞ on decode,\nwhile NaN passes.\n\n   Both would be separate issues if you want them fixed.",
          "timestamp": "2026-10-30T15:48:43Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/23772b843402736f12140e1b77298b2978746561"
        },
        "date": 1793381397508,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 947.078325791642,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2831.429800626561,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 8453.836664337685,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4863.532998410933,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 908.6874510163424,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 29895.95154199238,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2452.6172434488517,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2237.371293829044,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 975.9632605176545,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2890.980145224005,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9003.242262383392,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 5270.732703623536,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 927.9967848382846,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 30523.102714931174,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2526.2860039563748,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2282.6281356161335,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 685.1398770185904,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2364.403074596305,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 7531.2018165026,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 3842.4416141843167,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 644.006808749203,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 32691.701158906562,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1906.3374189686608,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1396.6841810877415,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter\"} )",
            "value": 22.414862875188028,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter\"} )",
            "value": 31.299266402765106,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter\"} )",
            "value": 934.5497529233792,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter\"} )",
            "value": 1085.0523087498775,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter\"} )",
            "value": 4261.413501615508,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1731.8988791822399,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 8318.074837647864,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1384.2166067746289,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 6524.692287780124,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 31.742012455636097,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 27389.292651619144,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 22521.817525851722,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter\"} )",
            "value": 1264.2849616741732,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter\"} )",
            "value": 230.72034941432793,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 184.024883,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter\"} )",
            "value": 1026.3587997999998,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter\"} )",
            "value": 374.573891,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "f283c310889dc25853d428fc60170f92e2c5043f",
          "message": "Recognize discriminators under an entity's own key in untyped values (#4470)\n\nCloses #4463. Follow-up to D12 (#4454).\n\n## Problem\n\nAn entity can store its discriminator under its own key with\n`@Entity(discriminatorKey = \"...\")`. `ObjectCodec` decides whether a\nstored document is an entity when nothing else says what type it is. It\nlooked only for the configured key (`MorphiaConfig.discriminatorKey()`,\n`_t` by default).\n\nThe issue asked for a test of each path first, to pin down where users\nsee this:\n- **Untyped values: broken.** An entity using its own key, held by a\nfield of type `Object`, a `List<Object>` or a `Map<String, Object>`,\nloaded back as a `Document`. The same entity under the configured key\nloaded as itself. The new `untypedValuesLoadAsTheirEntity` fails on\nmaster with `expected: <OwnKeyKind(a)> but was:\n<Document{{_kind=…OwnKeyKind, name=a}}>`.\n- **Ids stored as documents: worked.** That covers references (eager,\nlazy, id-only, collections), typed id fields, and reference cycles\nthrough such an id. Both the decode session's keys and the references'\nids left them as `Document`s, so the two sides matched.\n\n## Changes\n\n- **`DiscriminatorLookup`** records, as each model registers, the key it\nstores its discriminator under (for models that use one).\n- `isKey(configuredKey, name)`: whether a string under this field name\nmay be a discriminator.\n  - `lookup(configuredKey, name, value)`:\n- Under the configured key, it resolves exactly as before, including the\n`Class.forName` fallback and its error.\n- Under an entity's own key, it resolves only if the value is exactly\nthat entity's discriminator. Anything else returns `null`, so the\ndocument stays a document.\n- **`ObjectCodec`** uses it for untyped values, so an entity under its\nown key loads as itself.\n- **Ids stored as documents are deliberately unchanged.**\n`ObjectCodec.forIds(registry)` returns an id-mode codec that honors only\nthe configured key, which is the old behavior. Every place that reads an\nid stored as a document uses it:\n- the decode session's keys (`EntityDecoder`'s\n`readKey`/`scanForId`/`peekId`);\n  - `ReferenceCodec` for a single reference's id;\n  - `ReferenceCodec` for a `DBRef`'s id;\n- an id property typed `Object` (`@Id Object id`), whose codec in the\nplan is the id-mode one. Otherwise it would decode an own-key id as an\nentity while references look it up as a `Document` (found in Copilot's\nsecond round).\n\n`ReferenceCodec.processId` and `EntityDecoder.decodesAsEntity` are as on\nmaster.\n\n### Why ids are left alone (Copilot review, round 1)\n\nThe first version of this PR applied own keys to ids too, changing\n`ObjectCodec`, `processId` and `decodesAsEntity` together, as the issue\nproposed. Copilot found three ways that broke own-key ids that worked on\nmaster, and new tests confirm each:\n- **A lifecycle owner** whose id has its own key isn't registered in the\nsession before its properties decode. `decodesAsEntity` says not to read\nan entity id ahead, so an eager self-reference overflows the stack.\n- **An `idOnly` `Map` of references** looks up its values as raw\n`Document`s while the session now holds id instances, so the cycle never\ncloses and the stack overflows.\n- **An owner without callbacks** reads its own-key id as an entity once\nfor the session key and again for the property, so the id's `@PostLoad`\nruns twice.\n\nUsers don't hit any of these with own-key ids, because those ids stay\n`Document`s on both sides. Converting them to entities brings in\nproblems that ids under the **configured** key already have on master. A\nscratch run of the same three scenarios with `_t`-keyed compound ids\ngives two stack overflows and a doubled `@PostLoad`. Making ids entities\nsafely needs a design for session keys: probably a canonical raw form on\nboth sides, plus callback-safe key reads. That's a separate change,\ntracked in #4471, #4472 and #4473 for the configured-key cases. So this\nPR fixes the user-visible bug, untyped values, and keeps every id path\nexactly as it was.\n\n## ⚠️ Behavior change\n\n**An untyped document can now load as an entity where it used to stay a\n`Document`.** A stored document in an untyped place (`Object`,\n`List<Object>`, `Map<String, Object>`) loads as an entity when two\nthings hold:\n- it has a string field named like an entity's own discriminator key;\n- the field holds **exactly that entity's discriminator**.\n\nFor example, with `@Entity(discriminatorKey = \"type\", discriminator =\n\"PNG\") class Png` (`dev.morphia.test.models.Png` is one), `{type: \"PNG\",\n…}` in a `Map<String, Object>` now loads as a `Png`. That's the fix for\nentities stored there. But plain user data that happens to match would\nalso convert.\n\nThe match is deliberately narrow:\n- the field must be a key some mapped entity declares;\n- the value must be a string;\n- it must be that same entity's discriminator.\n\nA `type: \"something else\"`, a `type: 5`, or another entity's\ndiscriminator under that key leaves the document alone.\n`documentsWithAFieldOfThatNameStayDocuments` covers those three. This is\nthe rule that has always applied to the configured `_t` key, extended to\nthe keys entities choose themselves.\n\nMigration note: MorphiaOrg/morphia-docs#26 adds \"Untyped values and\nper-entity discriminator keys\" to the 3.0 migration page. It describes\nthis change and what to check. #4459 (the 2.5 → 3.0 audit) should pick\nit up too.\n\n## Decisions to review\n\n- **Untyped values only, not ids.** See above.\n- **Exact match on the entity's own key**, not any registered\ndiscriminator under any declared key. That keeps plain documents from\nconverting as far as possible.\n- **The configured key is unchanged,** in untyped values and in ids.\n- **Field order decides between two discriminators.** An untyped\ndocument holding discriminators under both the configured key and an\nentity's own key resolves by whichever comes first, as `ObjectCodec`\nalready stopped at the first match. Morphia never writes both for one\nentity. Since ids only honor the configured key, this can't make the\nsession and references disagree. Scanning every field to prefer one key\nwasn't worth the cost for documents Morphia doesn't produce.\n- **`ObjectCodec.forIds` only swaps in the id mode for Morphia's own\n`ObjectCodec`** (exact class). A subclass a provider supplies keeps\nreading ids its own way (found in Copilot's round 3; covered by\n`aCustomObjectCodecStillReadsIds`).\n- **Known limitation, not addressed:** an id typed as a `Map` whose\nvalues include an entity with its own key. The id property decodes such\na nested value as the entity, while the session key keeps it a\n`Document`. Copilot's third-round summary hinted at this without an\ninline comment, and I haven't reproduced it. It falls under the\nsession-key design in #4471–#4473.\n- **Only mapped entities are recognized.** A key is known once its\nentity is mapped, which with the default package scan happens at\nstartup.\n\n## Testing\n\nNew `TestOwnDiscriminatorKey`, run against a server:\n- `untypedValuesLoadAsTheirEntity`: an `Object` field, a `List<Object>`\nand a `Map<String, Object>` holding an entity with its own key, plus a\ncontrol under the configured key. **Fails on master.**\n- `documentsWithAFieldOfThatNameStayDocuments`: plain documents whose\n`_kind` field holds a non-discriminator string, a number, or another\nentity's discriminator all stay `Document`s.\n- Guards that own-key ids behave as on master. Each passes on master,\nand the last three **failed on this PR's first version**:\n- `referencesByAnIdWithItsOwnKey`: eager, lazy, id-only and list\nreferences;\n  - `anIdWithItsOwnKeyLoadsOnce`: a lifecycle owner;\n- `aLifecycleOwnerClosesACycleThroughAnIdWithItsOwnKey`: the review's\nfirst case;\n  - `aMapOfReferencesClosesACycleThroughAnIdWithItsOwnKey`: its second;\n  - `anIdWithItsOwnKeyLoadsOnceUnderAnOwnerWithoutCallbacks`: its third.\n- `aListOfReferencesFindsTargetsWithAnUntypedIdWithItsOwnKey`: an `@Id\nObject id` holding an own-key id, referenced only from a list. It came\nback empty on the second version (Copilot's round 2) and is found now.\n\nAlso:\n- `TestDiscriminatorResolution.discriminatorsResolveUnderTheirOwnKey`\nunit-tests `isKey`/`lookup` on both mappers.\n- `TestReferences.compoundIdsWithTheirOwnDiscriminatorKeyCloseCycles`\n(from D12) still passes.\n- Core suite passes with `critter` and with `reflection` (2,535 tests,\n16 skipped).\n- Local Copilot CLI review, one round, on the first version. It found a\nmisplaced javadoc and a configured-key inconsistency in\n`decodesAsEntity`. Both are moot now, since that code is back to master.\n\n## Benchmarks\n\nNone run. The changed code only runs for untyped values, meaning\n`ObjectCodec` on a document, and none of the benchmark models has one.\nIn the scan, the added cost per field is one `getCurrentBsonType()`,\nplus a set lookup for string fields. Id reads take the same path as\nbefore.",
          "timestamp": "2026-11-11T06:35:39Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/f283c310889dc25853d428fc60170f92e2c5043f"
        },
        "date": 1794380529350,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 890.7429855952448,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2837.4273388482475,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9592.786800246628,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4649.632536016718,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 557.3440016103054,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 34899.481492559506,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2829.165873948858,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2573.1484829621063,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 899.0844472142963,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2756.485864235166,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9746.511504946238,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4625.043897642229,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 572.4866394181032,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 35180.62721229023,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2905.0930690930554,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2628.0574180300437,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 836.2849608530848,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2581.8965641780205,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9069.02609606779,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4642.95799378135,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 409.6224079425679,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 40451.58419020888,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2488.5883796939775,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1857.674848523374,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter\"} )",
            "value": 4.3532665998736,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter\"} )",
            "value": 8.785050567211037,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter\"} )",
            "value": 871.9193386263496,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter\"} )",
            "value": 1327.668140169852,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter\"} )",
            "value": 5388.279946748999,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 2223.3917545638847,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 10184.681114503179,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 932.2289658236126,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2922.132317943676,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1778.1987950041669,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 7581.1119469101395,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 885.2395017317228,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2744.793477230795,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 20.805329402444816,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 26965.14634719324,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 25563.5200669159,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter\"} )",
            "value": 1550.1088261559048,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter\"} )",
            "value": 351.07896007026443,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 231.5385824,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter\"} )",
            "value": 1198.4044594000002,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter\"} )",
            "value": 395.6936668,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "1ff98e9eebbf9bf81680d3cd4c85f33167ba20c6",
          "message": "Fix stack overflow for recursive embedded types (#4510)\n\nPreserve the supplied codec registry during property resolution to retain cycle detection for recursive entity types. Add persistence regressions for recursive fields, containers, refresh, and custom codecs.",
          "timestamp": "2026-11-16T02:59:33Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/1ff98e9eebbf9bf81680d3cd4c85f33167ba20c6"
        },
        "date": 1794845360527,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 892.5259863821474,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2824.8610714483375,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9526.552547369914,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4616.548650042978,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 561.6270309113263,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 34707.46486966691,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2833.1078761498457,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2524.8272141096295,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 27016.93346963831,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 25563.582360693545,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter\"} )",
            "value": 1578.3832688192585,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter\"} )",
            "value": 353.82585738283086,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 238.19722190000002,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter\"} )",
            "value": 1210.559607,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter\"} )",
            "value": 407.2315574,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 890.4019570878778,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2960.652711584784,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9785.348079098756,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4816.3404868610505,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 597.6096681152461,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 35144.6413523515,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2884.0791173905136,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2620.584569692121,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 843.952091534446,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2599.925598352471,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9116.898485359881,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4701.136727047581,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 413.9052302749335,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 39891.58040953832,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2528.9500014004675,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1833.5107263958323,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter\"} )",
            "value": 4.352365732017927,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter\"} )",
            "value": 8.843568021856312,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter\"} )",
            "value": 882.413492960433,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter\"} )",
            "value": 1357.700138165457,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter\"} )",
            "value": 5167.741370862802,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 2179.1822640133473,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 10052.155099587702,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 961.6013828297056,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2952.444079556802,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1760.7768376367062,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 7301.692022138945,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 888.625389052761,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2795.3332481745415,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 23.139145862564977,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "dependabot[bot]",
            "username": "dependabot[bot]",
            "email": "49699333+dependabot[bot]@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "05759847a73c50e1444ddf35163c18b7bea69bcf",
          "message": "Bump the maven-dependencies group with 4 updates (#4526)\n\nBumps the maven-dependencies group with 4 updates:\n[ch.qos.logback:logback-classic](https://github.com/qos-ch/logback),\n[com.google.devtools.ksp:symbol-processing-api](https://github.com/google/ksp),\n[com.google.devtools.ksp:symbol-processing-common-deps](https://github.com/google/ksp)\nand\n[com.google.devtools.ksp:symbol-processing-aa-embeddable](https://github.com/google/ksp).\n\nUpdates `ch.qos.logback:logback-classic` from 1.6.6 to 1.6.7\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/qos-ch/logback/releases\">ch.qos.logback:logback-classic's\nreleases</a>.</em></p>\n<blockquote>\n<h2>Logback 1.6.7</h2>\n<h3>2026-11-14 Release of logback version 1.6.7</h3>\n<p>• The <code>scan</code> attribute of the\n<code>&lt;propertiesConfigurator&gt;</code> element, when\nset, now takes precedence over the <code>scan</code> attribute of the\ntop-level\n<code>&lt;configuration&gt;</code> element, in both directions. With\n<code>scan=&quot;true&quot;</code>\nand scanning disabled or unset at the top level, the properties file\nis now actually monitored for changes. Previously, the file was\nadded to the watch list but no task ever polled it. The scan period\nis taken from the <code>scanPeriod</code> attribute of the top-level\n<code>&lt;configuration&gt;</code> element. Conversely, with\n<code>scan=&quot;false&quot;</code> and\n<code>scan=&quot;true&quot;</code> at the top level, the properties file\nis no longer\nmonitored. Moreover, when several <code>&lt;propertiesConfigurator\nscan=&quot;true&quot;&gt;</code>\nelements are present without top-level scanning, all\nthe referenced files are now monitored. Previously, only the last\none was.</p>\n<p>• Two new modules, <em>logback-core-kryo</em> and\n<em>logback-classic-kryo</em>,\nencode and decode logging events with the <a\nhref=\"https://github.com/EsotericSoftware/kryo\">Kryo 5</a> serialization\nlibrary. <a\nhref=\"https://logback.qos.ch/manual/encoders.html#KryoEncoder\"><code>KryoEncoder</code></a>\nwrites <code>ILoggingEvent</code> instances into a\n<strong>compact binary stream</strong> and <code>KryoDecoder</code>\nreads them back. The\nstream is framed so that the decoder can recover from torn or truncated\nwrites, for example after a crash of the application. Both modules\nrequire\nJava 11 and ship with JPMS module descriptors, namely\n<code>ch.qos.logback.core.kryo</code>\nand <code>ch.qos.logback.classic.kryo</code>. See also the relevant\ndocumentation\nat <a\nhref=\"https://logback.qos.ch/manual/encoders.html#KryoEncoder\">KryoEncoder</a>.</p>\n<p>• Added the <code>toBooleanObject(String, Boolean)</code> and\n<code>toLopsidedBooleanObject</code> methods in\n<code>OptionHelper</code>.</p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/8b97c2fe6dd0cfa298ed3c3dd4f500b942edc63a\"><code>8b97c2f</code></a>\nprepare release 1.6.7</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/764b5c4613edb5c0920edfe7ff2404e778a0f0f1\"><code>764b5c4</code></a>\nkryo: use stream version 0 when KryoEncoder is set to Vanilla</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/b29f465c3a3556a5432f768d37f0b3e127ebc076\"><code>b29f465</code></a>\nkryo: remove V3 and V4 stream encodings, keep Vanilla and V5</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/d42c0129146630e7d769e9e8c2261bb68a3c04e5\"><code>d42c012</code></a>\nadd logback-core-kryo and logback-classic-kryo modules</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/069d51abcd1549d67f872fc4a315d585150f8087\"><code>069d51a</code></a>\nremove dead code</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/271d89c82cad3b7071478610e2eea2013210bb6f\"><code>271d89c</code></a>\nhonor scan attribute of &lt;propertiesConfigurator&gt; in both\ndirections</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/b01611fddfddd58ff03be4c7cbb37b6a4e7161ca\"><code>b01611f</code></a>\nadded a OptionHelper#toLopsidedBooleanObject</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/b1267ca05580340c42aca3985394de6e9093e501\"><code>b1267ca</code></a>\nstart work on 1.6.7-SNAPSHOT</li>\n<li>See full diff in <a\nhref=\"https://github.com/qos-ch/logback/compare/v_1.6.6...v_1.6.7\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-api` from 2.3.13 to\n2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-api's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-common-deps` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-common-deps's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-aa-embeddable` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-aa-embeddable's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-common-deps` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-common-deps's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-aa-embeddable` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-aa-embeddable's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\n\nDependabot will resolve any conflicts with this PR as long as you don't\nalter it yourself. You can also trigger a rebase manually by commenting\n`@dependabot rebase`.\n\n[//]: # (dependabot-automerge-start)\n[//]: # (dependabot-automerge-end)\n\n---\n\n<details>\n<summary>Dependabot commands and options</summary>\n<br />\n\nYou can trigger Dependabot actions by commenting on this PR:\n- `@dependabot rebase` will rebase this PR\n- `@dependabot recreate` will recreate this PR, overwriting any edits\nthat have been made to it\n- `@dependabot show <dependency name> ignore conditions` will show all\nof the ignore conditions of the specified dependency\n- `@dependabot ignore <dependency name> major version` will close this\ngroup update PR and stop Dependabot creating any more for the specific\ndependency's major version (unless you unignore this specific\ndependency's major version or upgrade to it yourself)\n- `@dependabot ignore <dependency name> minor version` will close this\ngroup update PR and stop Dependabot creating any more for the specific\ndependency's minor version (unless you unignore this specific\ndependency's minor version or upgrade to it yourself)\n- `@dependabot ignore <dependency name>` will close this group update PR\nand stop Dependabot creating any more for the specific dependency\n(unless you unignore this specific dependency or upgrade to it yourself)\n- `@dependabot unignore <dependency name>` will remove all of the ignore\nconditions of the specified dependency\n- `@dependabot unignore <dependency name> <ignore condition>` will\nremove the ignore condition of the specified dependency and ignore\nconditions\n\n\n</details>\n\nSigned-off-by: dependabot[bot] <support@github.com>\nCo-authored-by: dependabot[bot] <49699333+dependabot[bot]@users.noreply.github.com>",
          "timestamp": "2026-11-20T10:00:13Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/05759847a73c50e1444ddf35163c18b7bea69bcf"
        },
        "date": 1795459359853,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 880.1314440064665,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2801.029505769473,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9588.500454088198,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4590.159214731915,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 560.2931410862434,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 34846.43565182713,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2807.0582099725993,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2543.8519089411598,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 26979.883425647873,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 25457.496378316086,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter\"} )",
            "value": 1557.227127751463,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter\"} )",
            "value": 353.220350390278,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 241.4475668,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter\"} )",
            "value": 1182.1643542,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter\"} )",
            "value": 411.440834,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 902.3383851192319,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2834.795518717614,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9869.750314164026,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4699.430750056646,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 570.9690716797171,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 35225.36929330698,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2887.319597550787,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2596.1392559412106,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 852.7891453701072,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2613.8522138508533,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9253.889226596217,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4712.183728046959,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 412.23736338071456,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 39646.73916327786,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2504.5261847495613,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1852.965739438982,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter\"} )",
            "value": 4.378959306821434,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter\"} )",
            "value": 8.746041868768446,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter\"} )",
            "value": 888.7609449338593,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter\"} )",
            "value": 1326.237176517361,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter\"} )",
            "value": 5085.8473280767,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 2146.488404846892,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 10128.06869756325,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 962.6558063148143,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2928.5409525317796,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1751.8762020643355,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 7315.393016536812,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 889.1029465408411,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2770.97380480126,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 22.813319930186914,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "ca21864412958fac10390dbe74ee7c5831b435e1",
          "message": "Compare the moved mapping annotations in core's revapi check (#4646)\n\n## Problem\n\nIn 2.5, the mapping annotations (`@Entity`, `@Id`, `@Indexed`,\n`@Reference`, ...) lived inside `morphia-core`. In 3.0 they moved,\nkeeping their package and names, to the `morphia-annotations` artifact,\nwhich core depends on. Revapi only analyzes the jar being built, so\ncore's report (`-Dcode-audits`) treated those types as gone:\n\n- 22 annotations, including `@Id`, `@Entity` and `@Indexed`, were\nreported as `java.class.removed`. For users they weren't removed: they\ncome in transitively through core.\n- Because those types looked removed, revapi never compared their\nmembers, so real breaking changes went unreported. For example,\n`@Indexed.value()` now returns `dev.morphia.mapping.IndexDirection`\ninstead of `dev.morphia.utils.IndexDirection`.\n\n## Fix\n\nDeclare `morphia-annotations` as a `promotedDependency` of core's revapi\ncheck. Revapi then treats it as part of core's new API, so each moved\nannotation is compared with its 2.5.3 version.\n\nBefore and after, in core's `target/revapi.json`:\n\n| | before | after |\n|---|---|---|\n| annotation findings | 26 (all `class.removed`) | 10 |\n| false removals | 22 | 0 |\n\nChanges that are now reported:\n- `@Indexed.value()` and `@Field.type()` now return\n`dev.morphia.mapping.IndexDirection` / `IndexType` instead of the\n`dev.morphia.utils` types.\n- `@EntityListeners.value()` is now `Class<? extends\nEntityListener<?>>[]`, not `Class<?>[]`.\n- `@Reference` lost an annotation.\n\nThe four remaining annotation removals are genuine.\n\n## Decisions for review\n\n- **Core only.** Kotlin and validation never shipped the annotations in\ntheir 2.5.3 jars. Promoting the dependency there would report every\nannotation as newly added, which is just noise.\n- **Profile-level `<configuration>`.** The setting goes on core's\n`code-audits` plugin entry. Maven merges it with the root\n`pluginManagement` configuration, so the shared config file, the JSON\nreporter and the `verify` binding still apply.\n\nPart of #4485.",
          "timestamp": "2026-11-30T17:43:40Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/ca21864412958fac10390dbe74ee7c5831b435e1"
        },
        "date": 1796067478772,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 673.0279790277019,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2211.3337318203507,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 7573.483738831049,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 3715.051380498948,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 392.0271349822761,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 29839.472781915825,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2229.2640662472395,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1969.1538965810082,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 21276.696942671188,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 20715.531343323113,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter\"} )",
            "value": 1226.3697670386089,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter\"} )",
            "value": 272.5523843247385,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 201.8709594,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter\"} )",
            "value": 959.3532869999999,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter\"} )",
            "value": 343.66021579999995,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 703.3148188313993,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2314.054936737097,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 8145.466520657829,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 3972.1393613350156,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 410.0354031347322,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 30695.90972166871,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2307.4281460350526,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2060.9156082151635,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 648.5261081513621,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2196.768570731123,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 7476.727928777155,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 3843.6375584089246,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 325.03590488288165,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 33126.68475070519,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1893.6070377341298,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1420.1731084071357,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter\"} )",
            "value": 3.4503185033697354,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter\"} )",
            "value": 6.285362231515058,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter\"} )",
            "value": 679.6148309008547,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter\"} )",
            "value": 1048.1943275150702,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter\"} )",
            "value": 3818.630648408449,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1733.0462713735324,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 8160.800308275937,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 738.0795483465413,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2306.363672020088,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1377.5260278632074,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 5897.218531838429,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 710.7667156198685,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2312.380824339316,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 17.475263419057743,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "a40e3fb2e6526d4180130ca3af8191995f1eeaf8",
          "message": "Remove the critter criteria plan and mark the design implemented (#4793)\n\nLast of the stacked PRs for the criteria design, on top of #4788 (the\ndesign and the plan). Merge it after the implementation PRs: #4789,\n#4790, #4791, #4792.\n\nThe implementation plan in `design/critter-criteria-plan.md` has been\ncarried out, so it is deleted; the design doc is what stays. The design\nis updated to say it is implemented and to correct what implementation\nshowed to be wrong:\n\n- **The example query** passed `FindOptions` to `iterator()`, which\n3.0's `Query` no longer takes.\n- **Generated list and map steps** hand their argument to\n`ListPropertyPath` and `MapPropertyPath`, so bad indexes, filter\nidentifiers and keys are rejected; the sample showed plain\nconcatenation.\n- **The id-field rule** is now one of the shared discovery rules, not\nsomething still to be moved.\n- Smaller points: a criteria-name clash split across processing rounds\ngets the \"already exists\" error; enums and annotation types get no\nclass; a property with no criteria to link to is a plain list or map\npath when it is a collection or map; raw superclasses, `concreteClass`\nnaming a container class, property names that are not identifiers, types\nthat resolve in a later round, Kotlin test entities needing `test-kapt`,\nand the all-digit name check being implemented.\n\nNothing else links to the plan file.",
          "timestamp": "2026-12-07T16:44:17Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/a40e3fb2e6526d4180130ca3af8191995f1eeaf8"
        },
        "date": 1796672669984,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 888.082167478578,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2773.183719419365,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9528.71964837779,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4630.979519079178,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 564.7938819234477,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 34826.93438938523,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2867.2293226986126,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2560.1006108597826,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 26981.06056555531,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 25279.887892433766,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter\"} )",
            "value": 1519.1445544333724,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter\"} )",
            "value": 359.2953949562799,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 236.57077929999997,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter\"} )",
            "value": 1256.423942,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter\"} )",
            "value": 398.823356,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 908.0828863058289,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2845.941718620955,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9791.646725385912,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4736.114367937025,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 578.2763128679521,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 35237.114926222646,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2873.9395451107575,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 2638.293255503598,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 846.357257707637,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2621.7379019932177,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 9197.980891332247,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 4745.5832631717685,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 413.35359969497296,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 39320.46385071483,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 2461.0340568998668,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1853.3417715927849,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter\"} )",
            "value": 4.462712874121739,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter\"} )",
            "value": 9.279246790553808,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter\"} )",
            "value": 866.5164905050623,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter\"} )",
            "value": 1303.8453245296141,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter\"} )",
            "value": 5054.688948232195,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 2146.630836977275,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 10227.606593983415,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 949.8229734382332,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2957.836211771357,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1794.2190968408456,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 7481.104961291111,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 902.2129997550923,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 2743.5423794028143,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 23.466426481449798,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "b4b09f3e45cb4269ec6b48cbe5dfb1416c04d11b",
          "message": "Remember which subtypes an entity encoder hands off (#4831)\n\n## Problem\n\nWhen an entity's encoder gets a value whose class isn't the model's own, `EntityEncoder.encode` calls `encodesDirectly`. That asks the mapper whether the class is mapped as the model (a proxy or an anonymous subclass) before handing the value to the subtype's codec. The answer costs a `ClassValue` lookup, two map lookups and a model compare, and it never changes for a class. A polymorphic collection pays it for every element. For example, a `List<Shape>` holding circles, squares and rectangles goes to `Shape`'s codec first for each element. Profiling POLYMORPHIC encode put about 20% of the time in this decision (#4825).\n\n## Change\n\nEach `EntityEncoder` remembers the codecs it has handed subtypes to, and later values of those classes go straight to them. The handoff still has exactly one call site. An earlier version that added a second call site made the JIT unstable, with forks spread from 2,714 to 4,567 ns.\n\nThe cache is narrow on purpose (Codex review caught the first two):\n- **Per encoder, filled only by its own subtype branch.** An earlier version reused `MorphiaCodec`'s subtype-codec map. `codecForSubtype` is public, so calling it with a proxy or anonymous-subclass class could have cached the codec itself, and encoding that class would then recurse until it overflowed the stack. Classes encoded directly never enter this cache, and it never holds the encoder's own codec. Replacing the encoder through `setEncoder` starts a fresh cache.\n- **Only `EntityEncoder` and `LifecycleEncoder` use it.** Their `encodesDirectly` depends on the class alone. A subclass may override it to decide per value, so a subclass's encoder keeps asking every time.\n- **`LifecycleEncoder` isn't sped up.** It makes its own `encodesDirectly` check before calling `super.encode`, so its subtype values still pay for the lookup. It only reaches the cache for values it already decided to encode directly, and those never enter the cache.\n\n`TestSubtypeHandoff`, under both mappers, checks:\n- subtypes encode through their own codecs, the same as encoding them directly, including repeated and mixed classes;\n- an anonymous subclass still encodes as its base after `codecForSubtype` has been called for it;\n- a subclass encoder whose decision depends on the value is asked every time. A temporary mutation that enabled the cache for every encoder failed this test under both mappers.\n\nThe full `morphia-core` suite passes under critter, then reflection (2874 tests each).\n\n## Results (`CodecBenchmark` encode, critter, ns/op, interleaved rounds, 5 forks)\n\nBoth sides of this comparison include #4827's `shouldSerialize` fix. That's the base this change was measured on, and it's independent of this PR.\n\n| | without | with |\n|---|---:|---:|\n| POLYMORPHIC | 3,077 / 3,029 | 2,577 / 2,636 (−15%) |\n| mixed (8 models) | 17,954 / 17,857 | 17,326 / 17,118 (−4%) |\n| SIMPLE | 456 / 441 | 442 / 441 |\n| COLLECTIONS | 6,111 / 6,076 | 6,174 / 6,076 |\n\nEvery fork is within about 5% of its run's score, and allocation is unchanged.\n\n## Decisions to review\n\n- **Not merged with #4827.** The two changes are independent, so they're separate PRs. Their gains add up: POLYMORPHIC critter encode is about 4,100 ns on master, about 3,050 with #4827, and about 2,600 with both.\n- **Backports:** #4832 (2.5.x) and #4833 (2.4.x). The gain there is smaller (2–7% on a rough timing loop), because 2.x looked the subtype codec up in the registry rather than the mapper.",
          "timestamp": "2026-12-14T04:16:42Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/b4b09f3e45cb4269ec6b48cbe5dfb1416c04d11b"
        },
        "date": 1797300187279,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 597.7871117186005,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1720.4201952383785,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 5662.218918612786,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 2917.221127769924,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 375.0770975446683,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 22400.49851014976,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1725.7223182171097,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1758.7597044781735,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 942.014182754761,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 4473.532639057871,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 395.700801561946,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1494.0503476632975,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 22.136510824292554,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 17537.99553968547,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 14738.684090963561,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 6324.186741494077,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 4647.296916632528,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter\"} )",
            "value": 1139.1433364230018,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter\"} )",
            "value": 294.1462430878537,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 168.72871479999998,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter\"} )",
            "value": 845.7873336,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 638.2711260109752,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1838.7282144342985,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 6045.028789835059,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 3060.8534470161317,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 421.0911785798133,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 23244.09064773164,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1858.9518078696444,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1888.5088186574562,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter\"} )",
            "value": 276.2890092,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 329.41253816118683,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1219.3411778041525,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 5173.588878385537,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 2095.473355456881,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 198.93068709277807,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 27747.21121226907,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1724.7958327648942,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1429.9661044316138,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 586.4966040465778,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1662.4644047948748,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 2863.346570206716,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 370.46534918141884,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 323.1341278804161,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1225.0347753015799,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 2074.613974543625,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 194.07210277675,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter\"} )",
            "value": 3.1475023877587227,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter\"} )",
            "value": 6.119988070932549,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter\"} )",
            "value": 596.4942942281857,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter\"} )",
            "value": 909.5281668991518,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter\"} )",
            "value": 3101.2354684939937,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1563.9410494593203,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 7362.964684098057,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 650.2797689717808,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1853.841045361957,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "b36e2a3010e717313c53daa1d7b6369dde9e405f",
          "message": "Reject an update that repeats an operator on a field (#4887)\n\nFixes #4884\n\n## Problem\n\nWhen one update used the same operator twice on a field, only the last\none was sent, with no error. The issue had seen this only for `$pull`.\nEncoding a repeated pair for every operator on unpatched code confirmed\nit for all of them, for example:\n\n| Update | Sent before |\n|---|---|\n| `inc(\"stars\", 1), inc(\"s\", 2)` (`stars` is stored as `s`) | `{$inc:\n{s: 2}}` |\n| `push(\"tags\", \"a\"), push(\"tags\", \"b\")` | `{$push: {tags: \"b\"}}` |\n| `pull(\"results\", eq(\"score\", 1)), pull(\"results\", eq(\"score\", 5))` |\n`{$pull: {results: {score: 5}}}` |\n| `and(\"stars\", 1), or(\"stars\", 2)` | `{$bit: {stars: {or: 2}}}` |\n\n## Fix\n\n`Operations.toDocument`, which builds the update for both `update(..)`\nand `modify(..)`, now throws a `ValidationException` when an operator's\nstored field path is already taken:\n\n> The update repeats $inc on 's'. An update can hold an operator only\nonce per field, so all but the last would be lost.\n\nIt throws while the update is being built, so nothing is sent, and the\nquery can be used again. The same operator on different fields still\nmerges.\n\n## Decisions to review\n\n- **`set` throws too**, as the issue asks. This is the case most likely\nto affect 2.x code, which may set a default and rely on a later `set`\noverriding it.\n- **`set(entity)` with `set(\"field\", ..)`** throws when the entity\nstores that field. Before, whichever came last won. If the entity has\nnothing to store for the field, both are sent, as today.\n- **`and`, `or` and `xor` on one field are now all sent**, as `{$bit:\n{n: {and: .., or: ..}}}`. They can be told apart from a repeat, nothing\nis lost, and a test checks that the server applies them in call order.\nUsing the same one twice throws, and so does mixing them with\n`bit(field, value)`. If you'd rather throw here as well, delete the\n`$bit` branch in `Operations.add`.\n- **Repeats that lose nothing also throw**, such as two `unset` calls on\none field, because the issue covers every operator. Repeating a name\ninside a single `unset(\"a\", \"a\")` is still accepted.\n- **`setOnInsert` with one map** holding both a property's Java name and\nits stored name throws too. It lost a value the same way, inside\n`SetOnInsertOperatorCodec`.\n\n## Operators Morphia adds itself\n\n- **Version `$inc`:** it's skipped when the update already increments\nthe version, so it never repeats.\n- **`merge`:** the default sends one `set(entity)`. With `unsetMissing`\nit sends one `$set` or `$unset` per mapped property. Neither can repeat,\nso a failed check can't leave a raised version on the entity.\n- **Bulk and replace paths** don't build updates this way.\n\n## Found, not fixed\n\n`merge(entity, new InsertOneOptions().unsetMissing(true))` always fails\nfor an entity with a version property: it sends both `$set` and `$inc`\nfor the version, and the server rejects that as a conflict (code 40). I\nreproduced it with this fix removed. It needs its own issue.\n\n## Tests\n\n- `TestUpdateOperations`: every operator repeated through its Java and\nstored names, via `update`, a multi upsert and `modify`, with the stored\ndocument unchanged afterwards; operators that don't repeat; mixed\nbitwise operators; and `set(entity)` with `set(field)`.\n- `TestVersioning`: versions after a rejected update, an explicit\nversion increment, `set(entity)` and `merge`.\n- Full `morphia-core` suite: 3036 tests each under critter and then\nreflection, 0 failures, 25 skipped\n\nNo public signatures or critter output change, and there's no recipe,\nsince fixing a repeat needs a decision about which value was meant. Both\n3.0 migration guides get an entry in\nhttps://github.com/MorphiaOrg/morphia-docs/pull/75 (draft).\n\n## Local review\n\n- Codex on the code, round 1: no findings. It couldn't run the Maven\ntests in its sandbox.\n- Codex on the docs: round 1 had three findings, all fixed; round 2 had\nnone\n- Copilot CLI: not run, because the monthly quota is used up.\n\n🤖 Generated with [Claude Code](https://claude.com/claude-code)",
          "timestamp": "2026-12-21T04:52:21Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/b36e2a3010e717313c53daa1d7b6369dde9e405f"
        },
        "date": 1797868622545,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 498.06868040430896,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1547.7865418811248,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 5398.511429596853,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 2618.3662106644483,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 299.6887527048847,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 20875.781382385932,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1669.7966524477554,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1499.8110991973044,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 911.3645577770761,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 3881.461020395704,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 353.9467638481822,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1389.9951687845646,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 18.53892180362579,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 15535.817373410393,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 12544.208910077981,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 5541.086908191618,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 3818.4064150908944,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter\"} )",
            "value": 949.8267583530645,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter\"} )",
            "value": 188.20053396090776,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 165.3356823,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter\"} )",
            "value": 831.958748,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 499.7392726004877,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1683.0104838994498,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 6215.955871122738,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 3018.7976055831878,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 318.42353805531354,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 21321.907918960333,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1735.7546079945325,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1554.2547844507985,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter\"} )",
            "value": 270.227732,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 305.00128230935474,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1151.6841878470188,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 4153.863214185754,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 1811.5209902722443,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 185.90803701828347,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 22054.289858793698,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1487.61286635193,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1059.6648205343354,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 498.94218366436303,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1566.7343330658512,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 2697.5523731315484,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 295.7630444010101,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 302.09870158229495,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1143.9855072320975,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 1789.132214956139,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 183.78087894381582,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter\"} )",
            "value": 2.6714202088285344,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter\"} )",
            "value": 5.005975022158105,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter\"} )",
            "value": 506.48191667956087,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter\"} )",
            "value": 784.3241483674354,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter\"} )",
            "value": 2858.4479162412963,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1397.0740205441032,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 6273.022811686567,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 560.1099326218808,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1716.893247671203,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Liu Hao",
            "username": "lll-hhh",
            "email": "169072815+lll-hhh@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "ac8f92984f941677946c342b2174d3b703910483",
          "message": "Advance DocumentReader after terminal BSON values (#4860)\n\n### Summary\n\nFixes #4859.\n\nWhen a load listener receives a `Document`, Morphia decodes entity\ndocuments through `DocumentReader`. The `readMinKey()`, `readMaxKey()`,\nand `readUndefined()` implementations were empty, so the reader remained\nin `State.VALUE`. The next property read then failed with:\n\n`IllegalStateException: readName can only be called when State is NAME,\nnot when State is VALUE.`\n\nThe same entity decodes normally without a listener, and the bug affects\nproperties declared as either the terminal BSON type or `Object` under\nboth the reflection and critter mappers.\n\n### What changed\n\n- Validate that the current BSON type matches `MIN_KEY`, `MAX_KEY`, or\n`UNDEFINED` before advancing the reader, matching the `BsonReader`\ncontract.\n- Throw `BsonInvalidOperationException` for a wrong type without\nconsuming the current value.\n- Add direct reader coverage and extend `CodecHarnessTest` with\n`MinKey`, `MaxKey`, and `BsonUndefined` properties (typed and `Object`\ndeclarations) so listener decoding is compared with plain codec\ndecoding.\n\nThe type-check helpers mirror the pattern proposed for other typed reads\nin #4504. That PR intentionally leaves these three terminal methods\nuntouched; this change stays scoped to #4859.\n\n### Validation\n\n- Before the fix, `DocumentReaderTerminalTest` reproduced 3 errors (the\nreader was not advanced for `MinKey`, `MaxKey`, and `Undefined`) and 1\nfailure (a wrong-type call was accepted).\n- `.\\mvnw.cmd -B -ntp test -pl :morphia-core\n\"-Dtest=CodecHarnessTest,DocumentReaderTerminalTest\"\n\"-Dmorphia.mapper=critter\" \"-Ddeploy.skip=true\"` — 901 passed, 0 failed.\n- The same command with `-Dmorphia.mapper=reflection` — 901 passed, 0\nfailed.\n- `.\\mvnw.cmd -B -ntp test -pl :morphia-core\n\"-Dtest=DocumentReaderTerminalTest\" \"-Ddeploy.skip=true\"` — 4 passed, 0\nfailed.\n- Spotless and `git diff --check` passed.\n\nFull `./mvnw verify` was not run locally; validation focused on the\naffected reader and codec harness parity.\n\nGenerated with [OpenAI Codex](https://openai.com/codex/)\n\n---------\n\nCo-authored-by: Justin Lee <evanchooly@users.noreply.github.com>",
          "timestamp": "2026-12-28T06:05:09Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/ac8f92984f941677946c342b2174d3b703910483"
        },
        "date": 1798478191086,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 592.4982998394134,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1744.006208355871,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 5667.359684088536,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 2890.373624904506,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 373.68690864061966,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 22175.848222668967,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1725.4552418966666,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1774.42548850515,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 929.1869048432887,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 4423.898396131869,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 399.4611772446064,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1512.9893886219534,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter\"} )",
            "value": 22.091877866559333,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 17623.010971944266,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 14687.89074754902,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.decode ( {\"variant\":\"critter\"} )",
            "value": 6309.242147278797,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.encode ( {\"variant\":\"critter\"} )",
            "value": 4668.094662600521,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter\"} )",
            "value": 1324.4748641376934,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter\"} )",
            "value": 291.06106188350594,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter\"} )",
            "value": 163.26348750000002,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter\"} )",
            "value": 846.1710707999998,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 640.7722030111768,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1847.6328356161544,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 6114.814865671111,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 3089.578208070032,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 413.4730150788397,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 23507.712886670062,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1864.3975296983865,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1867.3500733131834,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter\"} )",
            "value": 281.54169680000007,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 326.8427329127413,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1225.954976840053,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 5152.285013934338,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 2100.3195203770874,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 199.56536614878178,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter\"} )",
            "value": 28248.63033710703,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter\"} )",
            "value": 1732.6724460816158,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter\"} )",
            "value": 1435.0856181383112,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 596.847099296396,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1681.963086689788,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 2878.9459919787255,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 376.0962909979123,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 325.9642046507868,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1217.7673369452898,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter\"} )",
            "value": 2079.8312926199264,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter\"} )",
            "value": 192.81061289613518,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter\"} )",
            "value": 2.5683927533545305,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter\"} )",
            "value": 5.55934101637571,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter\"} )",
            "value": 591.9432185320753,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter\"} )",
            "value": 905.4162750994448,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter\"} )",
            "value": 3094.890198623142,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 1610.9576807564004,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 7379.779574582124,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter\"} )",
            "value": 655.4210205346059,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter\"} )",
            "value": 1876.0540030215823,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      }
    ],
    "Mapper: critter-runtime": [
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "cc32cd505db2989982b1bfe1004f58698c4fa5fd",
          "message": "Fix critter decode building a new Conversions per property (#4338)\n\n## Problem\nCritter-mapped entities decoded about 10× slower than reflective ones\nand allocated about 15× more per decode. The new mapper benchmarks\n(#4336) surfaced this.\n\nJFR showed almost all the time and allocation inside\n`Conversions.<init>`, called from `PropertyModel.setValue`:\n\n```java\nConversions c = conversions != null ? conversions\n        : new Conversions(Thread.currentThread().getContextClassLoader());\n```\n\nReflective property models get `.conversions(mapper.getConversions())`\nfrom `FieldDiscovery` / `MethodDiscovery`. Critter's generated property\nmodels never had it set. Every property set during decode therefore\nrebuilt the whole conversions registry: a few dozen map entries and\nlambdas.\n\n## Fix\n`CritterEntityModel.configureProperties(mapper)` now also sets\n`property.conversions(mapper.getConversions())`. That method already\nruns at the end of every generated entity-model constructor, AOT and\nruntime alike. Existing AOT output picks up the fix without\nregeneration.\n\n## Results\nIn-memory JMH benchmarks from #4336, JDK 21, short warmed runs:\n\n| decode | reflection | critter before | critter after |\n|---|---:|---:|---:|\n| SIMPLE | 2.6 µs, 3,080 B/op | 25 µs, 46,089 B/op | 2.4 µs, 3,144 B/op\n|\n| NESTED | 12.1 µs, 28,944 B/op | 62 µs, 136,562 B/op | 12.0 µs, 28,864\nB/op |\n\nCOLLECTIONS, POLYMORPHIC and LIFECYCLE also now match reflection for\nboth critter AOT and critter runtime. Encode was never affected.\n\n## Testing\n- Full `morphia-core` suite (Testcontainers MongoDB 8.0.0):\n- `-Dmorphia.mapper=critter`: 1,274 tests, 0 failures, 0 errors, 17\nskipped.\n- `-Dmorphia.mapper=reflection`: 1,274 tests, 0 failures, 0 errors, 17\nskipped.\n- `spotless:apply` makes no changes.\n\n🤖 Generated with [Claude Code](https://claude.com/claude-code)\n\nhttps://claude.ai/code/session_01MExceZHKD4HFFCDa6tXn8g\n\nCo-authored-by: Claude <noreply@anthropic.com>",
          "timestamp": "2026-10-04T01:02:07Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/cc32cd505db2989982b1bfe1004f58698c4fa5fd"
        },
        "date": 1791082006160,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1245.2818646332578,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 6472.332507584977,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 17403.702092192365,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 13558.710451084326,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 866.6011288172426,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1104.7001470862845,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 3653.6658509806407,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 10342.193538222624,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 7579.294062522237,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1041.6356439462925,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 7083.738606944719,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 358.8783896,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "6853f62f6b5e4968779a8476a3736cecb71402d1",
          "message": "Create the critter class loader lazily and drop its ByteBuddy base class (#4344)\n\n## Problem\n\nAfter #4342 and #4343, every benchmark model loads from AOT, but\ncritter's `coldStart` was still about 12% slower than reflection. The\ncause was `CritterMapper`'s constructor, which always creates a\n`CritterClassLoader`, even when every model is pre-generated and the\nloader is never used.\n\n`CritterClassLoader` extended ByteBuddy's\n`ByteArrayClassLoader.ChildFirst`, so creating one initialized a large\npart of ByteBuddy on every cold start. Diffing the classes loaded by a\ncold `mappedMapper` call against reflection showed 79 ByteBuddy classes,\nplus JDK dynamic proxies and classes like `Process`, `Console` and\n`ResourceBundle` that nothing else needs. Constructing a\n`CritterClassLoader` alone cost about 43–60 ms in a fresh JVM.\n\n## Fix\n\n- **Lazy loader:** `CritterMapper` creates its `CritterClassLoader` the\nfirst time a model has to be generated at runtime. Copies of a mapper\nshare one holder, so they still share one loader.\n- **No ByteBuddy base class:** `CritterClassLoader` is now a plain\n`ClassLoader`. It keeps the behavior that generated code relies on:\n- registered classes and `dev.morphia.critter.*` classes load\nchild-first; everything else goes to the parent\n- a class's bytes are released once it is defined, as with ByteBuddy's\ndefault `LATENT` persistence\n- `getResource`/`getResourceAsStream` return `null` for the `.class`\nfile of a registered or child-defined class; `getResources` still lists\nthe parent's copy, as before\n\nByteBuddy is still a dependency because `ReferenceCodec` uses it for\nlazy reference proxies.\n\n`CritterClassLoaderTest` pins this contract. I wrote it first and\nconfirmed it passes against the old ByteBuddy-based loader, then against\nthe new one.\n\nOne behavior change: the no-arg-loader constructor used to pass the\n`CritterClassLoader` to `AbstractMapper` as the mapper's class loader,\nwhich is used for `Conversions`, `DiscriminatorLookup` and package\nscanning. It now passes the context class loader directly. Most classes\nresolve the same way, because the old loader delegated them to the\nparent. `dev.morphia.critter.*` classes looked up by name are the\nexception: the old loader would have returned a second copy of those,\ndistinct from the mapped class.\n\n## Results\n\nJMH `MappingBenchmark.coldStart`, 20 forks:\n\n| | master | this PR |\n|---|---:|---:|\n| critter | 224.8 ± 8.1 ms | **197.5 ± 4.5 ms** |\n| critter-runtime | 241.4 ± 5.3 ms | 229.6 ± 19.1 ms |\n| reflection | 133.8 ± 4.1 ms | n/a |\n\nOn master alone most of the critter gap is the types that still fall\nback to runtime generation, which #4342 and #4343 fix. With all three\nchanges combined, critter's `coldStart` measured 125.4 ± 1.5 ms against\n128.6 ± 2.7 ms for reflection. A control run without the lazy loader\nmeasured 160.9 ± 16.8 ms. That combined measurement used the lazy loader\nwith the old ByteBuddy base class; once the loader is never created, the\nbase class makes no difference there.\n\n## Testing\n\n- New `CritterClassLoaderTest`: passes against both the old and new\nloader.\n- Full `morphia-core` suite with regenerated AOT test models and\n`-Dmorphia.mapper=critter`: 1279 run, 0 failures. The 33 AOT-skipped\ntest entities go through runtime generation, so this exercises the new\nloader.\n- Full `morphia-core` suite with `-Dmorphia.mapper=reflection`: 1279\nrun, 0 failures.\n- critter-maven unit tests (5) and invoker ITs (3) pass.",
          "timestamp": "2026-10-04T22:40:04Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/6853f62f6b5e4968779a8476a3736cecb71402d1"
        },
        "date": 1791154346729,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1567.962037265558,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 8400.736806377225,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 23460.01807724649,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 17803.493606502056,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1127.848002716454,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1461.2407636551025,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 4820.078869889587,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 13425.47704019034,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 9568.615921956314,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1377.8867109747514,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 9701.788385792488,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 386.6828208,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "0a5812f93e9bff88cdb6e7a51d3712fec43d349d",
          "message": "Test critter's pre-generated models in pull-request CI (#4370)\n\nAdds a **Critter (AOT)** job to the Pull Requests workflow, so pull\nrequests exercise critter's pre-generated models and not only runtime\ngeneration.\n\n### Why\n- **Today's PR job:** the shared workflow behind `Build` runs a plain\n`install -Dmorphia.mapper=critter`. Core's build doesn't run\ncritter-maven, so there are no pre-generated models and critter\ngenerates every model at runtime. That's how #4366's AOT record tests\nfailed in PR CI.\n- **Push builds:** branches pushed to this repo also run `build.yml`.\nThat workflow generates the models and tests against them, so same-repo\nPRs did get AOT coverage there.\n- **Forks:** pull requests from forks only run this workflow, so they\nnever tested the AOT path.\n\n### What the job does\nIt mirrors `build.yml`:\n1. `install -DskipTests`\n2. `generate-test-models` in `core`\n3. `surefire:test -Dmorphia.mapper=critter`, which doesn't recompile.\nRecompiling would replace the woven classes and leave stale models\n(`NoSuchMethodError: __readXxx`).\n\nThe existing `Build` job is unchanged. It keeps running critter with\nruntime generation for every model, which, together with `Coverage\nReport (critter)` in `build.yml`, is the only full-suite run of the\nruntime tier. The two jobs cover the two critter tiers.\n\n### Verified locally\n- The workflow parses.\n- I ran the job's three commands as written: `BUILD SUCCESS` across the\nreactor.\n- Core ran 1313 tests against the generated models (0 failures, 16\nskipped). The `Aot*` record fixtures got their models, and their\nAOT-tier checks passed.\n\nThis PR's own CI runs the new job, since `pull_request` uses the\nworkflow from the PR.\n\nThe new job isn't a required check. If it should block merges, add\n`Critter (AOT)` to master's required status checks.\n\nFixes #4369",
          "timestamp": "2026-10-06T04:17:28Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/0a5812f93e9bff88cdb6e7a51d3712fec43d349d"
        },
        "date": 1791260734379,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 954.2226837998511,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2950.533610558183,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9377.329274477046,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 5561.694384658154,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 833.3074444294255,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 692.8405682185492,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2214.47252243984,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 7470.6925852208715,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4170.98948312613,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 742.65455088121,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 78.62200435176638,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 300.22875509999994,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "30554c3d4561e2db62ccbe1b45bd138b69a48bee",
          "message": "Cache entity codecs in a ConcurrentHashMap (plan item 2.8) (#4397)\n\nPlan item **2.8** (review D8). This completes the Phase 2 fixes. 2.5\nships with 3.8, as the plan says.\n\n## The bug\n`MorphiaCodecProvider.codecs` was a plain `HashMap`, and `get` mutated\nit on every miss. With concurrent first use of an entity type, a\n`HashMap` can be corrupted. Even when it isn't, every thread that missed\nbuilt its own `MorphiaCodec` and stored it, overwriting the others, so\ncallers ended up holding different codec instances for the same type.\n\n## Change\n`codecs` is a `ConcurrentHashMap`. On a miss, `get` builds the codec and\nstores it with `putIfAbsent`. If another thread stored one first, it\nreturns that one, so every caller shares a single codec per type.\n\nIt doesn't use `computeIfAbsent`, as the plan says: building a codec\nlooks up other codecs, and those lookups can land back in this provider,\nwhich isn't allowed inside a `ConcurrentHashMap` compute.\n\n## Tests\n`CodecHarnessTest.concurrentCodecLookupsShareOneCodec` runs under both\nmappers. For 20 fresh providers, 8 threads released together call\n`provider.get(HarnessScalars.class, registry)`, and the test asserts\nthat all of them get the same codec. It failed before the fix:\n*\"REFLECTION: every lookup should get the one cached codec\"*.\n\nThe core and Kotlin suites pass with `-Dmorphia.mapper=critter` and with\nreflection: 1483 + 5 tests, 0 failures.\n\n## Decisions to review\n1. **Recursive self-lookups now keep the inner codec.** If building a\ntype's codec recursively looks up that same type, the inner lookup\nstores its codec first, and the outer one is discarded. Before, the\nouter one overwrote it. Both are fully built codecs for the same model.",
          "timestamp": "2026-10-15T12:51:23Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/30554c3d4561e2db62ccbe1b45bd138b69a48bee"
        },
        "date": 1792078863625,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1837.2378983231154,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 4569.443355604357,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 12799.786244548108,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 8428.817366835669,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1545.648118007789,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 90737.54398127156,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 3813.8755352595867,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 4212.9161553069125,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1919.9496518426263,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 4724.754210281652,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 13420.800669397713,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 8892.034725914988,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1647.696308049313,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 91819.28914249348,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 4199.315730993203,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 4539.062830359281,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1016.4134905660233,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 3137.4721771073146,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 10448.498737980779,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 6038.473380854714,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1108.5785774666651,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 122310.4836081893,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2800.277093768608,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 2274.3373014376048,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter-runtime\"} )",
            "value": 29.5080158271066,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter-runtime\"} )",
            "value": 39.50121471248686,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter-runtime\"} )",
            "value": 1752.105263023243,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter-runtime\"} )",
            "value": 1756.2416349931893,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter-runtime\"} )",
            "value": 5626.095155375931,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 4227.477631513981,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 19210.111973315536,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 3443.8508072343075,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 14717.395654842814,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 109.82730153342516,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 41033.560966878315,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 30661.28349449789,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter-runtime\"} )",
            "value": 5537.5176329639535,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter-runtime\"} )",
            "value": 1698.1424753382573,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 402.01232820000007,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter-runtime\"} )",
            "value": 3458.4995254,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter-runtime\"} )",
            "value": 613.3430730000001,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "23772b843402736f12140e1b77298b2978746561",
          "message": "Read and write primitive arrays without boxing (plan item 3.16) (#4422)\n\nPlan item **3.16** (review B7).\n\n## The problem\n`TypedArrayCodec` handles `double[]`, `int[]`, `long[]`, `float[]`,\n`short[]`, `boolean[]` and `char[]`, plus the matching wrapper arrays.\nIt treated every element as an object:\n- **encode:** `Array.get` (boxes), then the boxed component codec;\n- **decode:** the boxed component codec, `ArrayList.add`, then\n`Array.set` for every element of a new array.\n\nFor a `double[1536]` embedding, that is 1,536 boxed `Double`s each way,\nplus the list.\n\n## Change\n- **`TypedArrayCodec.of(datastore, type)`** returns a specialized codec\nfor each primitive component type. `MorphiaTypesCodecProvider` uses it.\nWrapper component types keep the general codec.\n- **Encode** writes each element directly: `writeDouble`, `writeInt32`,\n`writeInt64`, `writeBoolean`, and `writeString` for `char`. This is\nexactly what the driver's `DoubleCodec`/`IntegerCodec`/… write,\nincluding `float` → `writeDouble` and `short` → `writeInt32`.\n- **Decode** reads an element stored as the component's native BSON type\nstraight into a primitive buffer: `DOUBLE` for `double`/`float`, `INT32`\nfor `int`/`short`, `INT64` for `long`.\n- **Any other BSON type** goes through the driver's codec for that\nelement, so numeric conversions (e.g. an `INT32` in a `double[]`, or a\nwhole-number `DOUBLE` in an `int[]`) and their errors are unchanged.\nThis is the boxed fallback the plan asks for.\n- The `float` and `short` fast paths repeat the range checks\n`FloatCodec`/`ShortCodec` make, with the same exception and message.\n  - `boolean[]` reads with `readBoolean`, as `BooleanCodec` does.\n- `char[]` still goes through `CharacterCodec`, which keeps its\nstring-length checks. `Character.valueOf` caches the ASCII range, so\nthis rarely allocates.\n- **The decode buffer starts at the length of the last array that codec\ndecoded,** capped at 65,536 elements. Arrays of one property tend to\nshare a length, such as an embedding's dimension, so the usual case\nallocates the result once, with no growth and no final copy.\n- **The fast paths apply only while the component codec is the driver's\nown class.** If an application registers its own codec for `double` (or\n`Double`) through `MorphiaConfig.codecProvider`, the array codec uses\nthe original boxed path through that codec.\n- **The general (wrapper) path** loops over `Object[]` instead of\ncalling `Array.get`, and builds the typed array with `list.toArray(T[])`\ninstead of `Array.set`.\n\n## Tests\n- **New `TestPrimitiveArrayCodecs`** compares the new codecs against a\ncopy of the old algorithm, for all 14 component types, primitive and\nwrapper:\n- **decode, element by element,** across 41 BSON values:\n`INT32`/`INT64`/`DOUBLE`/`DECIMAL128` at and past every type's range\nlimits, `-0.0`, NaN, ±∞, `Float.MAX_VALUE` × 2, fractional values,\n`null`, one- and two-character and empty strings, and booleans. Each has\nto give the same array, or **fail with the same exception class and\nmessage**.\n- **decode, whole arrays,** of sizes 0, 1, 15, 16, 17, 32 and 40+, using\nevery element that decodes on its own, mixed together. The sizes run in\nsequence on one codec, so the length hint grows and shrinks.\n- **encode** of sample arrays, including the extremes, NaN, `-0.0`,\n`char` `\\u0000`/`ï¿¿`, empty and 40-element arrays, and wrapper arrays\nwith `null`s. Each one is read back and compared with what the old\nalgorithm gives.\n- **a replaced component codec:** a `double` codec that stores tenths as\n`INT64` still sees every element, both ways.\n- It **passes on `master` too**, so it pins existing behavior. Dropping\nthe `short` range check makes it fail.\n- The harness's `HarnessArrays` fixtures and the existing `*MappingTest`\nprimitive tests are unchanged and pass.\n- The core and Kotlin suites pass with `-Dmorphia.mapper=critter` and\nwith reflection: 1532 + 5 tests, 0 failures.\n\n## JMH: `CodecBenchmark` ARRAYS, `master` (`26b10d99ec6`) vs this branch\n`ArraysEntity` holds a `double[1536]` and a `String[20]`, and only the\n`double[]` uses this codec. Same machine, `-prof gc`, master and this\nbranch alternating, two rounds each.\n| variant | benchmark | master ns/op (2 runs) | this branch ns/op (2\nruns) | master B/op | this branch B/op |\n|---|---|---|---|---:|---:|\n| reflection | encode | 97,456 ± 949, 99,591 ± 2,850 | 31,332 ± 350,\n31,637 ± 452 | 135,587 | 98,721 |\n| critter | encode | 97,780 ± 949, 97,990 ± 1,983 | 32,225 ± 503, 31,722\n± 498 | 139,875 | 98,721 |\n| reflection | decode | 68,485 ± 569, 68,547 ± 1,020 | 26,585 ± 321,\n26,434 ± 238 | 74,858 | 15,569 |\n| critter | decode | 68,580 ± 806, 67,753 ± 648 | 26,426 ± 268, 28,224 ±\n2,747 | 74,849–74,858 | 15,569 |\n\n- **Encode is 3.1× faster**, matching the review's 3.0×.\n- **Decode is 2.6× faster and allocates 79% less.** The review measured\n2.4×.\n- Without the length hint, decode was 2.25× faster at 48,337 B/op.\nNearly all of that was the buffer doubling from 16 to 2,048.\n- With the hint, what's left is essentially the `double[1536]` itself\n(12.3 KB) and the strings.\n- **`MixedCodecBenchmark`,** which has no primitive arrays, is unchanged\n(within noise) and serves as a control.\n\n## Decisions to review\n1. **The length hint.** Each primitive codec remembers the length of the\nlast array it decoded and starts its next buffer at that size, capped at\n65,536 elements. The field is a plain `int`: a value raced in from\nanother thread only costs a resize. The cap bounds the up-front\nover-allocation after a single huge array to 512 KB, for a `double[]`.\nIt is per codec, which means per datastore and component type, not per\nproperty, so two `double[]` properties of different lengths will share\nit and still grow. It's a one-line change to drop if you'd rather keep\nit simpler.\n2. **The fast path is skipped when the component codec isn't the\ndriver's.** It checks the exact class (`DoubleCodec.class`, …), so a\nsubclass also gets the boxed path. I'd rather give a custom codec the\nslow path than bypass it.\n3. **I left `ArrayCodec` alone.** It handles arrays of other types, e.g.\nthe benchmark's `String[]`, and the review suggested building its typed\narray directly. 3.5 already cached its component codec, and the plan\nitem scopes this to `TypedArrayCodec`.\n4. **The wrapper decode path uses `list.toArray(T[])`.** If a custom\ncomponent codec returned the wrong element type, that now throws\n`ArrayStoreException` where `Array.set` threw\n`IllegalArgumentException`. Driver codecs can't do this.\n5. **Two quirks that already exist** turned up while writing the\nround-trip test. They're unchanged, and the test pins them:\n- a wrapper array with `null` elements (e.g. `Integer[] {1, null}`)\nencodes the nulls, but can't be read back: the component codecs reject\n`NULL`;\n- a `float[]` holding ±∞ encodes, but `FloatCodec` rejects ±∞ on decode,\nwhile NaN passes.\n\n   Both would be separate issues if you want them fixed.",
          "timestamp": "2026-10-30T15:48:43Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/23772b843402736f12140e1b77298b2978746561"
        },
        "date": 1793381400137,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1225.0792038052743,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 3704.5485011511846,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 11022.692656607118,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 6554.2327669268625,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1242.1096225012031,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 35971.43759292569,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 3210.267747414305,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 2932.9733107227994,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1250.8664910438051,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 3831.5741970835584,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 11567.508765165674,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 6773.894841294694,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1264.4757103051447,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 36877.07392317376,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 3348.711533686707,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 3031.23973770282,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 887.6767613534914,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2754.0601664759242,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9317.229245130882,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4812.49431256078,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 901.2685540445685,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 39713.41699347918,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2539.0269693538403,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1870.6275581327582,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter-runtime\"} )",
            "value": 30.640146548409724,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter-runtime\"} )",
            "value": 46.329400091107985,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter-runtime\"} )",
            "value": 1220.005632849364,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter-runtime\"} )",
            "value": 1374.0989240095973,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter-runtime\"} )",
            "value": 5586.342798165436,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 2193.661968846179,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 10826.02887897678,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1774.254563600247,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 7721.562200262799,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 124.00678162411307,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 35939.04783608165,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 27109.276689765313,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter-runtime\"} )",
            "value": 1614.8972564933072,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter-runtime\"} )",
            "value": 295.8643126406687,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 421.6293242,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter-runtime\"} )",
            "value": 1469.4868836,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter-runtime\"} )",
            "value": 635.9830942,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "f283c310889dc25853d428fc60170f92e2c5043f",
          "message": "Recognize discriminators under an entity's own key in untyped values (#4470)\n\nCloses #4463. Follow-up to D12 (#4454).\n\n## Problem\n\nAn entity can store its discriminator under its own key with\n`@Entity(discriminatorKey = \"...\")`. `ObjectCodec` decides whether a\nstored document is an entity when nothing else says what type it is. It\nlooked only for the configured key (`MorphiaConfig.discriminatorKey()`,\n`_t` by default).\n\nThe issue asked for a test of each path first, to pin down where users\nsee this:\n- **Untyped values: broken.** An entity using its own key, held by a\nfield of type `Object`, a `List<Object>` or a `Map<String, Object>`,\nloaded back as a `Document`. The same entity under the configured key\nloaded as itself. The new `untypedValuesLoadAsTheirEntity` fails on\nmaster with `expected: <OwnKeyKind(a)> but was:\n<Document{{_kind=…OwnKeyKind, name=a}}>`.\n- **Ids stored as documents: worked.** That covers references (eager,\nlazy, id-only, collections), typed id fields, and reference cycles\nthrough such an id. Both the decode session's keys and the references'\nids left them as `Document`s, so the two sides matched.\n\n## Changes\n\n- **`DiscriminatorLookup`** records, as each model registers, the key it\nstores its discriminator under (for models that use one).\n- `isKey(configuredKey, name)`: whether a string under this field name\nmay be a discriminator.\n  - `lookup(configuredKey, name, value)`:\n- Under the configured key, it resolves exactly as before, including the\n`Class.forName` fallback and its error.\n- Under an entity's own key, it resolves only if the value is exactly\nthat entity's discriminator. Anything else returns `null`, so the\ndocument stays a document.\n- **`ObjectCodec`** uses it for untyped values, so an entity under its\nown key loads as itself.\n- **Ids stored as documents are deliberately unchanged.**\n`ObjectCodec.forIds(registry)` returns an id-mode codec that honors only\nthe configured key, which is the old behavior. Every place that reads an\nid stored as a document uses it:\n- the decode session's keys (`EntityDecoder`'s\n`readKey`/`scanForId`/`peekId`);\n  - `ReferenceCodec` for a single reference's id;\n  - `ReferenceCodec` for a `DBRef`'s id;\n- an id property typed `Object` (`@Id Object id`), whose codec in the\nplan is the id-mode one. Otherwise it would decode an own-key id as an\nentity while references look it up as a `Document` (found in Copilot's\nsecond round).\n\n`ReferenceCodec.processId` and `EntityDecoder.decodesAsEntity` are as on\nmaster.\n\n### Why ids are left alone (Copilot review, round 1)\n\nThe first version of this PR applied own keys to ids too, changing\n`ObjectCodec`, `processId` and `decodesAsEntity` together, as the issue\nproposed. Copilot found three ways that broke own-key ids that worked on\nmaster, and new tests confirm each:\n- **A lifecycle owner** whose id has its own key isn't registered in the\nsession before its properties decode. `decodesAsEntity` says not to read\nan entity id ahead, so an eager self-reference overflows the stack.\n- **An `idOnly` `Map` of references** looks up its values as raw\n`Document`s while the session now holds id instances, so the cycle never\ncloses and the stack overflows.\n- **An owner without callbacks** reads its own-key id as an entity once\nfor the session key and again for the property, so the id's `@PostLoad`\nruns twice.\n\nUsers don't hit any of these with own-key ids, because those ids stay\n`Document`s on both sides. Converting them to entities brings in\nproblems that ids under the **configured** key already have on master. A\nscratch run of the same three scenarios with `_t`-keyed compound ids\ngives two stack overflows and a doubled `@PostLoad`. Making ids entities\nsafely needs a design for session keys: probably a canonical raw form on\nboth sides, plus callback-safe key reads. That's a separate change,\ntracked in #4471, #4472 and #4473 for the configured-key cases. So this\nPR fixes the user-visible bug, untyped values, and keeps every id path\nexactly as it was.\n\n## ⚠️ Behavior change\n\n**An untyped document can now load as an entity where it used to stay a\n`Document`.** A stored document in an untyped place (`Object`,\n`List<Object>`, `Map<String, Object>`) loads as an entity when two\nthings hold:\n- it has a string field named like an entity's own discriminator key;\n- the field holds **exactly that entity's discriminator**.\n\nFor example, with `@Entity(discriminatorKey = \"type\", discriminator =\n\"PNG\") class Png` (`dev.morphia.test.models.Png` is one), `{type: \"PNG\",\n…}` in a `Map<String, Object>` now loads as a `Png`. That's the fix for\nentities stored there. But plain user data that happens to match would\nalso convert.\n\nThe match is deliberately narrow:\n- the field must be a key some mapped entity declares;\n- the value must be a string;\n- it must be that same entity's discriminator.\n\nA `type: \"something else\"`, a `type: 5`, or another entity's\ndiscriminator under that key leaves the document alone.\n`documentsWithAFieldOfThatNameStayDocuments` covers those three. This is\nthe rule that has always applied to the configured `_t` key, extended to\nthe keys entities choose themselves.\n\nMigration note: MorphiaOrg/morphia-docs#26 adds \"Untyped values and\nper-entity discriminator keys\" to the 3.0 migration page. It describes\nthis change and what to check. #4459 (the 2.5 → 3.0 audit) should pick\nit up too.\n\n## Decisions to review\n\n- **Untyped values only, not ids.** See above.\n- **Exact match on the entity's own key**, not any registered\ndiscriminator under any declared key. That keeps plain documents from\nconverting as far as possible.\n- **The configured key is unchanged,** in untyped values and in ids.\n- **Field order decides between two discriminators.** An untyped\ndocument holding discriminators under both the configured key and an\nentity's own key resolves by whichever comes first, as `ObjectCodec`\nalready stopped at the first match. Morphia never writes both for one\nentity. Since ids only honor the configured key, this can't make the\nsession and references disagree. Scanning every field to prefer one key\nwasn't worth the cost for documents Morphia doesn't produce.\n- **`ObjectCodec.forIds` only swaps in the id mode for Morphia's own\n`ObjectCodec`** (exact class). A subclass a provider supplies keeps\nreading ids its own way (found in Copilot's round 3; covered by\n`aCustomObjectCodecStillReadsIds`).\n- **Known limitation, not addressed:** an id typed as a `Map` whose\nvalues include an entity with its own key. The id property decodes such\na nested value as the entity, while the session key keeps it a\n`Document`. Copilot's third-round summary hinted at this without an\ninline comment, and I haven't reproduced it. It falls under the\nsession-key design in #4471–#4473.\n- **Only mapped entities are recognized.** A key is known once its\nentity is mapped, which with the default package scan happens at\nstartup.\n\n## Testing\n\nNew `TestOwnDiscriminatorKey`, run against a server:\n- `untypedValuesLoadAsTheirEntity`: an `Object` field, a `List<Object>`\nand a `Map<String, Object>` holding an entity with its own key, plus a\ncontrol under the configured key. **Fails on master.**\n- `documentsWithAFieldOfThatNameStayDocuments`: plain documents whose\n`_kind` field holds a non-discriminator string, a number, or another\nentity's discriminator all stay `Document`s.\n- Guards that own-key ids behave as on master. Each passes on master,\nand the last three **failed on this PR's first version**:\n- `referencesByAnIdWithItsOwnKey`: eager, lazy, id-only and list\nreferences;\n  - `anIdWithItsOwnKeyLoadsOnce`: a lifecycle owner;\n- `aLifecycleOwnerClosesACycleThroughAnIdWithItsOwnKey`: the review's\nfirst case;\n  - `aMapOfReferencesClosesACycleThroughAnIdWithItsOwnKey`: its second;\n  - `anIdWithItsOwnKeyLoadsOnceUnderAnOwnerWithoutCallbacks`: its third.\n- `aListOfReferencesFindsTargetsWithAnUntypedIdWithItsOwnKey`: an `@Id\nObject id` holding an own-key id, referenced only from a list. It came\nback empty on the second version (Copilot's round 2) and is found now.\n\nAlso:\n- `TestDiscriminatorResolution.discriminatorsResolveUnderTheirOwnKey`\nunit-tests `isKey`/`lookup` on both mappers.\n- `TestReferences.compoundIdsWithTheirOwnDiscriminatorKeyCloseCycles`\n(from D12) still passes.\n- Core suite passes with `critter` and with `reflection` (2,535 tests,\n16 skipped).\n- Local Copilot CLI review, one round, on the first version. It found a\nmisplaced javadoc and a configured-key inconsistency in\n`decodesAsEntity`. Both are moot now, since that code is back to master.\n\n## Benchmarks\n\nNone run. The changed code only runs for untyped values, meaning\n`ObjectCodec` on a document, and none of the benchmark models has one.\nIn the scan, the added cost per field is one `getCurrentBsonType()`,\nplus a set lookup for string fields. Id reads take the same path as\nbefore.",
          "timestamp": "2026-11-11T06:35:39Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/f283c310889dc25853d428fc60170f92e2c5043f"
        },
        "date": 1794380531693,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 889.68367059666,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2753.3280655723047,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9379.673468149542,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4801.347611763704,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 564.1730969428005,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 35757.540491239204,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2871.4451382963516,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 2574.912362048078,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 912.8936023864833,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2797.579155603314,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9694.550437449698,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4719.962143500463,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 573.9650019949331,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 35372.75086658867,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2880.9860524156325,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 2648.1671001641052,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 853.9989446461966,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2599.9080691366157,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9188.412918400778,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4778.329060226185,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 409.6171020739084,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 39159.39539752535,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2531.2872520474793,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1867.0867143546243,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 3\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter-runtime\"} )",
            "value": 4.451148725412292,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter-runtime\"} )",
            "value": 9.25052968876648,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter-runtime\"} )",
            "value": 888.5672935823548,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter-runtime\"} )",
            "value": 1332.0871457799428,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter-runtime\"} )",
            "value": 5123.147804179708,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 2187.8713253149795,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 10511.823357184394,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 965.2913448340607,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2953.8924114735933,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1771.255434396783,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 7412.142774558315,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 878.1504464940678,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2738.598209377041,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 22.850375831754473,
            "unit": "us/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 27389.19252104619,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 25270.967730602628,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter-runtime\"} )",
            "value": 1605.9763666761773,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter-runtime\"} )",
            "value": 352.1414716028829,
            "unit": "ns/op",
            "extra": "iterations: 5\nforks: 2\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 392.4473878,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter-runtime\"} )",
            "value": 1443.741403,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter-runtime\"} )",
            "value": 589.894557,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "1ff98e9eebbf9bf81680d3cd4c85f33167ba20c6",
          "message": "Fix stack overflow for recursive embedded types (#4510)\n\nPreserve the supplied codec registry during property resolution to retain cycle detection for recursive entity types. Add persistence regressions for recursive fields, containers, refresh, and custom codecs.",
          "timestamp": "2026-11-16T02:59:33Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/1ff98e9eebbf9bf81680d3cd4c85f33167ba20c6"
        },
        "date": 1794845363719,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 909.5532064706916,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2831.0012517992072,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9484.868690611718,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4645.906213342215,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 561.8752621285405,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 34609.82652544345,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2863.2259763672164,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 2585.465162661881,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 27476.277253469925,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 25327.856483324093,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter-runtime\"} )",
            "value": 1572.978307631446,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter-runtime\"} )",
            "value": 349.94147617040204,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 407.5532876,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter-runtime\"} )",
            "value": 1370.8078456,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter-runtime\"} )",
            "value": 597.0626296,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 908.5491440589534,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2851.9749490616578,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9829.364705179682,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4731.410785001389,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 585.2665146097002,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 35086.55566960098,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2937.5722108326977,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 2623.2290326475318,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 842.9238734494143,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2595.845352002846,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9199.702749097754,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4830.829395073359,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 408.88891210541755,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 39228.12753128487,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2487.8146052564844,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1847.4981151490304,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter-runtime\"} )",
            "value": 4.370437381009315,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter-runtime\"} )",
            "value": 9.042203873182576,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter-runtime\"} )",
            "value": 885.7984189060063,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter-runtime\"} )",
            "value": 1332.0906773680363,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter-runtime\"} )",
            "value": 5162.98065095551,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 2203.1601479543906,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 10502.991894600518,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 973.7474768587155,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2976.1129900593373,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1774.6028106408069,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 7487.098973610314,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 881.7473842694538,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2734.0137279787114,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 30.776622906874408,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "dependabot[bot]",
            "username": "dependabot[bot]",
            "email": "49699333+dependabot[bot]@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "05759847a73c50e1444ddf35163c18b7bea69bcf",
          "message": "Bump the maven-dependencies group with 4 updates (#4526)\n\nBumps the maven-dependencies group with 4 updates:\n[ch.qos.logback:logback-classic](https://github.com/qos-ch/logback),\n[com.google.devtools.ksp:symbol-processing-api](https://github.com/google/ksp),\n[com.google.devtools.ksp:symbol-processing-common-deps](https://github.com/google/ksp)\nand\n[com.google.devtools.ksp:symbol-processing-aa-embeddable](https://github.com/google/ksp).\n\nUpdates `ch.qos.logback:logback-classic` from 1.6.6 to 1.6.7\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/qos-ch/logback/releases\">ch.qos.logback:logback-classic's\nreleases</a>.</em></p>\n<blockquote>\n<h2>Logback 1.6.7</h2>\n<h3>2026-11-14 Release of logback version 1.6.7</h3>\n<p>• The <code>scan</code> attribute of the\n<code>&lt;propertiesConfigurator&gt;</code> element, when\nset, now takes precedence over the <code>scan</code> attribute of the\ntop-level\n<code>&lt;configuration&gt;</code> element, in both directions. With\n<code>scan=&quot;true&quot;</code>\nand scanning disabled or unset at the top level, the properties file\nis now actually monitored for changes. Previously, the file was\nadded to the watch list but no task ever polled it. The scan period\nis taken from the <code>scanPeriod</code> attribute of the top-level\n<code>&lt;configuration&gt;</code> element. Conversely, with\n<code>scan=&quot;false&quot;</code> and\n<code>scan=&quot;true&quot;</code> at the top level, the properties file\nis no longer\nmonitored. Moreover, when several <code>&lt;propertiesConfigurator\nscan=&quot;true&quot;&gt;</code>\nelements are present without top-level scanning, all\nthe referenced files are now monitored. Previously, only the last\none was.</p>\n<p>• Two new modules, <em>logback-core-kryo</em> and\n<em>logback-classic-kryo</em>,\nencode and decode logging events with the <a\nhref=\"https://github.com/EsotericSoftware/kryo\">Kryo 5</a> serialization\nlibrary. <a\nhref=\"https://logback.qos.ch/manual/encoders.html#KryoEncoder\"><code>KryoEncoder</code></a>\nwrites <code>ILoggingEvent</code> instances into a\n<strong>compact binary stream</strong> and <code>KryoDecoder</code>\nreads them back. The\nstream is framed so that the decoder can recover from torn or truncated\nwrites, for example after a crash of the application. Both modules\nrequire\nJava 11 and ship with JPMS module descriptors, namely\n<code>ch.qos.logback.core.kryo</code>\nand <code>ch.qos.logback.classic.kryo</code>. See also the relevant\ndocumentation\nat <a\nhref=\"https://logback.qos.ch/manual/encoders.html#KryoEncoder\">KryoEncoder</a>.</p>\n<p>• Added the <code>toBooleanObject(String, Boolean)</code> and\n<code>toLopsidedBooleanObject</code> methods in\n<code>OptionHelper</code>.</p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/8b97c2fe6dd0cfa298ed3c3dd4f500b942edc63a\"><code>8b97c2f</code></a>\nprepare release 1.6.7</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/764b5c4613edb5c0920edfe7ff2404e778a0f0f1\"><code>764b5c4</code></a>\nkryo: use stream version 0 when KryoEncoder is set to Vanilla</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/b29f465c3a3556a5432f768d37f0b3e127ebc076\"><code>b29f465</code></a>\nkryo: remove V3 and V4 stream encodings, keep Vanilla and V5</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/d42c0129146630e7d769e9e8c2261bb68a3c04e5\"><code>d42c012</code></a>\nadd logback-core-kryo and logback-classic-kryo modules</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/069d51abcd1549d67f872fc4a315d585150f8087\"><code>069d51a</code></a>\nremove dead code</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/271d89c82cad3b7071478610e2eea2013210bb6f\"><code>271d89c</code></a>\nhonor scan attribute of &lt;propertiesConfigurator&gt; in both\ndirections</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/b01611fddfddd58ff03be4c7cbb37b6a4e7161ca\"><code>b01611f</code></a>\nadded a OptionHelper#toLopsidedBooleanObject</li>\n<li><a\nhref=\"https://github.com/qos-ch/logback/commit/b1267ca05580340c42aca3985394de6e9093e501\"><code>b1267ca</code></a>\nstart work on 1.6.7-SNAPSHOT</li>\n<li>See full diff in <a\nhref=\"https://github.com/qos-ch/logback/compare/v_1.6.6...v_1.6.7\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-api` from 2.3.13 to\n2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-api's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-common-deps` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-common-deps's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-aa-embeddable` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-aa-embeddable's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-common-deps` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-common-deps's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\nUpdates `com.google.devtools.ksp:symbol-processing-aa-embeddable` from\n2.3.13 to 2.3.14\n<details>\n<summary>Release notes</summary>\n<p><em>Sourced from <a\nhref=\"https://github.com/google/ksp/releases\">com.google.devtools.ksp:symbol-processing-aa-embeddable's\nreleases</a>.</em></p>\n<blockquote>\n<h2>2.3.14</h2>\n<h2>What's Changed</h2>\n<ul>\n<li>Fix regression where library symbols disappear during concurrent KSP\nexecutions by only clearing <code>CoreJarFileSystem</code> handlers when\nno executions are active (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3286\">#3286</a>)</li>\n<li>Implement support for reading Kotlin context parameters\n(<code>KSContextParameter</code>) on functions and properties (<a\nhref=\"https://redirect.github.com/google/ksp/issues/2472\">#2472</a>)</li>\n<li>Skip Analysis API session initialization and processor execution\nduring incremental builds when no files are dirty (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3256\">#3256</a>)</li>\n<li>Fix <code>KSAnnotation.arguments</code> omitting <code>vararg</code>\nparameters when annotations are applied with no arguments (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3271\">#3271</a>)</li>\n<li>Align <code>KSAnnotation.defaultArguments</code> behavior across\nplatforms by not falling back to an empty array on JVM for array-typed\nparameters (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3233\">#3233</a>)</li>\n<li>Fix <code>KSTypeParameter.bounds</code> returning expanded type\narguments when the bound is a type alias (<a\nhref=\"https://redirect.github.com/google/ksp/issues/3242\">#3242</a>)</li>\n</ul>\n<h2>Contributors</h2>\n<ul>\n<li>Thanks to <a\nhref=\"https://github.com/bcorso\"><code>@​bcorso</code></a>, and everyone\nwho reported bugs and participated in discussions!</li>\n</ul>\n<p>Full Changelog: <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">https://github.com/google/ksp/compare/2.3.13...2.3.14</a></p>\n</blockquote>\n</details>\n<details>\n<summary>Commits</summary>\n<ul>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a3aaaabae570bae3ab4b84e72385483a14ab4498\"><code>a3aaaab</code></a>\nSkip impossible URL lookups</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/ff066aca3f800b8c61cf4d1c20e7518035247e84\"><code>ff066ac</code></a>\nFix potential memory leak in jarFileSystem cleanup</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/e2c1e7696a8f5380cb5515b4d6f2caa9774e269c\"><code>e2c1e76</code></a>\nRun LibraryRootsSearchScopeTest in isolation</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/5f7fa4b24ab2ebab15bff5da6a34539208108d50\"><code>5f7fa4b</code></a>\nKSP2: Skip the Analysis API session and processors when an incremental\nrun ha...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/3ed0f292b993796fa2df68d4ca203257e73dc015\"><code>3ed0f29</code></a>\nRead KSBackingFieldJavaImpl.modifiers from the underlying Java field\nPSI</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/a2133e0e320a6bc14fac30010dfdfb5e2d342b12\"><code>a2133e0</code></a>\nRemove wrong leading '/' in test path</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/9dd67d2487a51853d68850ee2d21f17b6158ab9e\"><code>9dd67d2</code></a>\nFix KSBackingField case in <code>mapToJvmSignatureInternal</code></li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/cae8dc66f772085e12901220b17375c631ab7388\"><code>cae8dc6</code></a>\nAdd helper functions in KSPUnitTestSuite</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/96ba20a67aaf8fe7c48ceab49c2fb620c59aee71\"><code>96ba20a</code></a>\nOnly clear CoreJarFileSystem handlers when no concurrent KSP executions\nare a...</li>\n<li><a\nhref=\"https://github.com/google/ksp/commit/1b0eb9a1696a03ffa53429078af9700b483dad47\"><code>1b0eb9a</code></a>\nFallback to root URLs in LibraryRootsSearchScope when JAR handlers are\ncleared</li>\n<li>Additional commits viewable in <a\nhref=\"https://github.com/google/ksp/compare/2.3.13...2.3.14\">compare\nview</a></li>\n</ul>\n</details>\n<br />\n\n\nDependabot will resolve any conflicts with this PR as long as you don't\nalter it yourself. You can also trigger a rebase manually by commenting\n`@dependabot rebase`.\n\n[//]: # (dependabot-automerge-start)\n[//]: # (dependabot-automerge-end)\n\n---\n\n<details>\n<summary>Dependabot commands and options</summary>\n<br />\n\nYou can trigger Dependabot actions by commenting on this PR:\n- `@dependabot rebase` will rebase this PR\n- `@dependabot recreate` will recreate this PR, overwriting any edits\nthat have been made to it\n- `@dependabot show <dependency name> ignore conditions` will show all\nof the ignore conditions of the specified dependency\n- `@dependabot ignore <dependency name> major version` will close this\ngroup update PR and stop Dependabot creating any more for the specific\ndependency's major version (unless you unignore this specific\ndependency's major version or upgrade to it yourself)\n- `@dependabot ignore <dependency name> minor version` will close this\ngroup update PR and stop Dependabot creating any more for the specific\ndependency's minor version (unless you unignore this specific\ndependency's minor version or upgrade to it yourself)\n- `@dependabot ignore <dependency name>` will close this group update PR\nand stop Dependabot creating any more for the specific dependency\n(unless you unignore this specific dependency or upgrade to it yourself)\n- `@dependabot unignore <dependency name>` will remove all of the ignore\nconditions of the specified dependency\n- `@dependabot unignore <dependency name> <ignore condition>` will\nremove the ignore condition of the specified dependency and ignore\nconditions\n\n\n</details>\n\nSigned-off-by: dependabot[bot] <support@github.com>\nCo-authored-by: dependabot[bot] <49699333+dependabot[bot]@users.noreply.github.com>",
          "timestamp": "2026-11-20T10:00:13Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/05759847a73c50e1444ddf35163c18b7bea69bcf"
        },
        "date": 1795459362583,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 881.0743619371405,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2770.0628182284227,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9591.528861479888,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4706.828870728843,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 561.4776862331929,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 34750.96957327202,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2835.705571181238,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 2557.652714106537,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 27343.37355231618,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 25400.56059087165,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter-runtime\"} )",
            "value": 1555.5020519763405,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter-runtime\"} )",
            "value": 358.85921395657414,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 429.6906798,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter-runtime\"} )",
            "value": 1376.29231,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter-runtime\"} )",
            "value": 601.1638884,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 909.178166146237,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2844.3642010812473,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9888.494872763367,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4677.95192193838,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 564.5796657977587,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 35130.55596238324,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2910.741882421813,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 2605.0535899602214,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 842.6318414653725,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2578.0311739899935,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9156.753253815956,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4878.6282285921725,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 413.11986131087144,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 39640.250146220285,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2481.599057255506,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1855.6442294497842,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter-runtime\"} )",
            "value": 4.301523298417281,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter-runtime\"} )",
            "value": 8.976935096398693,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter-runtime\"} )",
            "value": 883.5440138850528,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter-runtime\"} )",
            "value": 1319.9249736168213,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter-runtime\"} )",
            "value": 5115.81807181012,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 2160.5901824816933,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 10385.965494023145,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 974.6640838879941,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2982.5311684056633,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1753.9361666470163,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 7457.172589937184,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 890.7334405262357,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2711.5145081683595,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 34.37034262664604,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "ca21864412958fac10390dbe74ee7c5831b435e1",
          "message": "Compare the moved mapping annotations in core's revapi check (#4646)\n\n## Problem\n\nIn 2.5, the mapping annotations (`@Entity`, `@Id`, `@Indexed`,\n`@Reference`, ...) lived inside `morphia-core`. In 3.0 they moved,\nkeeping their package and names, to the `morphia-annotations` artifact,\nwhich core depends on. Revapi only analyzes the jar being built, so\ncore's report (`-Dcode-audits`) treated those types as gone:\n\n- 22 annotations, including `@Id`, `@Entity` and `@Indexed`, were\nreported as `java.class.removed`. For users they weren't removed: they\ncome in transitively through core.\n- Because those types looked removed, revapi never compared their\nmembers, so real breaking changes went unreported. For example,\n`@Indexed.value()` now returns `dev.morphia.mapping.IndexDirection`\ninstead of `dev.morphia.utils.IndexDirection`.\n\n## Fix\n\nDeclare `morphia-annotations` as a `promotedDependency` of core's revapi\ncheck. Revapi then treats it as part of core's new API, so each moved\nannotation is compared with its 2.5.3 version.\n\nBefore and after, in core's `target/revapi.json`:\n\n| | before | after |\n|---|---|---|\n| annotation findings | 26 (all `class.removed`) | 10 |\n| false removals | 22 | 0 |\n\nChanges that are now reported:\n- `@Indexed.value()` and `@Field.type()` now return\n`dev.morphia.mapping.IndexDirection` / `IndexType` instead of the\n`dev.morphia.utils` types.\n- `@EntityListeners.value()` is now `Class<? extends\nEntityListener<?>>[]`, not `Class<?>[]`.\n- `@Reference` lost an annotation.\n\nThe four remaining annotation removals are genuine.\n\n## Decisions for review\n\n- **Core only.** Kotlin and validation never shipped the annotations in\ntheir 2.5.3 jars. Promoting the dependency there would report every\nannotation as newly added, which is just noise.\n- **Profile-level `<configuration>`.** The setting goes on core's\n`code-audits` plugin entry. Maven merges it with the root\n`pluginManagement` configuration, so the shared config file, the JSON\nreporter and the `verify` binding still apply.\n\nPart of #4485.",
          "timestamp": "2026-11-30T17:43:40Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/ca21864412958fac10390dbe74ee7c5831b435e1"
        },
        "date": 1796067481337,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 678.4101610323578,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2194.6476405862445,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 7581.310575390563,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 3703.143310861015,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 396.86976377174295,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 29704.39460129004,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2238.7908354336455,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1990.060405701937,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 21481.55048696876,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 20565.728133292658,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter-runtime\"} )",
            "value": 1192.3066760642857,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter-runtime\"} )",
            "value": 272.97825706265525,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 334.0803031,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter-runtime\"} )",
            "value": 1084.7745504,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter-runtime\"} )",
            "value": 493.1666852,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 705.6614186765668,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2352.1258853994996,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 8130.951809129694,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 3972.6438540858917,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 408.8927086197753,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 30165.74532224122,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2298.3301782800304,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 2081.2355685350026,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 669.1595889755471,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2099.977816414778,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 7464.874173727662,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 3938.0711416032514,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 320.5977174755943,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 32526.160248347525,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 1900.0513885446842,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1439.8486985465872,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter-runtime\"} )",
            "value": 3.481998389264141,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter-runtime\"} )",
            "value": 6.462227347261386,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter-runtime\"} )",
            "value": 671.6559900984473,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter-runtime\"} )",
            "value": 1043.3344715560877,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter-runtime\"} )",
            "value": 3850.5772640182986,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1739.3590333685113,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 8333.111786556476,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 751.523985964773,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2311.5536715556436,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1366.428176234277,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 6006.825752322771,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 707.4441390869787,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2277.1128440804723,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 21.51995777173834,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "a40e3fb2e6526d4180130ca3af8191995f1eeaf8",
          "message": "Remove the critter criteria plan and mark the design implemented (#4793)\n\nLast of the stacked PRs for the criteria design, on top of #4788 (the\ndesign and the plan). Merge it after the implementation PRs: #4789,\n#4790, #4791, #4792.\n\nThe implementation plan in `design/critter-criteria-plan.md` has been\ncarried out, so it is deleted; the design doc is what stays. The design\nis updated to say it is implemented and to correct what implementation\nshowed to be wrong:\n\n- **The example query** passed `FindOptions` to `iterator()`, which\n3.0's `Query` no longer takes.\n- **Generated list and map steps** hand their argument to\n`ListPropertyPath` and `MapPropertyPath`, so bad indexes, filter\nidentifiers and keys are rejected; the sample showed plain\nconcatenation.\n- **The id-field rule** is now one of the shared discovery rules, not\nsomething still to be moved.\n- Smaller points: a criteria-name clash split across processing rounds\ngets the \"already exists\" error; enums and annotation types get no\nclass; a property with no criteria to link to is a plain list or map\npath when it is a collection or map; raw superclasses, `concreteClass`\nnaming a container class, property names that are not identifiers, types\nthat resolve in a later round, Kotlin test entities needing `test-kapt`,\nand the all-digit name check being implemented.\n\nNothing else links to the plan file.",
          "timestamp": "2026-12-07T16:44:17Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/a40e3fb2e6526d4180130ca3af8191995f1eeaf8"
        },
        "date": 1796672672489,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 880.1749940547237,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2796.8219255084714,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9564.676910182408,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4579.456684440302,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 567.3853356538148,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 34707.1708869546,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2835.7840494273064,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 2542.1626401301687,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 27020.11299674341,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 25284.581258313472,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter-runtime\"} )",
            "value": 1521.616568745652,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter-runtime\"} )",
            "value": 346.9278786564689,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 413.0391584999999,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter-runtime\"} )",
            "value": 1328.763445,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter-runtime\"} )",
            "value": 619.9277497999999,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 961.1507261725351,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2811.2742573165456,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9856.305484290157,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4647.000148172077,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 581.6068900945949,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 35193.97922362751,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2866.5236802703052,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 2607.6518387151496,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 843.8883803843714,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2580.742659772222,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 9069.749900019922,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 4750.028807650412,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 416.9200831855112,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 39803.37605771212,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 2471.457885325035,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1866.5892519116044,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter-runtime\"} )",
            "value": 4.300730511296666,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter-runtime\"} )",
            "value": 9.455613426508352,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter-runtime\"} )",
            "value": 875.6389253304629,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter-runtime\"} )",
            "value": 1313.2376556383765,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter-runtime\"} )",
            "value": 5117.467310237839,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 2174.3603723737647,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 10484.628171070704,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 966.7953409448805,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2970.122589916812,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1765.1268682125726,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 7527.819717862585,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 879.6445363285139,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 2745.981643056335,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 31.001871602728833,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "b4b09f3e45cb4269ec6b48cbe5dfb1416c04d11b",
          "message": "Remember which subtypes an entity encoder hands off (#4831)\n\n## Problem\n\nWhen an entity's encoder gets a value whose class isn't the model's own, `EntityEncoder.encode` calls `encodesDirectly`. That asks the mapper whether the class is mapped as the model (a proxy or an anonymous subclass) before handing the value to the subtype's codec. The answer costs a `ClassValue` lookup, two map lookups and a model compare, and it never changes for a class. A polymorphic collection pays it for every element. For example, a `List<Shape>` holding circles, squares and rectangles goes to `Shape`'s codec first for each element. Profiling POLYMORPHIC encode put about 20% of the time in this decision (#4825).\n\n## Change\n\nEach `EntityEncoder` remembers the codecs it has handed subtypes to, and later values of those classes go straight to them. The handoff still has exactly one call site. An earlier version that added a second call site made the JIT unstable, with forks spread from 2,714 to 4,567 ns.\n\nThe cache is narrow on purpose (Codex review caught the first two):\n- **Per encoder, filled only by its own subtype branch.** An earlier version reused `MorphiaCodec`'s subtype-codec map. `codecForSubtype` is public, so calling it with a proxy or anonymous-subclass class could have cached the codec itself, and encoding that class would then recurse until it overflowed the stack. Classes encoded directly never enter this cache, and it never holds the encoder's own codec. Replacing the encoder through `setEncoder` starts a fresh cache.\n- **Only `EntityEncoder` and `LifecycleEncoder` use it.** Their `encodesDirectly` depends on the class alone. A subclass may override it to decide per value, so a subclass's encoder keeps asking every time.\n- **`LifecycleEncoder` isn't sped up.** It makes its own `encodesDirectly` check before calling `super.encode`, so its subtype values still pay for the lookup. It only reaches the cache for values it already decided to encode directly, and those never enter the cache.\n\n`TestSubtypeHandoff`, under both mappers, checks:\n- subtypes encode through their own codecs, the same as encoding them directly, including repeated and mixed classes;\n- an anonymous subclass still encodes as its base after `codecForSubtype` has been called for it;\n- a subclass encoder whose decision depends on the value is asked every time. A temporary mutation that enabled the cache for every encoder failed this test under both mappers.\n\nThe full `morphia-core` suite passes under critter, then reflection (2874 tests each).\n\n## Results (`CodecBenchmark` encode, critter, ns/op, interleaved rounds, 5 forks)\n\nBoth sides of this comparison include #4827's `shouldSerialize` fix. That's the base this change was measured on, and it's independent of this PR.\n\n| | without | with |\n|---|---:|---:|\n| POLYMORPHIC | 3,077 / 3,029 | 2,577 / 2,636 (−15%) |\n| mixed (8 models) | 17,954 / 17,857 | 17,326 / 17,118 (−4%) |\n| SIMPLE | 456 / 441 | 442 / 441 |\n| COLLECTIONS | 6,111 / 6,076 | 6,174 / 6,076 |\n\nEvery fork is within about 5% of its run's score, and allocation is unchanged.\n\n## Decisions to review\n\n- **Not merged with #4827.** The two changes are independent, so they're separate PRs. Their gains add up: POLYMORPHIC critter encode is about 4,100 ns on master, about 3,050 with #4827, and about 2,600 with both.\n- **Backports:** #4832 (2.5.x) and #4833 (2.4.x). The gain there is smaller (2–7% on a rough timing loop), because 2.x looked the subtype codec up in the registry rather than the mapper.",
          "timestamp": "2026-12-14T04:16:42Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/b4b09f3e45cb4269ec6b48cbe5dfb1416c04d11b"
        },
        "date": 1797300190316,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 609.780765565011,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1730.5731211272978,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 5742.755000652004,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 2944.0296592176214,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 377.89039525657734,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 22227.15621727374,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 1732.0976450385288,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1753.9662040922826,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 922.7053203378135,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 4576.235594438133,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 390.97733309185,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1485.3672232888673,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 22.096812478854304,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 17701.67772952872,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 14712.290073842327,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 6423.583488151791,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 4834.190034167044,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter-runtime\"} )",
            "value": 1155.2783637078198,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter-runtime\"} )",
            "value": 297.1983516568289,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 289.69247120000006,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter-runtime\"} )",
            "value": 971.5300901999999,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 654.6634273023852,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1847.8888296842244,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 6159.948473838293,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 3101.043656750971,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 401.22650806830063,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 23455.40067959263,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 1900.5120765447411,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1820.2880220506138,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter-runtime\"} )",
            "value": 403.9937866,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 330.86999611680096,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1200.3654872600125,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 5146.584356333351,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 2109.820563395203,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 199.42896202919465,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 28440.841371313403,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 1725.4104698529059,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1459.9859203266772,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 599.6949704906197,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1709.7007053969398,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 2943.2180337494606,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 385.69999618886055,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 318.0705373439408,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1186.0747969554004,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 2139.057702156771,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 194.204776054583,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter-runtime\"} )",
            "value": 3.2151349320807694,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter-runtime\"} )",
            "value": 6.276086741958697,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter-runtime\"} )",
            "value": 599.7850892741654,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter-runtime\"} )",
            "value": 899.6042466441504,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter-runtime\"} )",
            "value": 3137.772350836109,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1560.763071845893,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 7565.760796641681,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 658.2917109575815,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1886.3600551858415,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Justin Lee",
            "username": "evanchooly",
            "email": "evanchooly@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "b36e2a3010e717313c53daa1d7b6369dde9e405f",
          "message": "Reject an update that repeats an operator on a field (#4887)\n\nFixes #4884\n\n## Problem\n\nWhen one update used the same operator twice on a field, only the last\none was sent, with no error. The issue had seen this only for `$pull`.\nEncoding a repeated pair for every operator on unpatched code confirmed\nit for all of them, for example:\n\n| Update | Sent before |\n|---|---|\n| `inc(\"stars\", 1), inc(\"s\", 2)` (`stars` is stored as `s`) | `{$inc:\n{s: 2}}` |\n| `push(\"tags\", \"a\"), push(\"tags\", \"b\")` | `{$push: {tags: \"b\"}}` |\n| `pull(\"results\", eq(\"score\", 1)), pull(\"results\", eq(\"score\", 5))` |\n`{$pull: {results: {score: 5}}}` |\n| `and(\"stars\", 1), or(\"stars\", 2)` | `{$bit: {stars: {or: 2}}}` |\n\n## Fix\n\n`Operations.toDocument`, which builds the update for both `update(..)`\nand `modify(..)`, now throws a `ValidationException` when an operator's\nstored field path is already taken:\n\n> The update repeats $inc on 's'. An update can hold an operator only\nonce per field, so all but the last would be lost.\n\nIt throws while the update is being built, so nothing is sent, and the\nquery can be used again. The same operator on different fields still\nmerges.\n\n## Decisions to review\n\n- **`set` throws too**, as the issue asks. This is the case most likely\nto affect 2.x code, which may set a default and rely on a later `set`\noverriding it.\n- **`set(entity)` with `set(\"field\", ..)`** throws when the entity\nstores that field. Before, whichever came last won. If the entity has\nnothing to store for the field, both are sent, as today.\n- **`and`, `or` and `xor` on one field are now all sent**, as `{$bit:\n{n: {and: .., or: ..}}}`. They can be told apart from a repeat, nothing\nis lost, and a test checks that the server applies them in call order.\nUsing the same one twice throws, and so does mixing them with\n`bit(field, value)`. If you'd rather throw here as well, delete the\n`$bit` branch in `Operations.add`.\n- **Repeats that lose nothing also throw**, such as two `unset` calls on\none field, because the issue covers every operator. Repeating a name\ninside a single `unset(\"a\", \"a\")` is still accepted.\n- **`setOnInsert` with one map** holding both a property's Java name and\nits stored name throws too. It lost a value the same way, inside\n`SetOnInsertOperatorCodec`.\n\n## Operators Morphia adds itself\n\n- **Version `$inc`:** it's skipped when the update already increments\nthe version, so it never repeats.\n- **`merge`:** the default sends one `set(entity)`. With `unsetMissing`\nit sends one `$set` or `$unset` per mapped property. Neither can repeat,\nso a failed check can't leave a raised version on the entity.\n- **Bulk and replace paths** don't build updates this way.\n\n## Found, not fixed\n\n`merge(entity, new InsertOneOptions().unsetMissing(true))` always fails\nfor an entity with a version property: it sends both `$set` and `$inc`\nfor the version, and the server rejects that as a conflict (code 40). I\nreproduced it with this fix removed. It needs its own issue.\n\n## Tests\n\n- `TestUpdateOperations`: every operator repeated through its Java and\nstored names, via `update`, a multi upsert and `modify`, with the stored\ndocument unchanged afterwards; operators that don't repeat; mixed\nbitwise operators; and `set(entity)` with `set(field)`.\n- `TestVersioning`: versions after a rejected update, an explicit\nversion increment, `set(entity)` and `merge`.\n- Full `morphia-core` suite: 3036 tests each under critter and then\nreflection, 0 failures, 25 skipped\n\nNo public signatures or critter output change, and there's no recipe,\nsince fixing a repeat needs a decision about which value was meant. Both\n3.0 migration guides get an entry in\nhttps://github.com/MorphiaOrg/morphia-docs/pull/75 (draft).\n\n## Local review\n\n- Codex on the code, round 1: no findings. It couldn't run the Maven\ntests in its sandbox.\n- Codex on the docs: round 1 had three findings, all fixed; round 2 had\nnone\n- Copilot CLI: not run, because the monthly quota is used up.\n\n🤖 Generated with [Claude Code](https://claude.com/claude-code)",
          "timestamp": "2026-12-21T04:52:21Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/b36e2a3010e717313c53daa1d7b6369dde9e405f"
        },
        "date": 1797868624762,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 518.9274771751047,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1618.235603328742,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 5404.984494056556,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 2650.046931123322,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 300.3333165062804,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 20490.580744942978,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 1647.7075067539065,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1466.5061154215196,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 900.224017648343,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 3918.9508943725154,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 353.4104689549122,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1320.8115300590373,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 19.198374816412592,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 15508.161910381918,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 12097.499175828685,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 5720.065905176877,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 3835.7388402176616,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter-runtime\"} )",
            "value": 992.273033993025,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter-runtime\"} )",
            "value": 197.1940664753319,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 267.9128272,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter-runtime\"} )",
            "value": 937.4504393999999,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 519.489315407605,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1703.3922420389727,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 6098.026880806986,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 2834.366624824458,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 310.499886653117,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 20948.09081943343,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 1709.4223432564015,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1511.6742000130794,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter-runtime\"} )",
            "value": 428.6642688,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 299.60585488009355,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1097.2698122013646,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 4180.946952192059,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 1741.9872758054673,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 183.41348735561832,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 21380.001750329735,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 1407.8312128877976,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1055.4149336989503,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 522.8889003114133,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1621.8000866585992,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 2742.9338934541843,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 305.79132614475566,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 301.1111088409994,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1135.8997083673405,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 1920.7821499696374,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 188.12057445068086,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter-runtime\"} )",
            "value": 2.656492568341814,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter-runtime\"} )",
            "value": 5.070871656729185,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter-runtime\"} )",
            "value": 503.67684429276346,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter-runtime\"} )",
            "value": 802.2982846399955,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter-runtime\"} )",
            "value": 2851.517555356115,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1398.6228368683899,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 6381.253596393832,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 557.0215027310837,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1776.6830397000217,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      },
      {
        "commit": {
          "author": {
            "name": "Liu Hao",
            "username": "lll-hhh",
            "email": "169072815+lll-hhh@users.noreply.github.com"
          },
          "committer": {
            "name": "GitHub",
            "username": "web-flow",
            "email": "noreply@github.com"
          },
          "id": "ac8f92984f941677946c342b2174d3b703910483",
          "message": "Advance DocumentReader after terminal BSON values (#4860)\n\n### Summary\n\nFixes #4859.\n\nWhen a load listener receives a `Document`, Morphia decodes entity\ndocuments through `DocumentReader`. The `readMinKey()`, `readMaxKey()`,\nand `readUndefined()` implementations were empty, so the reader remained\nin `State.VALUE`. The next property read then failed with:\n\n`IllegalStateException: readName can only be called when State is NAME,\nnot when State is VALUE.`\n\nThe same entity decodes normally without a listener, and the bug affects\nproperties declared as either the terminal BSON type or `Object` under\nboth the reflection and critter mappers.\n\n### What changed\n\n- Validate that the current BSON type matches `MIN_KEY`, `MAX_KEY`, or\n`UNDEFINED` before advancing the reader, matching the `BsonReader`\ncontract.\n- Throw `BsonInvalidOperationException` for a wrong type without\nconsuming the current value.\n- Add direct reader coverage and extend `CodecHarnessTest` with\n`MinKey`, `MaxKey`, and `BsonUndefined` properties (typed and `Object`\ndeclarations) so listener decoding is compared with plain codec\ndecoding.\n\nThe type-check helpers mirror the pattern proposed for other typed reads\nin #4504. That PR intentionally leaves these three terminal methods\nuntouched; this change stays scoped to #4859.\n\n### Validation\n\n- Before the fix, `DocumentReaderTerminalTest` reproduced 3 errors (the\nreader was not advanced for `MinKey`, `MaxKey`, and `Undefined`) and 1\nfailure (a wrong-type call was accepted).\n- `.\\mvnw.cmd -B -ntp test -pl :morphia-core\n\"-Dtest=CodecHarnessTest,DocumentReaderTerminalTest\"\n\"-Dmorphia.mapper=critter\" \"-Ddeploy.skip=true\"` — 901 passed, 0 failed.\n- The same command with `-Dmorphia.mapper=reflection` — 901 passed, 0\nfailed.\n- `.\\mvnw.cmd -B -ntp test -pl :morphia-core\n\"-Dtest=DocumentReaderTerminalTest\" \"-Ddeploy.skip=true\"` — 4 passed, 0\nfailed.\n- Spotless and `git diff --check` passed.\n\nFull `./mvnw verify` was not run locally; validation focused on the\naffected reader and codec harness parity.\n\nGenerated with [OpenAI Codex](https://openai.com/codex/)\n\n---------\n\nCo-authored-by: Justin Lee <evanchooly@users.noreply.github.com>",
          "timestamp": "2026-12-28T06:05:09Z",
          "url": "https://github.com/MorphiaOrg/morphia/commit/ac8f92984f941677946c342b2174d3b703910483"
        },
        "date": 1798478194007,
        "tool": "jmh",
        "benches": [
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 601.283148087916,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1748.0068477883108,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 5726.613421830606,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 2976.0222447877177,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 380.6578741603825,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 22463.75580775081,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 1744.7439336464447,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1759.2610818365415,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 914.3972584595283,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 4571.292445835092,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 390.37228232339106,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.encode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1483.7102736726551,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.warmMapping ( {\"variant\":\"critter-runtime\"} )",
            "value": 21.70017610872619,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 17636.493870623213,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 14665.285920824368,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.decode ( {\"variant\":\"critter-runtime\"} )",
            "value": 6346.271247318993,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MixedCodecCeilingBenchmark.encode ( {\"variant\":\"critter-runtime\"} )",
            "value": 4744.2655102531635,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.queryDocument ( {\"variant\":\"critter-runtime\"} )",
            "value": 1338.761255420375,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.QueryBenchmark.translatedPath ( {\"variant\":\"critter-runtime\"} )",
            "value": 298.1432236538433,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.coldStart ( {\"variant\":\"critter-runtime\"} )",
            "value": 293.5707692,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 10\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanEverything ( {\"variant\":\"critter-runtime\"} )",
            "value": 990.4502984000001,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 652.4768141318143,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1826.3429351617228,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 6141.28018828706,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 3145.795644932497,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 405.7833368990121,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 23417.903016700635,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 1920.8076643012241,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.decodeInCursor ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1815.1477168019667,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.MappingBenchmark.scanModelsPackage ( {\"variant\":\"critter-runtime\"} )",
            "value": 412.7919674000001,
            "unit": "ms/op",
            "extra": "iterations: 1\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 331.5582273732998,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1218.655662482785,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 5258.587872944322,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 2101.749626447713,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 203.29243191877225,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"ARRAYS\",\"variant\":\"critter-runtime\"} )",
            "value": 28671.955492992434,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"CONCRETE_COLLECTIONS\",\"variant\":\"critter-runtime\"} )",
            "value": 1740.5003201414004,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecBenchmark.encode ( {\"model\":\"LAZY_REFERENCE\",\"variant\":\"critter-runtime\"} )",
            "value": 1443.4486469063806,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 610.2125004250205,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1694.0472316234004,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 2905.611072366601,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.decode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 387.0346936057712,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 323.43417286216373,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1195.521545451712,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"POLYMORPHIC\",\"variant\":\"critter-runtime\"} )",
            "value": 2129.274772282274,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.CodecCeilingBenchmark.encode ( {\"model\":\"LIFECYCLE\",\"variant\":\"critter-runtime\"} )",
            "value": 192.7110009816881,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copy ( {\"variant\":\"critter-runtime\"} )",
            "value": 2.5602942491314513,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DatastoreBenchmark.copyAndDecode ( {\"variant\":\"critter-runtime\"} )",
            "value": 5.636848187149008,
            "unit": "us/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"AS_WRITTEN\",\"variant\":\"critter-runtime\"} )",
            "value": 602.6569281124526,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"NO_DISCRIMINATOR\",\"variant\":\"critter-runtime\"} )",
            "value": 913.8170621298501,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.DocumentShapesBenchmark.decode ( {\"shape\":\"SCHEMA_DRIFT\",\"variant\":\"critter-runtime\"} )",
            "value": 3123.3597457218016,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 1603.7183973545957,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"DOCUMENT\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 7549.453514750904,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"SIMPLE\",\"variant\":\"critter-runtime\"} )",
            "value": 656.5205241989681,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          },
          {
            "name": "dev.morphia.benchmarks.ListenerBenchmark.decode ( {\"listener\":\"ENTITY\",\"model\":\"NESTED\",\"variant\":\"critter-runtime\"} )",
            "value": 1879.6776653235722,
            "unit": "ns/op",
            "extra": "iterations: 3\nforks: 5\nthreads: 1"
          }
        ]
      }
    ]
  }
}