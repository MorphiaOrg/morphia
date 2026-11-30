# Bulk writes

Status: **proposed**

Related: [bulk-write-failures-and-retries.md](bulk-write-failures-and-retries.md) (#3360), which settled how a failed
batch insert reports its entities. This design follows its decisions where they apply, and says where a mixed batch
needs a different rule.

## Problem

Morphia can't send a mixed batch of writes in one call. Its batched writes are `insert(List)`, which sends `insertMany`,
and `save(List)`, which sends `insertMany` for new entities and saves the ones with an id or a `@Version` one at a time.
Everything else (`Query.update`, `Query.delete`, `replace(entity)`) is one command per call. An application that needs
to apply, say, a thousand `$pull`s and a few inserts and deletes to one collection either pays a thousand round trips
or drops to the driver's `MongoCollection.bulkWrite`. `getCollection(type).bulkWrite(session, models)` keeps Morphia's
codecs and can take a `MorphiaSession`, but the caller then writes every filter and update by hand: no mapped field
names, no validation against the entity model, no upsert discriminator, no automatic `@Version` increment.

The docs have the same gap from the other side. The `$pull` page's "Remove Items Using bulkWrite()" example runs:

```javascript
db.profilesBulkWrite.bulkWrite( [
   { insertOne: { "document": { _id: 1, votes: [ 3, 5, 6, 7, 7, 8 ] } } },
   { updateOne: { "filter": { _id: 1 }, "update": { $pull: { votes: { $gte: 6 } } } } },
   { updateOne: { "filter": { _id: 1 }, "update": { $pull: { votes: { $lte: 3 } } } } }
] )
```

Morphia has no way to express it, so the operator audit can't test it. It's one of the two remaining
`AFTER_EARLIER_WRITE` examples after #4631 and #4633, and the only `bulkWrite` on an operator page.

## What already exists

| Piece | Where |
|---|---|
| Filter document | `MorphiaQuery.toDocument()`: mapped, validated, with the discriminator |
| Update document | `Operations.toDocument(datastore)`, which also adds `$inc` of the `@Version` field (`Operations.versionUpdate`) |
| Upsert discriminator | added to the *filter* by `MorphiaQuery.update(UpdateOptions, UpdateOperator...)` |
| Pipeline update | the `Stage` encoding in `MorphiaQuery.update(UpdateOptions, Stage...)`, which adds neither the version increment nor the discriminator |
| Entity encoding, generated ids, `@Version` bumps and rollback | `MorphiaDatastore.insert(List)` (`insertBatches`, `VersionBumpInfo`, `resetNotStored`, `abandonBulkWrite`) |
| Replace filter (id, version, shard keys) | `MorphiaDatastore.replace(entity, ReplaceOptions)` |
| Session routing | `MorphiaDatastore.DatastoreOperations`, overridden by `SessionDatastore.TransactionalOperations` |
| Per-entity failures | `MorphiaBulkWriteException`, `BulkWriteFailure`, `internal.BulkWriteFailures` |

## Goals

- One driver `bulkWrite` call for a mixed, ordered or unordered batch of inserts, updates, replaces and deletes on one
  collection. The driver splits that call into commands by operation type and message size: an ordered batch sends
  each run of same-type operations as one command, so the `$pull` example is two commands (an `insert`, then an
  `update` carrying both updates), not three. Fewer round trips, not exactly one, is the promise.
- Each operation sends exactly what its single-operation counterpart sends today, so a query and update that work in
  `Query.update` work unchanged in a batch.
- Failures reported as precisely as the server allows, in terms of the caller's operations.
- Works inside a `MorphiaSession`, under both mappers.

## Non-goals

- Writes across collections in one batch. The driver's client-level `MongoCluster.bulkWrite` (server 8.0+) can do that;
  see "Later".
- Changing `insert(List)`/`save(List)`.
- Replacing by an arbitrary filter. `replace` keeps `replace(entity)`'s id-and-shard-key filter.
- 2.x backport. This is new 3.0 API.

## API

Everything this design adds is marked `@MorphiaExperimental`: `Datastore.bulkWrite`, `BulkWrite`, `BulkWriteOptions`
and the new members of existing types: `BulkWriteFailure.partial()`, and
`MorphiaBulkWriteException.getUnprocessedIndexes()` and `isTransactionAborted()`. How a mixed batch should report failures, group commands and treat versions
is partly guesswork until people use it, so the shape and behavior can change in response to feedback without
counting as a breaking change. The marker comes off once the API has settled, and the docs section calls the API
experimental until then.

```java
public interface Datastore {
    /** A batch of writes on {@code type}'s mapped collection, sent by {@link BulkWrite#execute()}. */
    @MorphiaExperimental
    default <T> BulkWrite<T> bulkWrite(Class<T> type) {
        return bulkWrite(type, new BulkWriteOptions());
    }

    /** A batch of writes configured by {@code options}, fixed for the life of the batch, as find(Class, FindOptions) is. */
    @MorphiaExperimental
    <T> BulkWrite<T> bulkWrite(Class<T> type, BulkWriteOptions options);
}

@MorphiaExperimental
public interface BulkWrite<T> {
    BulkWrite<T> insert(T entity);

    BulkWrite<T> replace(T entity);
    BulkWrite<T> replace(T entity, ReplaceOptions options);

    /** One document, or all it matches when options.multi(true), as Query.update does. */
    BulkWrite<T> update(Query<T> query, UpdateOperator first, UpdateOperator... others);
    BulkWrite<T> update(Query<T> query, UpdateOptions options, UpdateOperator first, UpdateOperator... others);
    BulkWrite<T> update(Query<T> query, UpdateOptions options, Stage first, Stage... others);

    /** One document, or all it matches when options.multi(true), as Query.delete does. */
    BulkWrite<T> delete(Query<T> query);
    BulkWrite<T> delete(Query<T> query, DeleteOptions options);

    /** The operations queued so far. */
    int size();

    com.mongodb.bulk.BulkWriteResult execute();
}

/** The driver's ordered, bypassDocumentValidation, comment and let, plus a collection and a write concern. */
@MorphiaExperimental
public class BulkWriteOptions extends com.mongodb.client.model.BulkWriteOptions
        implements WriteConfigurable<BulkWriteOptions> { ... }
```

The `$pull` page's example in Morphia:

```java
Query<Document> profile = datastore.find(Document.class, new FindOptions().collection("profilesBulkWrite"))
        .filter(eq("_id", 1));
datastore.bulkWrite(Document.class, new BulkWriteOptions().collection("profilesBulkWrite"))
        .insert(new Document("_id", 1).append("votes", List.of(3, 5, 6, 7, 7, 8)))
        .update(profile, pull("votes", gte(6)))
        .update(profile, pull("votes", lte(3)))
        .execute();
```

### Decisions behind the shape

- **Queries, not bare filters.** An update or delete takes a `Query<T>`, so it gets the query's mapping, validation,
  discriminator and `disableValidation()` without a second filter API. Only the query's filter is used, plus its
  `FindOptions.collection`, which must match the batch's (below). A query that
  sets anything else on its `FindOptions` (projection, sort, skip, limit, collation, hint, and so on) is rejected when
  queued with an `IllegalArgumentException` naming the option. A write's collation and hint come from its own
  `UpdateOptions`/`DeleteOptions`, as they do for `Query.update` and `Query.delete` today, and accepting them in two
  places would need a precedence rule nobody would remember.
- **Options fixed up front.** `BulkWriteOptions` is passed to `bulkWrite(Class, BulkWriteOptions)`, as `FindOptions`
  is to `find(Class, FindOptions)`, and is copied then: changing the options object afterwards changes nothing, and
  `execute()` takes no options. Everything a queued operation is checked against is therefore known when it is
  queued. There's no `bulkWrite(String collection, Class)` overload: an alternate collection is named through the
  options, the way `Datastore` names one for `find` (`FindOptions.collection`). `MorphiaDatastore`'s
  `find(String)` and `find(String, Class)` are being removed separately for the same reason.
- **One collection per batch.** It is `BulkWriteOptions.collection` if set, otherwise `type`'s mapped collection.
  Every operation is checked against it when queued. A named collection overrides the mapping, as
  `InsertManyOptions.collection` does for `insert(List)`:
  `bulkWrite(Order.class, new BulkWriteOptions().collection("archive")).insert(order)` writes `order` to `archive`,
  whatever `Order` maps to. Rejected when queued:
  - a query whose collection differs from the batch's: by its own `FindOptions.collection` or, when the batch names
    no collection, its type's mapping;
  - in a batch that names no collection, an entity whose runtime class maps to another collection (a subclass with
    its own `@Entity` collection);
  - per-operation `collection` or write concern on `UpdateOptions`, `DeleteOptions` or `ReplaceOptions`;
  - per-operation `comment`, `let` or `bypassDocumentValidation`. The driver reads those from the bulk call's options
    only, so they belong on `BulkWriteOptions`.
- **Write concern.** `BulkWriteOptions`' if set, otherwise `type`'s `@Entity` write concern, otherwise the database
  default, which is what `getCollection(type)` applies today. If `BulkWriteOptions` sets no write concern, an entity
  whose runtime class declares a different `@Entity` write concern is rejected when queued
  (`IllegalArgumentException` naming its class), since one call can't honor two.
- **Nothing changes before `execute`.** Since every check runs when an operation is queued, a rejected operation
  never enters the batch, and the batch changes nothing until `execute`. Version bumps for inserts happen at
  `execute`, not when queued.
- **Per-operation options the driver carries.** `UpdateOptions`: `upsert`, `arrayFilters`, `hint`, `collation`, and
  `sort` for a single-document update only (the driver doesn't send `sort` for `updateMany`, so `sort` with
  `multi(true)` is rejected). `ReplaceOptions`: `upsert`, `hint`, `collation`, `sort`. `DeleteOptions`: `hint`,
  `collation`.
- **Encoded when queued, into fresh BSON.** Each update or delete is encoded when added, into new `BsonDocument`s for
  its filter, update and array filters, and its options are copied. Errors point at the line that queued the write,
  and nothing the caller still holds (the `Query`, a nested native filter document, an options object) can change a
  queued write afterwards. Entities aren't encoded until `execute()`: the driver encodes them through Morphia's codec,
  as `insertMany` does today.
- **Single use.** `execute()` twice throws `IllegalStateException`. An empty batch returns an acknowledged, all-zero
  result without contacting the server; the driver rejects an empty list.
- **Result type.** The driver's `BulkWriteResult`, as `Query.update` returns the driver's `UpdateResult`. It stays
  that type if a batch is later sent through the client-level bulk write (see "Versioned replaces"): the driver's
  `BulkWriteResult.acknowledged(...)` builds one from the client-level counts and upserts, and
  `MorphiaBulkWriteException`, a `MongoBulkWriteException`, has to carry this type anyway.

## Semantics per operation

Each kind keeps its single-operation behavior exactly, differences included:

| Operation | Model | Sends |
|---|---|---|
| `insert(entity)` | `InsertOneModel` | the entity; id generated by the codec if absent; `@Version` bumped at `execute`, before sending, as `insert(List)` bumps before its `insertMany` |
| `replace(entity)` | `ReplaceOneModel` | filter `_id` + shard keys, as `replace(entity)`; see "Versioned replaces" |
| `update(query, [options,] UpdateOperator...)` | `UpdateOneModel`/`UpdateManyModel` | `Query.update`'s filter and update: the `$inc` of the `@Version` field, and on upsert the discriminator in the filter |
| `update(query, options, Stage...)` | same, with a pipeline | `Query.update(options, Stage...)`'s: no version increment, no discriminator |
| `delete(query[, options])` | `DeleteOneModel`/`DeleteManyModel` | `Query.delete`'s filter |

The encoding is shared, not copied: `MorphiaQuery.update` and `delete` are refactored so the step that builds the
filter and update documents is a method both they and `BulkWrite` call. A test asserts, per kind, that a batch sends
the same documents as the single-operation path.

### Versioned replaces

`replace(entity)` detects a lost version race by its result: one replace, matched count 0, so `VersionMismatchException`.
A collection `bulkWrite` result only sums matched counts across every update and replace in the batch, so it can't tell
which replace matched nothing; a matching update elsewhere would hide it. So `BulkWrite.replace` **rejects a versioned
entity** (`IllegalArgumentException`) until per-operation results are available (see "Later").

Those results exist on server 8.0+. The client-level `MongoCluster.bulkWrite` (driver 5.3+) with
`ClientBulkWriteOptions.verboseResults(true)` returns a `ClientUpdateResult` per update or replace, keyed by its
index. A versioned replace whose result matched 0 documents is the lost race, so it maps to `VersionMismatchException`
for exactly that operation. After a failure, `ClientBulkWriteException.getPartialResult()` is optional and holds
results only for operations the driver confirmed. A connection or cursor failure can leave operations that ran with
no result, and a missing result never counts as a version mismatch: those replaces are reported as of unknown outcome.
A matched count of 0 can also mean the document was deleted, but `replace(entity)` has that ambiguity today too.

#4641 tracks allowing them, gated on both requirements and failing early otherwise:

- **Driver 5.3+**, checked through `MorphiaInternals.getDriverVersion()` when a versioned replace is queued. The code
  that touches `MongoCluster.bulkWrite` lives in a class loaded only after that check passes, so an older driver
  never hits `NoClassDefFoundError`.
- **Server 8.0+ (wire version 25)**, which the driver doesn't check: an older server answers `CommandNotFound`. At
  the start of `execute`, before any version bump, every data-bearing server in the client's cluster description must
  report a max wire version of at least 25. The cluster description doesn't block, so on a client that hasn't
  connected yet it can be empty or list only servers whose type is still unknown, and checking those would pass
  vacuously. Whenever no data-bearing server with a known version is listed, `execute` runs `hello` first, which waits for a server and reports its wire
  version, so the check always happens before any entity is encoded, a callback runs or an id is generated. A
  `CommandNotFound` (code 59) from the bulk command itself is still turned into the same clear exception, as a
  backstop.
- **Acknowledged writes only.** The driver rejects `verboseResults(true)` under an unacknowledged write concern, and
  a version race can't be detected without an acknowledgement anyway. The batch's write concern is fixed when it is
  created, so a versioned replace in a batch whose write concern is unacknowledged is rejected when queued.
- Only a batch with a versioned replace uses the client-level path. It builds the driver's `BulkWriteResult` from
  `ClientBulkWriteResult` with `BulkWriteResult.acknowledged(...)`, so `execute()`'s return type and
  `MorphiaBulkWriteException` are the same on both paths, and the per-operation results stay internal. The
  client-level counts are `long` and `acknowledged(...)` takes `int`, so each count is clamped to
  `Integer.MAX_VALUE` rather than narrowed or checked: the writes have already succeeded, and throwing then would
  report a successful batch as a failure. The javadoc notes the cap.

An unversioned replace that matches nothing isn't an error in a batch (no `DocumentNotFoundException`), the same as an
update that matches nothing. A replace of an entity without an id is rejected when queued (`MissingIdException`), as
`replace(entity)` throws.

### Lifecycle callbacks

Entities run their callbacks as `insert(List)` and `replace(entity)` run them: `LifecycleEncoder` calls `@PrePersist`
and `@PostPersist` each time the driver encodes the entity, which is before the server acknowledges it. That is usually
once per queued entity, but not always, and the javadoc says so rather than promising "once":

- The driver encodes a document before checking whether it fits the current message, and when it doesn't, encodes it
  again into the next one. An entity at a message-size boundary runs its callbacks twice in an ordinary execute.
- A retryable write that's retried encodes its documents again.
- An entity the server never executes may still have run its callbacks. The driver encodes a whole command's payload
  before sending it, so after an ordered failure, entities later in the same command were encoded (and ran
  `@PrePersist`/`@PostPersist`) though they're reported unprocessed. Only entities in commands the driver withholds
  after the error never run them.

This is how `insert(List)` behaves today too. Updates and deletes run none, as `Query.update` and `Query.delete` run
none.

## Failures

A mixed batch can't keep #3360's promise that "failed plus unprocessed is exactly what isn't stored": an `updateMany`
that fails on one document may already have changed others, and the error names only the operation. So the exception
classifies each queued operation by what is known, and says which outcomes are uncertain.

`execute()` throws `MorphiaBulkWriteException` (#3360's type) when the driver reports per-operation write errors:

| Outcome | Meaning | Reported as |
|---|---|---|
| **applied** | ran without error | absent from the exception |
| **failed** | the server rejected it. An insert, replace, single-document update or single-document delete changed nothing. An `updateMany` or `deleteMany` may have changed some of the documents it matched. | `getFailures()`: a `BulkWriteFailure` per failed operation, with `partial()` true for a failed multi-document update or delete |
| **unprocessed** | not executed by the server, because an ordered batch stopped first (it may have been sent, in the failing command) | `getUnprocessedIndexes()` |

- **Ordered (default), outside a transaction:** the driver sends operations in order and stops at the first error, so
  everything before it applied, it failed, and everything after it is unprocessed.
- **Unordered, outside a transaction:** the server attempts every operation. Each one with a write error failed, every
  other one applied, and nothing is unprocessed. The driver may regroup unordered operations by type, so execution
  order isn't the queued order, but every operation is attempted, so the classification holds.
- **Inside a transaction, always ordered:** the first write error aborts the transaction, so *nothing* in the batch
  commits. An unordered batch can't report that reliably: the driver keeps sending the remaining commands after the
  error, the next one fails with `NoSuchTransaction`, and that command exception escapes in place of the indexed write
  errors. So in a session with an active transaction, `execute` sends the batch ordered whatever
  `BulkWriteOptions.ordered` says (the javadoc says so; unordered buys nothing in a transaction, since the first error
  aborts it anyway). The first write error is the one failure, every other operation is reported as unprocessed, and
  the exception says the transaction aborted (`isTransactionAborted()`).

`BulkWriteFailure` changes for operations that have no entity:

- `entity` becomes `@Nullable`: the entity for an insert or replace, null for an update or delete. This is an
  unreleased 3.0 type, so the change is free.
- `index` is the operation's position in the batch. The driver remaps its internal per-command indexes back to the
  caller's model list, so `BulkWriteError.getIndex()` is already that position.
- `partial()` is new (see above). `getFailedEntities()` skips nulls; `getUnprocessedEntities()` lists only the
  unprocessed inserts and replaces.

The exception keeps the driver's whole result, not only inserted counts. `internal.BulkWriteFailures` sums inserted
counts across `insertMany` batches and drops the rest, which suits `insert(List)` but would misreport the updates and
deletes that succeeded before the error. A batch is one driver call, so its exception carries that call's
`BulkWriteResult` (inserted, matched, modified, deleted, upserts and their indexes), its write-concern error and its
error labels unchanged. `BulkWriteFailures` either gains a mode for this or the batch builds the exception directly;
the implementer's call.

Resetting entities for retry follows #3360:

- Inserts that weren't stored (failed, unprocessed, or everything in an aborted transaction) get their generated id
  cleared and their version bump rolled back. Caller-assigned ids are never touched.
- The same instance queued twice is bumped once, and keeps its id and version if either occurrence is stored.
  Equal-but-distinct objects stay separate operations with separate outcomes. Bookkeeping is by position, never by
  `equals`.
- For a `Document` insert there's no `EntityModel`: the existing helpers that call `getEntityModel` are guarded, and
  a generated `_id` is cleared from the `Document` itself.

Errors with no per-operation `WriteError` (connection, timeout, a write-concern-only `MongoBulkWriteException`,
client-side encoding or callback failures) propagate unchanged. Before rethrowing, as `abandonBulkWrite` does:

- the batch's version bumps are rolled back (outcome unknown);
- in an active transaction, any `MongoException` (a write conflict labeled `TransientTransactionError`, for example)
  aborts it, so every insert is reset, ids and versions both. A caller that retries with `withTransaction()` builds a
  new `BulkWrite`, since a batch is single use, and gets fresh ids.

## Sessions and transactions

`DatastoreOperations` gains `bulkWrite(MongoCollection<T>, List<WriteModel<T>>, BulkWriteOptions)`. The plain
implementation calls `collection.bulkWrite(models, options)`; `TransactionalOperations` calls
`collection.bulkWrite(session, models, options)`. Failure handling inside a transaction is under "Failures".

## Mappers

Encoding goes through the same codecs and `Operations` path as the single-operation writes, so critter and reflection
need no separate code. Every test runs under both, critter first.

## Tests

In `core/src/test/java/dev/morphia/test/`, beside `TestBulkWrites`:

- **Encoding parity:** per kind, a batch sends the same filter, update and document as the single-operation path
  (command listener). Operator update on a versioned entity adds the `$inc`; a pipeline update doesn't. Upsert of a
  discriminated entity puts the discriminator in the filter for an operator update, not for a pipeline update.
- **The `$pull` example:** it leaves `{ _id: 1, votes: [5] }`, in one `bulkWrite` call and two commands (`insert`, then
  `update` with two statements).
- **Command grouping:** an ordered `[insert, update, insert, delete]` sends four commands; unordered sends fewer.
- **Options:** `arrayFilters`, `hint`, `collation`, `sort` on a single-document update or replace, and pipeline
  updates reach the server.
- **Rejected when queued:** a query for another collection; a query with projection, sort, limit, collation or hint;
  per-operation collection, write concern, comment, let or bypass; `sort` with `multi(true)`; a versioned replace; a
  replace without an id; in a batch that names no collection, an entity whose runtime class maps elsewhere; with no
  batch write concern, an entity whose runtime class declares a different one.
- **Options copied:** changing the `BulkWriteOptions` passed to `bulkWrite` after creating the batch doesn't change
  its collection, ordering or write concern.
- **Snapshot:** changing the `Query`, a nested native filter document, an array filter or an options object after
  queuing doesn't change what is sent.
- **Ordered failure** in the middle: earlier operations applied, the failure at its index, the rest in
  `getUnprocessedIndexes()`, unstored inserts' ids cleared and versions rolled back, and the exception's result has
  the matched/modified/deleted/upserted counts of what ran.
- **Unordered failure** with interleaved kinds: every failure reported at its index, nothing unprocessed, everything
  else applied.
- **Partial:** an `updateMany` over a unique index that fails on its third document reports `partial()`, and the first
  two documents are changed.
- **#3360 bookkeeping:** the same instance inserted twice; equal-but-distinct entities; caller-assigned ids kept;
  `Document` inserts with generated ids cleared.
- **Transactions:** commit applies all; a write error aborts and reports `isTransactionAborted()` with everything else
  unprocessed and every insert reset; `ordered(false)` in a transaction is sent ordered, so a duplicate insert followed
  by an update reports the insert's error, not `NoSuchTransaction`; a transient error escaping `execute()` resets every
  insert; `withTransaction()` retrying with a new `BulkWrite` succeeds.
- **Lifecycle:** `@PrePersist`/`@PostPersist` once per entity in a small ordinary execute; an entity at a message-size
  boundary runs them twice, and an unprocessed insert in the failing command has run them (both pinning the documented
  behavior); a callback that throws surfaces unchanged and resets the
  batch; a listener that changes the document is honored.
- **Collections and write concern:** a batch with `BulkWriteOptions.collection` writes mapped entities to that
  collection; a batch without one rejects a subclass mapped elsewhere; a subclass with a different `@Entity` write
  concern is rejected when queued with no batch write concern, and accepted when `BulkWriteOptions` sets one.
- **Edge cases:** an empty batch returns an all-zero acknowledged result and sends nothing; a second `execute()` throws;
  replace with mapped shard keys puts them in the filter.

## Docs

morphia-docs (`docs-redesign`, `content/morphia/3.0/`): a "Bulk writes" section beside the update and delete pages,
covering the `$pull` example, how the driver groups commands, ordered vs. unordered, the three outcomes and `partial()`,
transactions, the versioned-replace limitation, and that the API is experimental and may change. The code and docs PRs
reference each other.

## The operator audit's use of it

Once the API exists, the audits can extract and test the `$pull` page's example. It's a separate PR, after the core one,
scoped to what the runner can reproduce exactly; the grammar refuses the rest with a named reason rather than accepting
what can't be checked.

1. **Grammar** (`audits/.../shell/ShellPrograms.kt`):
   - `statement()` reads `try { <statements> } catch (e) { print(e) }`, a catch that only prints, as its body. Any
     other `catch`, or a `finally`, stays `PROGRAM_STATEMENT`. A write that fails doesn't fall into the catch here: the
     runner lets the error escape and fails the test. That's the right signal for these pages, which print the result
     of a successful write. An example that means to fail stays unsupported.
   - `bulkWrite(operations[, options])` lowers to a new `BulkWriteOperation(models, ordered)`. Each model is
     `insertOne`, `updateOne`, `updateMany`, `deleteOne` or `deleteMany`, with its documents and options. An unknown
     model key or option stops with `BULK_MODEL`. `replaceOne` stops with `BULK_REPLACE`, since `BulkWrite.replace`
     can't take a filter.
   - `ScenarioExtraction`'s `write` pattern already matches `.bulkWrite(`, so a bulk counts as a write wherever an
     update does.
2. **Ids:** the runner compares every collection strictly between Morphia's run and the reference's, so both must
   write the same ids. A documented `insertOne` must carry an `_id`, and an upsert's filter must name one; otherwise
   the example stops with `BULK_GENERATED_ID`. The `$pull` example names `_id: 1`.
3. **Lowering:** `Documented` gains `ActionShape.BULK`, lowering the operations into the scenario's form, and
   `ScenarioWriter` writes `action.kind: "bulk"` with `collection`, `ordered` and `operations` in the shell's spelling
   (`{ updateOne: { filter, update, arrayFilters?, upsert? } }` and so on). A bulk takes `read`, like an update, which
   is how the page shows the result. A bulk is also valid as a `prelude` write, which the runner sends through
   `collection.bulkWrite`.
4. **Runner** (`OperatorCaseRunner`):
   - `bulkWrite(case, Function<BulkWrite<Document>, BulkWrite<Document>>)`, with schema and prelude validation for
     the new kind.
   - Serialization needs to see Morphia's queued operations without sending them. The batch implementation gets a
     `@MorphiaInternal` method returning each queued operation in the shell's spelling. Updates and deletes come from
     their already-encoded documents; a `Document` insert is its document (no lifecycle to run). The runner compares
     that list with the documented operations.
   - `FormRules` gains a `BULK` shape: each operation is canonicalized under the scenario's rules as its single
     counterpart would be (a filter as a filter, an update as an update), and the wrapper and its options compare
     strictly.
   - The reference sends the documented operations through `collection.bulkWrite`. Behavior and published compare the
     read's results and every collection, as for an update.
5. **Test:** `TestPull#testRemoveItemsUsingBulkWrite`, which owns the `$pull` page's example.

## Later

- Cross-collection batches through `MongoCluster.bulkWrite` (server 8.0+), whose verbose results report each
  successful operation. Versioned replaces would use the same path (#4641). It wouldn't make a
  failed `updateMany` or `deleteMany` exact: a failed operation is still reported only by its error.
- Rebuilding `insert(List)`/`save(List)` on `BulkWrite`, if it simplifies them.

## Decisions settled in review

1. **Entry point:** a builder from `Datastore.bulkWrite(Class<T>[, BulkWriteOptions])`, not a
   `bulkWrite(List<BulkOperation>, BulkWriteOptions)` taking a list built elsewhere. Queuing through the builder
   checks and encodes each write where the caller queues it, and needs no second operation type hierarchy.
2. **Alternate collections:** named through `BulkWriteOptions.collection`, with the options fixed when the batch is
   created, as `find(Class, FindOptions)` names one through `FindOptions.collection`. There's no
   `bulkWrite(String, Class)` overload. `MorphiaDatastore.find(String)` and `find(String, Class)` are removed in a
   separate change.
3. **Failures without an entity:** `BulkWriteFailure.entity` becomes `@Nullable`, with a new `partial()`, rather
   than a separate failure type.
4. **Versioned replaces:** rejected for now, and allowed in #4641 through the client-level bulk write's verbose
   results where the driver (5.3+) and server (8.0+) support it, failing early where they don't.
5. **Result type:** the driver's `BulkWriteResult` on every path, not a Morphia-owned result type.
6. **Experimental:** the new API ships marked `@MorphiaExperimental`, so it can change in response to user feedback.
