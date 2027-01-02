# morphia-rewrite

[OpenRewrite](https://docs.openrewrite.org/) recipes that upgrade a project from Morphia 2.x to 3.0. The top-level recipe is
`dev.morphia.UpgradeToMorphia30`. To run it on your project, see
[Running the upgrade recipe](https://morphia.dev/morphia/3.0/migrating/#running-the-upgrade-recipe) in the 3.0 migration guide.
That guide also covers what the recipe doesn't change.

## Layout

- `src/main/resources/META-INF/rewrite/rewrite.yml`: `UpgradeToMorphia30` itself, the list of every step the upgrade
  runs. It configures OpenRewrite's own recipes (type and method renames, for example) and calls the Java recipes below.
- `src/main/java/dev/morphia/rewrite/recipes/`: the Java recipes, one package per area (`datastore`, `query`, `pipeline`,
  `mapping`, ...).
- `src/test/java/dev/morphia/rewrite/recipes/test/`: the recipe tests, which run the recipes on Java and Kotlin sources.
  The recipes resolve 2.x types against the newest pre-3.0 `morphia-core` jar in the local Maven repository, and the
  build downloads `morphia-core:${morphia.prior.version}` there for the tests.
- `src/it/upgrade-recipe`: an invoker test that runs the packaged `UpgradeToMorphia30` on a small 2.5 project.
- `bin/api-drift`: lists the public API changes since the last release, to check that the recipes and the migration guides
  cover them. See `api-drift/README.md`.

## Building

```shell
./mvnw install -pl :morphia-rewrite -am -DskipTests -Ddeploy.skip=true   # build it and what it depends on
./mvnw verify -pl :morphia-rewrite -Ddeploy.skip=true                    # unit tests, then the invoker test
```

`-DskipTests` skips the invoker test too. On JDK 26 and later both are skipped, because OpenRewrite can't parse on those JDKs yet
(openrewrite/rewrite#7554): run the tests on an LTS JDK.
