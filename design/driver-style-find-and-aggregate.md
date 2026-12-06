# Driver-style options for find and aggregate

Status: **spiked** (#3284), twice. Branch `3284-driver-style-options` puts the find options on `Query`. Branch
`3284-query-find` (this one) builds on it and separates the filter from the find, as described in
[Separating the filter from the find](#separating-the-filter-from-the-find). The migration work (rewrite recipes,
migration guides) waits until the API is final.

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

## Separating the filter from the find

Putting the find options on `Query` leaves `Query` with two ways to take options: setters for the find, and an
argument for `update`, `delete`, `modify`, `findAndDelete` and `count`. The driver draws the same line (a lazy
`FindIterable` gets setters, a call that runs at once takes an options argument), but its filter and its find are
separate objects, so the line falls between two types. Moving every operation's options onto `Query` doesn't work:
`sort`, `projection`, `limit`, `skip`, `hint`, `collation`, `comment`, `let` and `maxTime` are also on the
per-operation types and mean something different to each (`query.limit(10).count()` would start counting up to ten,
`query.sort(...).modify(...)` would pick up the find's sort), and `multi`, `upsert` and `returnDocument` belong to one
or two operations.

This branch separates them instead. `Query` is the filter and the operations on it; `query.find()` returns a new
`Find`, the lazy, `Iterable` find that the cursor options configure:

```java
List<Hotel> hotels = datastore.find(Hotel.class)
        .filter(eq("city", "Paris"))
        .find()
        .sort(descending("stars"))
        .limit(10)
        .projection().include("name", "stars")
        .toList();

datastore.find(Hotel.class).filter(eq("city", "Paris")).update(new UpdateOptions().multi(true), set("open", true));
```

- **`Query`** keeps `filter`, `disableValidation`/`enableValidation`, `collection`, `count`, `delete`, `update`,
  `modify`, `findAndDelete`, and gains `find()`. It's no longer `Iterable`.
- **`Find`** has every cursor option (`sort`, `limit`, `skip`, `projection()`, `hint`, `readPreference`, ...) and the
  terminals `iterator`, `toList`, `first`, `stream`, `explain` and `getLoggedQuery`. It's `Iterable`.
- Each `find()` starts a fresh find with default options. `collection` stays on `Query`, since every operation uses it.

What converting this repo showed:

- **Most finds have no options.** About 600 lines in the tests gained a `.find()`. About 410 of them are
  `.find().first()`, `.find().iterator()`, `.find().toList()` or `.find().stream()` with nothing in between, and about 140
  are `datastore.find(X.class).find()`, which reads badly. The extra step buys nothing in the common case.
- **A filter has to come before any option.** `find(X.class).limit(1).filter(...)` doesn't compile any more; the
  filter moves in front of `.find()`.
- **Per-find state moves with it.** `logQuery()` and `getLoggedQuery()` are on the `Find`, so code that kept a `Query`
  and called `query.find().first()` then `query.find().getLoggedQuery()` asks a fresh, unrun find for its log, which
  throws. The tests that did this now keep the `Find` in a variable.
- **Iterating a query needs `.find()`.** `for (User u : datastore.find(User.class))` stops compiling, and so does
  Kotlin's `datastore.find(X::class.java).first()`, since `first()` moved to `Find`. Had `Query` stayed `Iterable`, that
  Kotlin call would instead have silently switched to the standard library's `Iterable.first()`, which throws on an
  empty result where Morphia's returns null.
- **The operator test harness** takes a `Function<Query, Find>`: lambdas that only filter end in `.find()`.
- **Naming.** `datastore.find(X.class)...find()` says "find" twice. Renaming the entry point (`datastore.query(X.class)`)
  would fix that, at the cost of changing the most-used method in the API; `Find` itself is a placeholder name.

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
