# Morphia on the JDK 25 AOT cache

From the repository root with Java 17, install the local snapshots. Then select a
HotSpot JDK 25 and run the standalone experiment with Bash and Python 3.

```sh
./mvnw install -pl :morphia-critter -am -DskipTests -Ddeploy.skip=true -Dinvoker.skip=true
JAVA_HOME=/path/to/jdk-25 bash examples/leyden/verify.sh
```

The default build supplies reflection and runtime Critter. The generated profile
puts woven classes and models first on the classpath. Each launch checks the
codec's model and round-trips the same book in memory. No database is required.

Each tier gets a fresh cache, diagnostic logs and times.csv under target.
SAMPLES defaults to five per mode. Process time includes JVM startup through exit,
including driver setup and shutdown. Mapping time covers mapper construction
and mapping Book. Timings are descriptive and have no pass threshold.

The harness runs a diagnostic baseline with `-XX:AOTMode=off`, trains with
`-XX:AOTCacheOutput=app.aot`, then replays with `-XX:AOTCache=app.aot -XX:AOTMode=on`.
Before training reflection it checks that the same strict replay rejects an
invalid file. Inspect `target/plain/reflection/invalid.log` for that failure.
The timed launches use fresh JVMs without diagnostic logging. To inspect model
sources and individual exclusions after a run, from this directory use

```sh
grep -E 'tier=|Book.*source:' target/*/*/replay.log
grep -E 'warning|Skipping' target/*/*/train.log
```

## Observed run

Homebrew OpenJDK 25.0.5.1, OpenJDK 64-Bit Server VM, macOS 27.2 arm64.
All three caches replayed successfully. The invalid cache stopped the VM
before mapping with `Unable to use AOT cache`.

| Mapper | Process off (ms) | Process cached (ms) | Mapping off (ms) | Mapping cached (ms) |
| --- | ---: | ---: | ---: | ---: |
| Reflection | 825.03 | 301.76 | 186.19 | 60.84 |
| Runtime Critter | 865.40 | 350.63 | 416.66 | 122.77 |
| Build-time Critter | 632.34 | 212.28 | 180.36 | 53.95 |

These are medians of five launches per cell on a machine also running the
repository tests. They describe this workload only.

Reflection used the ordinary entity model. Both Critter replays logged
`BookEntityModel source: shared objects file`. Runtime Critter used its own
class loader and initially logged `source: __JVM_DefineClass__` during training.
Its hidden field accessors and instantiator still appeared with the book class
as their source on replay. Sharing the model does not imply that runtime
generation was eliminated. The build-time model used the application loader.

Training reported skipped JDK proxies and JFR classes, and verification
warnings for the driver's Zstd and Snappy compressors. No warning named the
book model. Individual exclusions did not prevent strict replay.
