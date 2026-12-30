#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export PATH="${JAVA_HOME:?Set JAVA_HOME to JDK 25}/bin:$PATH"
version=$(java -version 2>&1)
echo "$version"
if ! grep -Eq 'version "25[."]' <<<"$version" || ! grep -Eq 'HotSpot|OpenJDK .*Server VM' <<<"$version" ||
    ! java -XX:AOTMode=off -version >/dev/null 2>&1; then
    echo "JDK 25 HotSpot required" >&2
    exit 1
fi

build() {
    ../../mvnw -f pom.xml "$@" clean package dependency:copy-dependencies -DincludeScope=runtime
}
build
build -Pgenerated
# Woven classes must precede the original entity.
jar --create --file target/generated/models.jar -C target/generated/generated-classes/critter .

python3 - <<'PY'
from pathlib import Path
from statistics import median
from subprocess import run, STDOUT
from time import perf_counter_ns
import os
import re

samples = int(os.environ.get("SAMPLES", "5"))
if samples < 1:
    raise SystemExit("SAMPLES must be positive")

for tier in ("reflection", "runtime", "generated"):
    build = Path("target", "generated" if tier == "generated" else "plain")
    work = build / tier
    work.mkdir()
    jars = [build / "app.jar", *sorted((build / "dependency").glob("*.jar"))]
    if tier == "generated":
        jars.insert(0, build / "models.jar")
    cp = os.pathsep.join(str(j.resolve()) for j in jars)
    app = ["-cp", cp, "dev.morphia.examples.leyden.LeydenApp", tier]
    off = ["-XX:AOTMode=off"]
    replay = ["-XX:AOTCache=app.aot", "-XX:AOTMode=on"]
    diagnostic = ["-Xlog:aot,class+load=info"]

    def launch(name, flags):
        log = work / (name + ".log")
        with log.open("w") as output:
            start = perf_counter_ns()
            result = run(["java", *flags, *app], cwd=work, stdout=output, stderr=STDOUT)
            elapsed = perf_counter_ns() - start
        lines = log.read_text()
        match = re.search(r"^mapping_ns=(\d+)$", lines, re.M)
        if result.returncode or not match:
            raise SystemExit(f"{tier} {name} failed, see {log}\n{lines[-1200:]}")
        return elapsed / 1e6, int(match[1]) / 1e6

    launch("baseline", off + diagnostic)
    if tier == "reflection":
        cache = work / "app.aot"
        cache.write_bytes(b"invalid cache")
        with (work / "invalid.log").open("w") as output:
            invalid = run(["java", *replay, *app], cwd=work, stdout=output, stderr=STDOUT)
        errors = (work / "invalid.log").read_text()
        if invalid.returncode == 0 or "Unable to use AOT cache" not in errors or "mapping_ns=" in errors:
            raise SystemExit(f"Expected strict cache rejection, see {work}/invalid.log")
        cache.unlink()
    launch("train", ["-XX:AOTCacheOutput=app.aot", *diagnostic])
    launch("replay", replay + diagnostic)
    for phase in ("train", "replay"):
        for line in (work / (phase + ".log")).read_text().splitlines():
            if "BookEntityModel source:" in line or line.startswith("tier="):
                print(tier, phase, line)
            elif "[warning" in line or "Skipping" in line:
                print(tier, phase, "warning/exclusion", line)

    with (work / "times.csv").open("w") as output:
        print("mode,process_ms,mapping_ms", file=output)
        for mode, flags in (("off", off), ("on", replay)):
            times = []
            for i in range(samples):
                pair = launch(f"{mode}-{i}", flags)
                times.append(pair)
                print(mode, *pair, sep=",", file=output)
            process, mapping = map(median, zip(*times))
            print(f"{tier} {mode} median process={process:.2f} ms mapping={mapping:.2f} ms")
PY
