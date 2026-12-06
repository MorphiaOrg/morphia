# Driver-style options for find and aggregate

Status: **spiked** (#3284). The decisions below are implemented on this branch to see how the API reads; the migration
work (rewrite recipes, migration guides) waits until the API is final.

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
The driver keeps them on `MongoCollection` (`withReadPreference` and so on), not on the iterable. They're setters too (decision 1).

## Decisions

1. **Routing options are setters on `Query` and `Aggregation`** (the first of the three options discussed: setters, an entry-point argument with a datastore
   view, or a routing-only options type):
   `collection`, `readPreference` and `readConcern` on `Query`; `collection`, `database`, `readPreference`,
   `readConcern` and `writeConcern` on `Aggregation`. `collection` on a query still governs its writes and counts, as
   `FindOptions.collection` did. `Aggregation.database` is only allowed on `aggregateDatabase`, and
   `Aggregation.collection` only on a collection aggregation.
2. **Cursor options only affect the find** (`iterator`, `stream`, `toList`, `first`, `explain`). Count, delete,
   update, modify and findAndDelete ignore them, as they ignored `FindOptions`. `explain()` now applies them.
3. **Setters mutate** and return `this`. `first()` still runs with `limit(1)` on a copy.
4. **Setters throw after `$out` or `$merge`**, since adding either stage runs the aggregation.
5. **The forwarding bugs are fixed**: aggregation `timeoutMode` is sent, aggregation `hint(String)` names an index
   (`hintString`), and `first()` keeps `let` and `timeoutMode`.

What the decisions above left alone: the per-operation options types (`CountOptions`, `UpdateOptions`, ...) stay as
the arguments they are, like the driver's.

## What the spike found

- **The collection has to resolve late.** `find(Document.class).collection("x")` failed at `find`, because the query
  looked up `Document`'s collection when it was created. `Query` and `Aggregation` now resolve their collection on
  first use, so an unmapped type can name one afterwards. `aggregate(Document.class).collection("x")` replaces
  `aggregate(aggregationOptions().collection("x"))`; a missing collection fails when the aggregation runs, not when
  it's created.
- **`Projection` became `Projection<T>`**, its methods returning `Query<T>`, so `query.projection().include("a")`
  keeps chaining. A lambda that builds a query, such as the operator tests' `testQuery(q -> q.filter(...)
  .projection().exclude("_id"))`, now carries its projection itself; the test harness's `FindOptions` overload went
  away.
- **`FindOptions` and `AggregationOptions` are still there, as internal state holders** (`@MorphiaInternal`), so the
  query and aggregation keep their apply logic. Whether to fold them into the implementations or rename them is an
  implementation choice, not API.
- **`Datastore` lost six overloads**: `find(Class, FindOptions)`, `find(Class, Document, FindOptions)`,
  `aggregate(AggregationOptions)`, `aggregate(Class, AggregationOptions)`,
  `aggregate(Class, Class, AggregationOptions)` and `aggregateDatabase(Class, AggregationOptions)`.
  `aggregateDatabase(Class)` is new.
- **Names**: `Query` has both `hint(String)` (as `FindOptions` did) and the driver's `hintString(String)`;
  `Aggregation.hint(String)` names an index, and it has no `hintString`. `AggregationOptions.maxTimeMS(long)` isn't
  carried over; `maxTime(long, TimeUnit)` covers it. `Query` gained `toList()`.
- **Still awkward**: a `Document` query with filters needs `disableValidation()`, as before. Whether
  `aggregate(Document.class).collection("x")` wants a shorter spelling such as `aggregate("x")` is open.
- **Converting this repo's tests** was mostly mechanical: about 40 files moved an inline options chain from the
  argument onto the call. A handful built options in a variable and reused it, and were rewritten by hand, which is
  the case the rewrite recipe can't do.

## Migration

This removes 2.x-reachable API (`FindOptions`, `AggregationOptions`, the overloads taking them, and `Projection`'s
return types), so all three migration paths need to cover it. None of this is done yet: it waits until the API is
final, and until then the existing recipes still rewrite 2.x code to the options overloads this branch removes.

- **Rewrite recipe.** Cursor options built inline are mechanical:
  `find(X.class, new FindOptions().limit(1).sort(...))` becomes `find(X.class).limit(1).sort(...)`, and the same for
  `aggregate(..., aggregationOptions()...)`, with `maxTimeMS(n)` becoming `maxTime(n, MILLISECONDS)`. Routing options
  move the same way, since they're setters too. The existing recipes that move 2.x
  `query.iterator(options)` and `aggregation.execute(type, options)` onto `Datastore` would produce the fluent form
  directly. Options held in a variable, field or parameter aren't mechanical and get a manual step.
- **Migration guide** (`migrating.md`): the manual step for options built away from the call, the routing changes,
  decision 2, and the forwarding fixes in decision 5.
- **Agent migration guide** (`migrating-with-agents.md`): catalog entries for both types and `Projection` (how to find
  the constructors and `aggregationOptions()`, before/after in Java and Kotlin, mechanical when inline and cursor-only).

## Not in scope

- Changing what an option does, beyond decision 5's fixes and `explain()`.
- `explain` for aggregations.
