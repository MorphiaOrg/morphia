# Testing MongoDB Search and Vector Search with Atlas Local

Status: spike on branch `atlas-local-spike`.

## Goal

Run Morphia tests that need `$search`, `$searchMeta`, `$vectorSearch` and the search index commands against a local,
disposable deployment, with no Atlas account, and without slowing the regular suite.

## Setup

- Image: `mongodb/mongodb-atlas-local:<tag>`. It runs mongod and mongot (MongoDB Search) as a single-node replica set.
  Started with Testcontainers' `org.testcontainers.mongodb.MongoDBAtlasLocalContainer` (in the
  `org.testcontainers:mongodb` 1.21.4 artifact we already depend on).
- `core/src/test/java/dev/morphia/test/atlas/`
  - `AtlasLocalExtension`: one container per test JVM, kept separate from `MongoExtension` so the regular suite never
    pulls the image (about 1.4GB). It sets `MONGOT_LOG_FILE=/dev/stdout`, because otherwise the 8.x images don't log
    mongot, and writes the container's output to `core/target/atlas-local-<tag>.log`, and runs a
    readiness probe (see below) before any test starts.
  - `AtlasSearchTestBase`: tagged `atlas-search`. Builds its own `MorphiaDatastore` (honours `-Dmorphia.mapper`) and
    provides helpers: `searchIndex`, `vectorIndex`, `createSearchIndexes` (waits until every index is queryable) and
    `awaitResults` (polls until the results match, retrying transient mongot errors, because mongot follows writes
    asynchronously). `createSearchIndexes` waits until every requested index name is listed and queryable.
  - `TestAtlasLocalSearch` and `models/Movie`: the end-to-end spike tests (text search, eventual visibility of new
    writes via `$searchMeta`, and vector search on a `@Property`-renamed field).
- `core/pom.xml`: surefire excludes the `atlas-search` tag by default. `-Patlas-search` runs only those tests. The tag
  filter applies on top of `-Dtest`, so running a single search test also needs `-Patlas-search`. The POM drives
  `groups`/`excludedGroups` from its own properties, so `-Dgroups`/`-DexcludedGroups` on the command line are ignored:
  use `-Dsurefire.groups=...` / `-Dsurefire.excludedGroups=...` instead.

### Running the tests

    ./mvnw test -pl :morphia-core -Patlas-search -Dmorphia.mapper=critter -Ddeploy.skip=true
    ./mvnw test -pl :morphia-core -Patlas-search -Dmorphia.mapper=reflection -Ddeploy.skip=true

`-Datlas.local` selects the deployment:
- an image tag (default `8.0`; e.g. `8.3.17`, `9.0.8`);
- a `mongodb://` or `mongodb+srv://` connection string to an existing deployment (an `atlas deployments setup --type
  local` deployment, or a real Atlas cluster);
- `local`, short for `mongodb://localhost:27017/?directConnection=true`.

## Findings from the spike

Measured on 2026-11-30 on one workstation (Linux 7.0 kernel); the timing and memory figures are not reproducible
from the repo.

- Tags published: 7.0, 8.0, 8.3, 9.0 and `latest`/`preview`. **There is no 8.2**, so this suite can't track
  `MongoExtension`'s 8.2 default. Every tag was republished on 2026-11-24, so even patch tags are mutable. Only the
  timestamped tags (`8.0.38-20261124T121746Z`) are fixed.
- The 8.0.34 and 8.3 images start on kernel 7.0, unlike the `mongo:` images affected by SERVER-121912.
- Startup to healthy takes about 30s. After that, indexes become queryable in 1–3s and new writes show up in search
  results in 0.5–1s. Each container uses 0.7–1GB RAM.
- Score ties are ordered differently on 8.0 than on 8.3/9.0. Assert on result contents, not order, unless scores
  clearly differ.
- **Healthy is not search-ready.** The image's runner starts mongod three times while it configures the deployment.
  Search commands fail with `UnknownError` for 0.5–2s after the healthcheck first passes (6 of 8 probes). On 9.0 under
  load, the final restart sometimes landed after tests had started: about 3 failures in 20 runs, with `CallbackCanceled:
  gRPC stream establishment was cancelled`. The readiness probe (insert, create a search index, wait for a `$search`
  hit, drop, using a uniquely named database) reduces this rather than ruling it out: 10 of 10 runs on 9.0.8 then
  passed, with the probe taking about 2s. If a probe ever completes before a late restart, the error can come back;
  `awaitResults` retries transient errors, but index creation does not. The container log in `target/` will show it.

## Open decisions for review

1. Default tag: `8.0` (the Atlas default line) vs pinning a timestamped tag for reproducibility, with Renovate or
   Dependabot bumping it.
2. CI: `.github/workflows/atlas-search.yml` runs the tag with both mappers on the 8.0 and 8.3 images, from
   `pull-request.yml` and `build.yml`. 8.3 is there for tests that need a newer server than the default:
   `TestAtlasRankFusion` skips itself below 8.1 (`AtlasSearchTestBase.checkMinServerVersion`). Worth adding a 9.0 leg
   too?
3. Should `AtlasSearchTestBase` share more with `TestBase` (the mapper template cache, the `ZonedDateTime` codec)?
   It's kept separate today because `TestBase` is wired to `MongoExtension`'s static client.
4. Search stages are in flight as separate PRs: #4719 `$vectorSearch`, #4724 `$listSearchIndexes`, #4715
   `$rankFusion` and #4718 `$scoreFusion`. #4719 and #4724 can only check encoding today. #4719 skips execution when the
   server rejects the stage, and when it does run, it only checks that the server accepted it (no index, so no
   results); #4724 never runs the stage (`SearchNotEnabled`). Once this setup lands, their execution tests can move
   to `AtlasSearchTestBase` and run for real. The spike tests here use raw `Document` pipelines through
   `getCollection(...)` and should switch to those builders when they merge. `$search`/`$searchMeta` have no builder
   or open PR yet.
5. Docs: none needed until a user-facing search API ships.
6. Test classes run concurrently (`junit-platform.properties`) against one shared mongot. Each class uses its own
   database, but as the suite grows, concurrent index builds may need a longer `INDEX_TIMEOUT` or a lower
   concurrency for this tag.

## Maintenance notes

- If search tests flake, read `core/target/atlas-local-<tag>.log` first. mongot logs JSON lines with `"svc":"MONGOT"`.
- When bumping the testcontainers version, check that `MongoDBAtlasLocalContainer`'s wait strategy is still
  `runner healthcheck`. If upstream adds a search-ready wait, the probe can go.
