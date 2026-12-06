# Driver-style options for find and aggregate

Status: **proposed, for discussion** (#3284)

## Problem

Morphia sets query and aggregation options through two of its own types, `FindOptions` and `AggregationOptions`,
passed to `Datastore` when the query or aggregation is created:

```java
List<Hotel> hotels = datastore.find(Hotel.class, new FindOptions()
                .sort(descending("stars"))
                .limit(10)
                .projection().include("name", "stars"))
        .filter(eq("city", "Paris"))
        .iterator()
        .toList();

List<Document> stats = datastore.aggregate(Hotel.class, Document.class, aggregationOptions()
                .allowDiskUse(true)
                .maxTime(5, SECONDS))
        .pipeline(group(id("$city")).field("count", sum(1)))
        .toList();
```

The driver sets the same things on the iterable, and in 3.0 `Query` and `Aggregation` are both `Iterable`, so they
already sit where the driver's `FindIterable` and `AggregateIterable` do:

```java
collection.find(eq("city", "Paris"))
        .sort(descending("stars"))
        .limit(10)
        .projection(include("name", "stars"));
```

What the options types cost:

- **Reading order.** The fluent form puts options before the filter, the reverse of how a query reads and of how the
  driver writes it. (A caller can keep a reference to the `FindOptions` and change it later, but that isn't fluent.)
- **Surface.** Six of `Datastore`'s ten `find`/`aggregate`/`aggregateDatabase` overloads exist to take an options
  object, and `FindOptions` and `AggregationOptions` are two public types (about 35 and 20 setters) that mostly copy the
  driver's names.
- **Two places to look.** Filtering is on `Query`; everything else about the same query is on another object.

## Proposal

Move the options onto `Query` and `Aggregation` as fluent setters with the driver's names, drop the options overloads
from `Datastore`, and give `Query` the `toList()` that `Aggregation` already has:

```java
List<Hotel> hotels = datastore.find(Hotel.class)
        .filter(eq("city", "Paris"))
        .sort(descending("stars"))
        .limit(10)
        .projection().include("name", "stars")
        .toList();

List<Document> stats = datastore.aggregate(Hotel.class, Document.class)
        .allowDiskUse(true)
        .maxTime(5, SECONDS)
        .pipeline(group(id("$city")).field("count", sum(1)))
        .toList();
```

### Cursor options

These are on `FindIterable`/`AggregateIterable` in the driver (except `logQuery`, which is Morphia's own) and become
setters on `Query` and `Aggregation`, keeping today's signatures:

| `Query` | `Aggregation` |
|---|---|
| `sort(Sort...)`, `sort(Document)`, `sort(Meta)`, `sort(Meta, Sort...)`, `projection()`, `limit`, `skip` | |
| `batchSize`, `collation`, `comment`, `hint`, `let`, `maxTime`, `maxAwaitTime`, `timeoutMode`, `allowDiskUse` | the same nine |
| `hintString`, `max`, `min`, `noCursorTimeout`, `partial`, `cursorType`, `returnKey`, `showRecordId`, `logQuery` | `bypassDocumentValidation` |

`AggregationOptions.maxTimeMS(long)` duplicates `maxTime(long, TimeUnit)` and isn't carried over. `FindOptions.oplogReplay`
is gone from the driver (Morphia's stub only throws) and isn't either.

`projection()` keeps today's builder, but its methods (`include`, `exclude`, `knownFields`, `project`) return
`FindOptions` today. They'd return the owning `Query`, so `Projection` changes too and needs the same migration
coverage. The `sort(Meta...)` overloads keep adding the metadata projection.

### Routing options

`collection`, `database`, `readPreference`, `readConcern` and `writeConcern` decide which collection or server answers.
The driver keeps them on `MongoCollection` (`withReadPreference` and so on), not on the iterable. Where they go is
question 1.

## Questions to settle

### 1. Where do the routing options go?

Today `FindOptions.collection` picks the query's base collection when the query is built, and `count`, `delete`,
`update`, `modify` and `findAndDelete` all run against it unless their own options name another. The read preference
and read concern only reach the find and `explain()`. `AggregationOptions` picks the collection or database at construction, and
rejects `database` on a collection aggregation and `collection` on a database one.

- **(a) Setters on `Query` and `Aggregation` too.** One place for everything, and the simplest migration (each
  `FindOptions` call maps to a `Query` call of the same name). Costs: the query's base collection (the one writes and
  `count` use) is bound at construction today, so `.collection(...)` after `.filter(...)` means resolving it at
  execution instead (the find and collection aggregations already reread it then), and
  `query.readPreference(secondary()).delete()` reads as if it means something, and it wouldn't.
- **(b) Entry-point arguments and a datastore view**: `find(Class, String collection)`,
  `aggregate(String collection, Class<T> target)`, `aggregateDatabase(String database, Class<T> target)`, and
  `datastore.withReadPreference(secondary()).find(Hotel.class)` mirroring `MongoCollection.withReadPreference`. Closest
  to the driver, and the view would serve `insert`, `save` and the rest too. More new API, and a harder migration.
- **(c) A slimmed-down routing-only options type** at the entry point. Fewest surprises, but keeps a second type, the
  thing this issue set out to remove.

Leaning toward **(b)** for the collection and database (they're properties of the query, not the cursor, and the
current construction-time binding stays) and toward the datastore view for read preference, read concern and write
concern. Whatever the choice, it has to cover what the options overloads reach today: an unmapped collection with a
chosen result type, and another database for database-level aggregation.

### 2. What do find-only options mean on a query that writes?

`Query` is also the entry point for `count`, `delete`, `update`, `modify` and `findAndDelete`, which the driver's
`FindIterable` isn't. Once `limit` and `sort` are on `Query`, `datastore.find(Hotel.class).limit(1).delete()` compiles.

- **(a) Cursor options only affect the find** (`iterator`, `stream`, `toList`, `first`), as today, where those methods
  take only the base collection from `FindOptions`. Simple, but silent.
- **(b) Throw** when a write or count runs with a cursor-only option set.
- **(c) Apply the ones with a meaning**: `limit`/`skip`/`hint`/`collation` to `count` (the driver's `CountOptions` has
  them), `sort` to `modify` and `findAndDelete` (whose own options take a sort today). More useful, more rules,
  and a precedence rule against the per-operation options.

Leaning toward **(a)** for 3.0, documented on each setter, with (c) as a follow-up where it's clearly wanted.

`explain()` is a related case: today it applies only the collection and read settings from `FindOptions`, so the sort, limit, projection and hint
aren't in the explained plan. With the options on the query, explaining them is the expected behavior. Proposed: fix it.

### 3. Mutate or copy?

The driver's setters mutate the iterable and return `this`, and `Query.filter` already does. Proposed: mutate.
`first()` keeps running with `limit(1)` on a copy, so it doesn't change the query it's called on.

### 4. Setters after `$out` or `$merge`?

Adding a `$out` or `$merge` stage runs the aggregation inside `pipeline(...)`, so
`pipeline(..., out(...)).allowDiskUse(true)` would set an option after it ran. Proposed: setters throw once the
aggregation has run, as `pipeline` already does for stages after a terminal one. The alternative, running `$out`/`$merge`
on a separate terminal call, is a bigger change and could be its own issue.

### 5. Fix the forwarding bugs on the way, or carry them over?

Moving the setters turned up three places where an option isn't sent as set:

- `AggregationOptions.timeoutMode` is stored but never applied to the aggregation.
- `AggregationOptions.hint(String)` sends the document `{hint: <name>}` instead of an index-name hint.
- `first()` copies the `FindOptions` without `let` or `timeoutMode`, so it drops them.

Proposed: fix them as part of the move, each with a test, and list them in the PR as behavior changes.

### 6. Remove `FindOptions` and `AggregationOptions`, or keep them?

Removing them is the point of the issue, and 3.0 is the release that can. The alternative is keeping the options
overloads, deprecated, for one release, which helps code that builds options in one place and reuses them. Proposed:
remove, with the migration below.

### 7. Do the per-operation options types stay?

`CountOptions`, `DeleteOptions`, `UpdateOptions`, `ModifyOptions`, `FindAndDeleteOptions` and the rest stay. They mirror
the options arguments the driver itself takes on `countDocuments`, `deleteMany` and so on, so they're already
driver-style.

## Migration

This removes 2.x-reachable API (`FindOptions`, `AggregationOptions`, the overloads taking them, and `Projection`'s
return types), so all three migration paths need to cover it:

- **Rewrite recipe.** Cursor options built inline are mechanical:
  `find(X.class, new FindOptions().limit(1).sort(...))` becomes `find(X.class).limit(1).sort(...)`, and the same for
  `aggregate(..., aggregationOptions()...)`, with `maxTimeMS(n)` becoming `maxTime(n, MILLISECONDS)`. Routing options
  in the chain need their own rewrite, whose shape depends on question 1. The existing recipes that move 2.x
  `query.iterator(options)` and `aggregation.execute(type, options)` onto `Datastore` would produce the fluent form
  directly. Options held in a variable, field or parameter aren't mechanical and get a manual step.
- **Migration guide** (`migrating.md`): the manual step for options built away from the call, the routing changes, the
  answer to question 2, and the forwarding fixes in question 5.
- **Agent migration guide** (`migrating-with-agents.md`): catalog entries for both types and `Projection` (how to find
  the constructors and `aggregationOptions()`, before/after in Java and Kotlin, mechanical when inline and cursor-only).

## Not in scope

- Changing what an option does, beyond question 5's fixes and `explain()`.
- `explain` for aggregations.
