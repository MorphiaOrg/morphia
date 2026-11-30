# API drift from the prior release

Tooling that turns revapi's diff of the public API (the prior release → this checkout) into a migration worklist and draft
migration artifacts, so every removed, moved or internalized element ends up with a recipe, a migration note, or a
recorded reason it needs neither. It tracks the 3.0 migration work (#4459) and can be deleted once 3.0 ships.

## Run it

```sh
rewrite/bin/api-drift                # revapi → enrich → generate
rewrite/bin/api-drift --skip-revapi  # reuse each module's existing target/revapi.json
rewrite/bin/api-drift --coverage     # also score the recipes against generated call sites
rewrite/bin/api-drift --baseline 2.5.2  # compare against a specific release
```

The baseline defaults to the newest release tag (`vX.Y.Z`, without a prerelease suffix) below this checkout's version:
`v2.5.3` while master is `3.0.0-SNAPSHOT`. The script fetches tags first, so a 2.x patch release is picked up as soon as
it's tagged; revapi then needs that release's jars, which are published shortly after the tag.

Run it after installing the modules (`./mvnw install -DskipTests -Ddeploy.skip=true`); `--coverage` runs the
`morphia-rewrite` tests, which need the current `morphia-core` in the local repository. It needs `python3` (stdlib
only) and the baseline's release tag, which it fetches if missing.

Everything it writes goes under `rewrite/target/api-drift/`:

| Output | What it is |
|---|---|
| `reports/revapi-enriched.md` | The worklist: each change sorted into an action bucket (below) |
| `reports/revapi-enriched.json` | The same, for `gen_migration.py` |
| `generated/rewrite-generated.yml` | OpenRewrite YAML for the mechanical renames and type moves. Review it before copying steps into `src/main/resources/META-INF/rewrite/` |
| `generated/recipe-stubs.md` | Rows that need a hand-written Java recipe |
| `generated/agent-directives.md` | Per-type rules for an agent (or person) to follow after the recipes run |
| `generated/notes-missing.md` | Rows whose rule still needs a hand-written note in `notes.json` |
| `generated/coverage.md` | With `--coverage`: which mechanical rows the shipped recipe and the generated YAML actually rewrite |
| `reports/meta.json` | The baseline version the report compares against, which `gen_migration.py` reads |
| `baseline-v<version>/` | `git archive` of the baseline release's sources, used for deprecations and javadoc |

## How it works

1. **revapi** (the `code-audits` profile) writes `target/revapi.json` for `morphia-core`, `morphia-kotlin` and
   `morphia-validation`, comparing them against the baseline release.
2. **`rewrite/bin/revapi_enrich.py`** adds what revapi can't know:
   - whether a "removed" element was really removed or only made `@MorphiaInternal` / `@hidden` (revapi's filter
     drops internal elements, so they look removed);
   - whether a removed type moved (its simple name is public elsewhere in this checkout);
   - the baseline's `@Deprecated` flag and `@deprecated` javadoc, with `{@link}` replacement targets resolved against
     this checkout;
   - whether a shipped recipe mentions the element.

   Each change then lands in a bucket: `recipe:*` (mechanical, a recipe can do it), `doc:*` (needs a migration
   note), `manual:*` (needs a person to decide), `verify:*` (check this checkout by hand) or `no-action`.
3. **`rewrite/bin/gen_migration.py`** turns the enriched JSON into the generated files, folding in `notes.json`.
4. With `--coverage`, `ApiDriftCoverageTest` applies the shipped `UpgradeToMorphia30` recipe and the generated
   YAML to `generated/CallSites.java` (one call per mechanical row, compiled against the baseline), and
   `gen_migration.py coverage` reports which rows each one rewrote. The test is skipped in a normal build.

## Known gaps

- Only Java sources are indexed. Elements declared in Kotlin (`morphia-kotlin`'s `src/main/kotlin`) can't be
  found in this checkout, so a changed Kotlin overload can show up as removed. Check `morphia-kotlin` rows by hand.
- "Moved" pairs types by simple name, so it can pair the wrong type; those land in `manual:same-name-type`.
- A recipe "mention" means a recipe names the element, not that the migration is complete or correct;
  `--coverage` checks the mechanical rows for real.
- `agent-directives.md` is written for the shipped state: its "the recipe handles it" rules assume the
  `rewrite-generated.yml` steps have been copied into `UpgradeToMorphia30`. Until they are, `coverage.md`'s
  "Not rewritten by the existing recipe" list names the rows that claim doesn't hold for yet.
- `--coverage` needs a JDK the rewrite module runs its tests on (it skips them on JDK 26+).

## notes.json

Hand-written guidance, keyed by revapi's `old` signature, or by a type FQN to cover the type and all its members:

```json
{
  "method <T> dev.morphia.query.Query<T> dev.morphia.Datastore::createQuery(java.lang.Class<T>)":
    {"note": "Use `Datastore.find(Class)`.", "recipe": false}
}
```

- `note` replaces the generated text in `agent-directives.md`
- `"skip": true` drops the row
- `"recipe": false` keeps a `recipe:*` row out of the generated YAML (e.g. a rename a Java recipe already does
  better)

When a change removes, moves or internalizes public API, rerun `api-drift` and check that the element has a recipe
mention or a note; if it has neither, add one.
