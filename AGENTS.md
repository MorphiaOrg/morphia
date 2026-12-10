# Morphia Agent Guide

Instructions for every coding agent working in this repo.

## graphify

This project has a knowledge graph at graphify-out/ with god nodes, community structure, and cross-file relationships.

graphify is optional: graphify-out/ is gitignored and only exists where a contributor has installed
[graphify](https://github.com/Graphify-Labs/graphify) and built the graph. If the `graphify` CLI or graphify-out/graph.json
is missing, skip this section and navigate the code with the usual tools.

When the user types `/graphify`, use the installed graphify skill or instructions before doing anything else.

Rules:
- When graphify-out/graph.json exists, run `graphify query "<question>"` before your first grep, search or source-file read for a codebase question, and put this rule in every subagent prompt that explores code. Read raw files only for lines the graph or an earlier read already located. Use `graphify path "<A>" "<B>"` for relationships and `graphify explain "<concept>"` for focused concepts. These return a scoped subgraph, usually much smaller than GRAPH_REPORT.md or raw grep output.
- Dirty graphify-out/ files are expected after hooks or incremental updates; dirty graph files are not a reason to skip graphify. Only skip graphify if the task is about stale or incorrect graph output, or the user explicitly says not to use it.
- If graphify-out/wiki/index.md exists, use it for broad navigation instead of raw source browsing.
- Read graphify-out/GRAPH_REPORT.md only for broad architecture review or when query/path/explain do not surface enough context.
- After modifying code, run `graphify update .` to keep the graph current (AST-only, no API cost).
- A committed graphify-out/graph.json is rewritten whole on every build, so a large diff to it in a pull request is expected. Do not flag it as churn or suggest skipping the graph rebuild or its hooks.

## Code quality
- After making changes, run `./mvnw spotless:apply` to ensure code formatting is consistent.

## Scripts
- Scripts live only in a `bin/` folder: the `bin/` of the module they serve (e.g. `audits/bin/`), or
  the repository root's `bin/` for repo-wide scripts. Never add a script anywhere else; a Makefile
  or workflow calls it there.

## Build Commands
- Build with deps: `./mvnw install -pl :morphia-core -am -DskipTests`
- Skip dokka: `-Ddeploy.skip=true`
- Skip invoker tests: `-Dinvoker.skip=true`
- Typical build: `./mvnw install -pl :morphia-core -DskipTests -Ddeploy.skip=true`
- Run specific test: `./mvnw test -pl :morphia-core -Dtest="ClassName#method" -Ddeploy.skip=true`
- Run with critter mapper: `-Dmorphia.mapper=critter` (e.g., `./mvnw test -pl :morphia-core -Dmorphia.mapper=critter -Ddeploy.skip=true`)
- Don't use `-am` with `-Dtest=` — it applies the test filter to all modules causing failures
- When running tests to verify a fix, be sure to run it once with mapper=reflection and once with mapper=critter to
  ensure both work correctly.
  - run the critter mapper first as it's more likely to have issues and you want to catch those early
  - the audits module's own tests don't use a mapper: run them once (`make -C audits test`). Core's operator
    scenario tests (`make -C audits core-test`, weekly discovery) also run once, under the default mapper: they
    run against plain `Document` collections, and `build.yml`'s mapper matrix covers mapper parity

## Operator Scenarios
- Wherever possible, an operator test runs its operation against the server, even when the results can't be checked
  reliably (randomness such as `$rand` or `$sample`, or time such as `$$NOW` or `$currentDate`). Such a scenario sets
  `comparison.acceptOnly` with its behavior and published skips, so the server must still accept Morphia's command.
  A scenario that skips behavior only for its unloaded sample dataset still sends the command, to an empty
  collection. Any other behavior skip without `acceptOnly` makes the runner send nothing, so use one only when the
  server can't run the command at all (Atlas Search, Queryable Encryption), and say why. When only the docs' printed
  output can't be reproduced, skip `published` alone and keep the behavior check.

## Critter Code Generator
- The `critter` plugin generates models at build time (AOT); runtime generation with the Class-File API
  (`java.lang.classfile` via the `jdk-classfile-backport` library, package `io.smallrye.classfile`) is the fallback
- Build order for the critter plugin: `morphia-core` → `morphia-critter`
- `morphia.mapper` config: `reflection` (default) or `critter` — selects `ReflectiveMapper` vs `CritterMapper`
- Critter exists to reduce/eliminate reflection as much as possible — including mapping-time discovery, not only
  property get/set — and may become the default mapper. Fix critter/reflection divergence inside the generators
  (shared rules + parity tests); never fold critter back onto reflective discovery. Prefer designs that move work to
  generated code.
- A PR that changes what critter generates includes, in its description, a Java source rendering of the generated
  class(es) for a representative entity (before and after when changing existing output). Reviewers read that source
  rather than the Class-File API code that emits it. Keep it in sync when the generator changes during review.

## Code Reviews
- When reviewing code, summarize all concerns and recommended changes in a file so they don't get lost.

## Documentation
- When implementing a new feature or fixing a bug, consult the docs in `~/dev/morphia.dev/morphia-docs` (repo
  `MorphiaOrg/morphia-docs`) for any updates the change needs there. Doc changes go there, not in this repo's `docs/`.
  - Until the 3.0 release, doc edits go on the `docs-redesign` branch; 3.0 content lives under `content/morphia/3.0/`
- Anything annotated `@MorphiaInternal` (a type such as `MorphiaDatastore`, or a method or field), and every member of
  such a type, is implementation detail: never mention it in public docs (morphia-docs pages, examples, migration
  notes, javadoc on public API) or in public API proposals. Point users at the public type instead (`Datastore`, not
  `MorphiaDatastore`). A design for public API describes it in public terms too: the behavior it builds on
  (`Query.update`, `Datastore.insert(List)`), not internal classes, helpers or method names, which don't help a
  reader judge the API and go stale as the implementation changes. Only an issue or design about the internals
  themselves names them.
- `MorphiaOrg/morphia-docs` has no milestones: its PRs and issues are exempt from the global milestone rule.
- When filing PRs, if a docs PR is needed, make sure the code PR and the docs PR each reference the other so the docs
  stay in sync

## Public API Changes
- A change that removes, renames, moves, internalizes, or changes the signature or behavior of public API that 2.x
  users can reach isn't done until all three migration paths cover it:
  - **Rewrite recipes** (`rewrite/`, recipe `dev.morphia.UpgradeToMorphia30`): if the change is mechanical, add or
    update a recipe and its test, and make sure no existing recipe now rewrites to something that's gone or changed.
    `rewrite/bin/api-drift` lists the drift against the last release.
  - **Migration guide** (`content/morphia/3.0/migrating.md` in morphia-docs): document the manual step, or the
    behavior to check, for whatever the recipe doesn't handle.
  - **Agent migration guide** (`content/morphia/3.0/migrating-with-agents.md` in morphia-docs, #4460): update its
    change catalog (how to find the usage, before/after in Java and Kotlin, mechanical or judgment, which recipe
    covers it) and, for a behavior change, its list of things to verify.

## Git Operations
- Never commit or push code without an explicit request from the user.
- Once a task's PR has merged, clean up: remove its worktree, delete the local branch, and delete the remote branch if
  it wasn't auto-deleted. Check first that the worktree has no uncommitted or unpushed work worth keeping.

## Porting Fixes Across Release Lines
- A fix on an older line isn't done until the newer lines are checked: for a fix on 2.4.x or 2.5.x, check every newer
  branch (including master) and port it where the bug still exists.
- 2.4.x and 2.5.x are treated as identical except for the driver-related changes 2.5 needed for the newer driver: any
  fix to one must be checked against the other, in both directions.

## Pull Requests
- Prefer small PRs: when a task bundles several independent changes, give each its own PR.
- Before pushing, run local multi-agent review rounds in the worktree until clean (see the global review-round
  instructions).
- PR bodies describe each problem being solved (what was wrong, with a concrete case), not just a terse restatement of
  the task. Flag significant implementation decisions in the PR description for the user's review.
- For a series of PRs, don't start the next one until the user has reviewed and approved the current one.
- Every PR description, and every comment you post on a PR, issue or review thread, ends with an attribution line
  naming the agent that wrote it (e.g. `Generated with [Claude Code](https://claude.com/claude-code)`), so readers can
  tell agent-written text from the maintainer's own. Commit messages stay unattributed.
