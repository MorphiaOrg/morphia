# Multi-tenancy

Status: **proposed**

## Problem

An application that serves many customers ("tenants") from one deployment has to keep each tenant's data apart, and
Morphia gives it no help. Today there are two workarounds:

1. **One `Datastore` per tenant.** `Morphia.createDatastore(client, config.database("tenant_acme"))` for each tenant.
   It works, but each datastore maps every entity package again, builds its own codec registry, and (if configured)
   applies caps, indexes and validation. That cost is paid once per tenant at startup or on first use, and nothing
   caches or evicts these datastores. With a few hundred tenants, startup time and heap grow with the tenant count.
2. **A hand-written tenant field.** Every entity gets a `tenantId`, and every `find`, `update`, `delete`, aggregation
   and `$lookup` has to remember to filter on it. One missed filter is a cross-tenant data leak, and nothing in Morphia
   notices: `datastore.find(Invoice.class).filter(eq("status", "open")).delete()` deletes every tenant's open invoices.

Neither approach scales, and the second is unsafe by default. This design describes three ways Morphia could support
tenancy, says what each costs in work and in API, gives them one structure so an application can choose the model that
fits it, and recommends which to build and in what order. The work is tracked in
[#3566](https://github.com/MorphiaOrg/morphia/issues/3566).

## How MongoDB can separate tenants

| Model | Isolation unit | Isolation strength | Scales to | Operational cost |
|---|---|---|---|---|
| Database per tenant | `acme.invoices`, `globex.invoices` | Strong: separate namespaces; per-database roles, backup/restore, drop | Hundreds to low thousands of tenants per cluster | Indexes, validation and sharding per tenant database; file handles and memory grow with `tenants × collections × indexes` |
| Collection per tenant | `invoices_acme`, `invoices_globex` | Strong namespaces in one database; roles are per collection, coarser tooling | Similar or lower limit than per-database: the same `tenants × collections × indexes` growth, in one database | Same per-tenant index work, and every collection name is now dynamic |
| Shared collection, tenant field | `invoices { tenantId: "acme" }` | Logical only: correct only if every operation filters | Millions of tenants | One set of indexes; each needs `tenantId` as a prefix. Noisy neighbors share the same collection and indexes |

Clusters (tenant per `MongoClient`) are a fourth model, but that's a deployment choice above Morphia: it already works
with one `Datastore` per client, and the database-per-tenant work below makes it cheaper.

Atlas tiers cap how many collections a cluster can hold, and WiredTiger keeps a file per collection and per index, so
the first two models have a practical ceiling that the third doesn't.

## What Morphia has to work with

How a datastore reaches the server today decides how hard each option is:

- **A datastore is bound to one database at construction.** `MorphiaConfig.database()` is read once; the datastore holds
  a `MongoDatabase` with its codec registry and a per-type cache of `MongoCollection`s. `getCollection(type)` and every
  query, update, delete, single insert, replace and change stream go through that cache. Batch inserts keep their own
  collections and codec registry per datastore, and resolve the collection name separately.
- **The mapper holds no database-bound state.** A session datastore is already a cheap copy that shares the mapper and
  only rebuilds codecs, and both mappers have a copy constructor that takes a new config without remapping. Pointing a
  datastore at another database is therefore cheap to add.
- **A collection name is a static property of the entity model.** It's computed once from `@Entity` and the
  `collectionNaming` strategy, and it's used far beyond `getCollection`: `$lookup`, `$graphLookup`, `$unionWith`,
  `$out`, `$merge`, reference loading (`@Reference`, `DBRef`), the reverse lookup from collection name to class, the
  "shared collection" check behind discriminator filtering, and the decode-session cache keys.
- **There's one place every query filter is built.** A `Query`'s filter document is assembled in one method, which
  already appends the discriminator `$in` for polymorphic and shared collections. `find`, `count`, `update`, `delete`,
  `findAndModify`, `merge`, `delete(entity)` and reference loading all pass through it. `replace`, `save` and
  `refresh` build their own filters, and aggregations and change streams build none. That filter is not unconditional: the
  discriminator is skipped when the query already selects by `_id` or by discriminator, a shortcut a tenant filter must
  not inherit.
- **Almost every driver call goes through one internal operations interface** (`find`, `insertOne`, `insertMany`,
  `replaceOne`, `updateOne`, `aggregate`, `watch`, ...), with a plain and a session implementation. Each call carries
  the resolved collection and the encoded filter, update or pipeline, so one layer there can scope them all, including
  the hand-built filters of `replace`, `save` and `refresh`. Inserts and replaces carry the entity, not a
  document. Index creation, validation, caps and some administrative commands go straight to the driver.
- **Reference loading uses the datastore its codec was built with.** Every datastore copy, sessions included, builds
  its own codec registry for this reason. Two tenant handles sharing one registry would load references through the
  wrong datastore.
- **A collection can be named per call.** `FindOptions.collection("invoices")`, the same option on update, delete,
  modify and insert, and `AggregationOptions.collection(...)` send an operation for one Java type to any collection,
  so the Java type alone doesn't say which data an operation touches.
- **Reference loading ignores a `DBRef`'s database.** References are fetched through the current datastore by
  collection name and id, and the reference cache is keyed the same way, so a database named in a `DBRef` is dropped.
- **References can also load from a cache.** Nested loads share a decode cache keyed by collection and id, and a hit
  returns an entity without sending a query, so no operation is there to scope.

## Who picks the tenant

Every option needs an answer to "which tenant is this call for?", and the same two answers apply to all of them.

**Explicit handle (recommended default).** The application asks for a tenant-scoped datastore and uses it:

```java
Datastore acme = datastore.tenant("acme");
acme.find(Invoice.class).filter(eq("status", "open")).delete();   // only acme's
```

```kotlin
val acme = datastore.tenant("acme")
acme.find<Invoice>().filter(eq("status", "open")).delete()
```

The handle is a `Datastore`, so all existing code that takes a `Datastore` works unchanged, including Spring/Quarkus
beans built per request. Nothing is ambient, so nothing leaks across threads, virtual threads, reactive pipelines or
Kotlin coroutines.

**Ambient resolver (optional).** For frameworks that already carry the tenant in a request context, a resolver set in
config supplies it on each call:

```java
MorphiaConfig.load().tenantResolver(() -> RequestContext.tenantId());
datastore.find(Invoice.class)...   // resolves the tenant at execution time
```

The resolver is convenient but fragile: a `ThreadLocal` isn't seen by a coroutine that resumes on another thread, or by
work handed to an executor. If it's offered, a call with no tenant has to fail (`MissingTenantException`) rather than
run unscoped, and the Kotlin module can add a `CoroutineContext` element that carries the tenant across suspensions.
The tenant is resolved once per operation and held for all of it: its cursor, the references it loads and any
transaction retries use the tenant the operation started with, even if the context changes meanwhile.

Both answers resolve to the same tenant-scoped datastore internally, so the resolver is a thin layer on top of the
handle and can ship later.

## One API, selectable strategies

The three models differ in where they act, not in how an application uses them. The application picks one in config,
and `tenant(...)` returns a handle that follows it:

```java
MorphiaConfig config = MorphiaConfig.load()
    .tenancy(Tenancy.FIELD);      // or Tenancy.DATABASE; default: Tenancy.NONE
Datastore datastore = Morphia.createDatastore(client, config);
Datastore acme = datastore.tenant("acme");
```

With `Tenancy.NONE`, `tenant(...)` fails instead of returning an unscoped datastore. On a tenant handle, `tenant(...)`
and `withDatabase(...)` are rejected, so code given a handle can't leave its tenant through them. The setting applies to
the whole datastore; choosing per entity is a possible follow-up (see Recommendation).

### Where a strategy acts

Internally, the choice selects a tenancy strategy that the datastore consults at four points. No model fits in one of
them alone:

| Point | Database per tenant (A) | Collection per tenant (B) | Tenant field (C) |
|---|---|---|---|
| Resolve the database and collection | Tenant's database | Tenant's collection, everywhere a name is used | Unchanged |
| Scope an operation (filter, update, pipeline) | Reject stages naming another database | Nothing: names in pipelines are resolved as stages are encoded, while a typed `from` can still be told from a string | Add the tenant to filters and pipelines; reject changes to the tenant key |
| Prepare an entity for writing | Nothing | Nothing | Stamp the tenant; reject another tenant's entity; write the handle's tenant whatever callbacks do |
| Provision indexes, validation and caps | Per tenant database | Per tenant collection | Once, with tenant-aware index rules |

The tenant key itself (option C) is part of the mapping, so it's outside the strategy and handled by both mappers.

### Rules for the structure

- **Scoping wraps the operations layer; it isn't a kind of datastore.** Sessions already supply their own operations,
  so the tenant scope wraps whichever implementation is in use, plain or session. A datastore subclass per model would
  need a session variant of each. A session opened on a handle keeps the handle's strategy and tenant.
- **Operations are scoped where they're sent, not where a query is built.** That covers every filter, including those
  that don't come from a `Query`, and leaves no shortcut like the discriminator's to inherit. The collection is already
  resolved by then, which is what option C scopes on.
- **An opt-out has to reach that layer.** `allTenants()` is set on an operation's options, which not every operations
  call receives today. It has to be carried there explicitly; a missing opt-out means scoped or rejected, never
  unscoped.
- **Entities are checked twice.** Stamping and rejecting happen before the write is sent. The last check, after
  lifecycle callbacks, can only happen in the handle's entity codecs, because the driver encodes the entity after the
  operations layer has passed it on.
- **Each handle has its own codecs.** They're needed for references to load in the handle's tenant and for that last
  check. That costs a registry per cached handle (two once it has done a batch insert), and a rebuild after eviction.
  It's acceptable for option A's tenant counts, but has to be measured early for option C, where one process may serve
  many thousands of tenants. If it's too expensive, the alternative is passing the tenant to reference loading through
  the decode instead.
- **The decode cache is keyed by tenant and database too.** A lifecycle callback can query another tenant's handle in
  the middle of a load. Without the tenant in the key, the nested load could be given the outer tenant's cached entity,
  and scoping operations wouldn't catch it, because a cache hit sends none.
- **Handles are cached for every model**, in the bounded cache described under option A.
- **The strategies are a fixed set, not an extension point.** A custom strategy that misses one case leaks data, and a
  public interface would freeze these internals as API. Applications configure a strategy (database naming, tenant key)
  but don't supply one.
- **The setting isn't a free switch.** Calling code stays the same, but the models store data differently: changing
  the setting on an application with data needs a data migration.

## Option A: database per tenant

### API

```java
Datastore acme = datastore.tenant("acme");          // database named by the tenant strategy
Datastore other = datastore.withDatabase("archive"); // general form, useful beyond tenancy

MorphiaConfig.load()
    .tenancy(Tenancy.DATABASE)
    .tenantDatabase(tenant -> "app_" + tenant)       // naming; default: the tenant id itself
    .tenantProvisioning(Provisioning.ON_FIRST_USE);   // apply indexes/validation/caps to a new tenant database
```

- `tenant(String)` returns a cached, lightweight datastore that shares the mapper, the client and the importers, and
  differs only in its `MongoDatabase` and collection cache. Handles are cached in a bounded map (size and idle expiry
  configurable), since tenant counts can be large.
- `provisionTenant(String)` applies the configured caps, indexes, validation and sharding to a tenant's database, for
  onboarding jobs. `Provisioning.ON_FIRST_USE` does it the first time a handle is built; `NEVER` leaves it to the
  application (the right default for large fleets, where index builds belong in a migration job). Provisioning is
  recorded per tenant, not per handle, so a handle rebuilt after cache eviction doesn't provision again.
- `withSession`/`withTransaction` on a tenant handle run in that tenant's database. A transaction may span databases
  on one replica set, so a session started on one handle and used on another is allowed by the server; Morphia should
  not silently allow it, and can reject a session handle used through a different tenant.
- `tenant(...)` and `withDatabase(...)` called **on a session** are rejected (a session is a `Datastore`, so it
  inherits both). Returning the cached handle would run the call outside the transaction:

  ```java
  datastore.withTransaction(session -> {
      session.tenant("acme").save(invoice);   // rejected: would not be part of the transaction
      return null;
  });
  datastore.tenant("acme").withTransaction(session -> session.save(invoice));   // the supported order
  ```

  If cross-tenant transactions are asked for, the alternative is a handle bound to that session and its lifetime,
  which must never enter the tenant cache. Selecting the session's own tenant again is rejected the same way, to keep
  the rule simple.

### What changes inside

- A datastore copy that takes a target database name, and a cache of tenant handles. Today's copy, including the one
  made for a session, reads the database from the shared config, so a session opened on a handle has to carry the
  handle's database and tenant rather than look them up again.
- Aggregations whose `$lookup`/`$out`/`$merge` name no database already resolve relative to the datastore's database,
  so they follow the tenant for free. `aggregateDatabase(..., options.database(x))` stays an explicit override on a
  plain or `withDatabase` datastore. On a tenant handle, naming another database is rejected, whether through that
  option or a database-qualified `$out` or `$merge`: cross-database work goes through the
  root datastore, where it's visibly unscoped.
- The decode cache that resolves references within one load is keyed by collection and id and is shared by nested
  loads, so a lifecycle callback that queries another tenant's handle mid-load could be handed the first tenant's
  cached entity. Its keys gain the database.
- `@Reference` stored as a bare id, or as a `DBRef` without a database, resolves in the handle's database. A `DBRef`
  that names a different database fails to load on a tenant handle: reference loading drops the database today, so it
  would otherwise return whatever document has that id in the tenant's own database. Following such a reference
  (database-aware routing and cache keys) is a later addition, if users need cross-database references.
- Index/validation/caps/shard application takes a target database instead of assuming the configured one.

### Pros

- Strongest isolation Morphia can offer short of separate clusters: a missed filter can't cross tenants, because there
  is no filter. Per-tenant backup, restore, drop and database-level roles come from MongoDB itself.
- Smallest change: no entity or query changes, one check in reference loading, and every existing operation works
  through the handle unchanged.
- `withDatabase` is useful on its own (archives, per-region databases), which de-risks the work.
- Both mappers benefit equally: the work is in the datastore, not the generated code.

### Cons

- Server-side ceiling on tenant count (namespaces and files), and per-tenant index builds on onboarding and on every
  index change.
- Cross-tenant reporting needs `$unionWith` across databases (not supported) or an external pipeline.
- A bounded handle cache means a rarely used tenant pays a handle rebuild (cheap: codecs only, no remapping).

### Effort

**Small: about 2 weeks.** Datastore copy with a target database, the handle cache, provisioning, the session and
`DBRef` rules above, tests under both mappers (including sessions and references), and a docs page. No public API is
removed or changed, so no rewrite recipe or migration-guide entry is needed.

## Option B: collection per tenant

### API

```java
MorphiaConfig.load()
    .tenancy(Tenancy.COLLECTION)                      // only if this option is built
    .tenantCollection((tenant, name) -> name + "_" + tenant);
Datastore acme = datastore.tenant("acme");
acme.find(Invoice.class)...     // reads invoices_acme
```

Entities could opt out with `@Entity(tenancy = SHARED)` for global data (plans, feature flags) that every tenant reads.

### What changes inside

The collection name stops being a property of the model and becomes a function of (model, tenant), resolved where the
operation runs:

- The per-type collection cache, and the separate one for batch inserts, resolve the tenant's collection name.
- `$lookup`, `$graphLookup`, `$unionWith`, `$out` and `$merge` encode the tenant's collection for a typed `from`. An
  untyped `from("invoices")` string can't be translated reliably and has to be documented as the caller's job.
- Reference loading groups ids by collection and maps collection names back to classes; that reverse lookup has to
  strip the tenant suffix, which the naming function must therefore make reversible.
- The "is this collection shared by several types" check, the decode-session cache keys and the shard/caps/validation
  commands all take the resolved name.
- Index and validation provisioning per tenant, as in option A.

### Pros

- Strong namespace isolation within one database, with per-collection roles.
- Some deployments can't create databases at will (hosted or permission-limited users); this works there.
- Cheap per-tenant drop (`drop` each collection), like option A.

### Cons

- The largest internal change of the three: a static collection name is assumed in about a dozen places, and each one
  missed is a bug that sends a tenant's data to the base collection, not just a wrong answer.
- Same tenant-count ceiling as option A, concentrated in one database, plus every index change multiplied by tenants.
- Raw collection names in user aggregations and `$lookup` strings keep working against the wrong collection.
- Offers little over option A. Its one real advantage, "one database", matters only where databases can't be created.

### Effort

**Large: about 4–6 weeks**, most of it auditing and testing every place a collection name is read, under both
mappers. Not recommended unless users ask for it specifically.

## Option C: shared collections with a tenant field

### API

```java
@Entity
public class Invoice {
    @Id ObjectId id;
    @TenantId String tenantId;   // or a type-level @Entity(tenantKey = "tenantId") for a hidden field
    ...
}

// config has .tenancy(Tenancy.FIELD)
Datastore acme = datastore.tenant("acme");
acme.save(invoice);                          // tenant stamped to "acme"
acme.find(Invoice.class).filter(...)         // { tenantId: "acme", ... } added
acme.aggregate(Invoice.class).match(...)     // leading { $match: { tenantId: "acme" } }
```

Entities without a tenant property are global and aren't filtered. A plain (non-tenant) datastore querying a tenant
entity fails unless the call opts out explicitly (`FindOptions.allTenants()`, intended for admin and reporting code), so
forgetting to scope is an error, not a leak.

### What changes inside

The tenant is added in the operations layer (see One API, selectable strategies), under these coverage rules:

- **Scoping follows the collection, not the Java type.** Whether an operation is tenant-scoped is decided by the
  collection it resolves to. `acme.find(Document.class, new FindOptions().collection("invoices"))` and
  `acme.aggregate(new AggregationOptions().collection("invoices"))` are scoped because `invoices` holds tenant
  entities, though `Document` has no tenant property; the same goes for a string `from` in `$lookup` or `$unionWith`.
  Mapping fails if the types sharing a collection disagree (some with a tenant key and some without, or under
  different names), so an unannotated base type can't become an unscoped path to a tenant subclass.
- **Unknown collections are rejected.** A collection no entity maps to, such as one named only by
  `new FindOptions().collection("invoice_archive")` or a string `$lookup`, may still hold tenant documents, and Morphia
  can't tell. A tenant handle refuses it unless config declares it as tenant-scoped or global.
- **Queries** (find, count, update, delete, find-and-modify, delete-by-entity, reference loading): intersect with
  `tenantId: <tenant>` as the operation is sent. The intersection is unconditional: it applies to by-id queries too,
  and a caller's own `tenantId` predicate is ANDed with it, never replaced by it or replacing it.
  A collation applies to the tenant predicate like any other, so under a case-insensitive one `acme` also matches
  `ACME`: tenant ids have to stay distinct under every collation the application uses.
- **Refresh**: already reads through the operations layer, so its by-id filter is scoped like any other and
  `acme.refresh(aGlobexInvoice)` fails instead of reloading another tenant's document.
- **Updates**: the tenant key is immutable. An update whose operators or pipeline stages set, unset, rename (from or
  to) or replace the tenant key or an ancestor path of it is rejected, on upserts as well; otherwise an acme-scoped
  `update(set("tenantId", "globex"))` would hand the document to globex.
- **Upserts**: the equality filter already copies `tenantId` into an inserted document.
- **Inserts, saves, replaces, merges**: stamp the tenant on the entity before encoding; reject an entity that already
  carries a different tenant. Lifecycle callbacks run during encoding and can change the entity or its document, so the
  handle's codec enforces the tenant again on the final document, after the last callback. `merge` is sent as an update
  built from the entity; its tenant key is left out of that update, which would otherwise break the immutability rule
  above. Replace and merge filters add the tenant next to the id and version.
- **Aggregations**: scope the source by stage, not by always prepending a `$match`. An ordinary pipeline gets a
  leading `$match`. A stage that must come first is scoped through its own filter (`$geoNear`'s `query`,
  `$vectorSearch`'s `filter`, and a `compound` `filter` clause wrapped around a `$search` or `$searchMeta` operator;
  each of the search stages needs the tenant key in its index). A `$match` after `$search` isn't enough, because
  `$$SEARCH_META` would still report counts and facets for every tenant. A first stage that reports on the whole
  collection (`$collStats`, `$indexStats`) is rejected on a tenant handle. The tenant is also added to
  `$lookup`/`$graphLookup` (as a `pipeline` match, or a `restrictSearchWithMatch`), to `$unionWith` sources and to
  each input pipeline of `$rankFusion`/`$scoreFusion`, recursively through every nested pipeline that reads a
  collection. A stage Morphia doesn't know how to scope is rejected, not passed through.
- **`$out` and `$merge`**: `$out` into a tenant collection is rejected on a tenant handle, because it replaces the
  whole collection and so deletes every other tenant's documents however the output is stamped. `$merge` is allowed
  only when its `on` fields include the tenant key (which needs a unique index on those fields) and Morphia sets the
  tenant on the output just before the stage; a `$merge` matching on `_id` alone could overwrite another tenant's
  document and is rejected.
- **Change streams**: scope inserts on `fullDocument.tenantId` and updates, replaces and deletes on
  `fullDocumentBeforeChange.tenantId`, which is the same tenant because the key is immutable. A tenant handle's
  `watch` requests `fullDocumentBeforeChange: required`, so a collection without pre-images enabled makes the server
  fail the stream instead of Morphia silently dropping that tenant's updates and deletes. Where the tenant key is
  part of the shard key, `documentKey.tenantId` scopes every event without images.
- **Indexes**: rules per index kind, not a blanket prefix. Ordinary and unique indexes get `tenantId` as their
  leading key, so `@Indexed(unique = true)` means unique per tenant, and filters stay selective. The `_id` index and
  TTL indexes (which must be single-field) are left as they are. A sparse unique index becomes a partial index on
  the same field existing, since a tenant key that's always present would otherwise index, and collide on, documents
  missing the field. A kind that can't take the prefix is rejected at mapping time unless the index opts out.
  `shardCollections` can use `tenantId` as the shard-key prefix.
- **Ids aren't tenant-local.** The `_id` index is unique whatever else is indexed, so two tenants can't both hold
  `Invoice {_id: "INV-1"}` as they could in separate databases. (On a sharded collection whose shard key isn't `_id`
  the server only enforces that per shard, so a duplicate may or may not be refused; either way the application can't
  rely on tenant-local ids.) Generated ids (`ObjectId`,
  `UUID`) are unaffected; an application with tenant-local natural ids has to qualify them itself. Storing a
  tenant-qualified `_id` on the application's behalf, with its effect on references and lookups, is out of scope.
- **Escape hatches stay unscoped**: `getCollection(type)` and `getDatabase()` return driver objects Morphia can't
  police. They're documented as such, and the operations choke point can at least check writes in debug/strict mode.

### Pros

- Scales to any number of tenants with one set of collections and indexes; onboarding a tenant is free.
- Cross-tenant reporting is an ordinary query with `allTenants()`.
- Fits SaaS products with many small tenants, which is the commonest case and the one options A and B serve worst.
- Every filter Morphia sends passes through one layer, so the query-side work is contained.

### Cons

- Isolation is only as good as Morphia's coverage. A gap (a new aggregation stage, a codec path, a raw `$lookup`
  string) is a data leak, so this option needs an exhaustive test matrix and has to fail closed.
- Changes the meaning of existing annotations for tenant entities (unique indexes become per-tenant), which has to be
  explicit and documented.
- Ids can't be tenant-local, and `$out`, whole-collection stages and change streams without pre-images stop
  working on tenant entities.
- Adopting it on existing data is a migration, not a switch (see Docs and migration).
- Noisy neighbors: one large tenant's working set and index size affect every tenant in the collection.
- Per-tenant backup, restore and deletion are queries, not drops.
- The tenant property has to be handled by both mappers' generated and reflective code paths, with parity tests.

### Effort

**Large: about 6–10 weeks.** About 2–3 weeks for the annotation, model support in both mappers, stamping, query
filters and update checks; about 3–4 weeks for collection-based scoping, aggregation stages, change streams,
index rules and sharding; the rest for a coverage test
suite that runs every operation through a tenant handle and checks no other tenant's documents are read or written.

## Comparison

| | A: database per tenant | B: collection per tenant | C: tenant field |
|---|---|---|---|
| Isolation | Physical (namespace) | Physical (namespace) | Logical (filter) |
| Failure mode of a Morphia bug | Wrong database, rare; a forgotten `tenant(...)` uses the default database (see Open questions) | Base collection used, data mixed | Cross-tenant read or write |
| Tenant count | Hundreds–low thousands | Same or lower | Unbounded |
| Onboarding a tenant | Create indexes/validation | Create indexes/validation | Nothing |
| Offboarding a tenant | `dropDatabase` | Drop each collection | `deleteMany` per collection |
| Cross-tenant queries | Hard (per database) | Hard (per collection) | Easy (`allTenants()`) |
| Entity changes | None | None (optional opt-out) | Tenant property or key |
| Public API added | `tenant`, `withDatabase`, `provisionTenant`, config | A's, plus collection naming | A's handle, `@TenantId`, `allTenants()`, config |
| Existing API changed | None | None | Unique indexes on tenant entities become per-tenant |
| Ids | Per tenant | Per tenant | Shared by all tenants |
| Mapper impact | None | Low (names resolved at runtime) | Medium (new property role, parity tests) |
| Effort | About 2 weeks | 4–6 weeks | 6–10 weeks |
| Risk | Low | High | Medium–high |

## User experience

- **All options** share the tenant handle, so the user-facing change is one line where a datastore is obtained. Code
  that receives a `Datastore` doesn't change, and tests can use a handle exactly like a datastore.
- **A** is invisible to entities and queries; the user's new concerns are operational (provisioning, index rollout per
  tenant, the server's namespace limits), which the docs have to spell out.
- **B** looks like A to users but leaves sharp edges in raw aggregation strings.
- **C** asks users to mark tenant entities and to learn one new rule (unscoped access to a tenant entity is an error
  unless it says `allTenants()`). In return it removes the hand-written `tenantId` filters that are today's biggest
  source of leaks.

## Recommendation

Support a choice of models, but ship two: the tenant field (C) and database per tenant (A). They cover opposite needs,
many small tenants against strong isolation. Which to ship first is still to be decided; the current leaning is C.

1. **Build the tenant handle and the strategy structure**, with A at least as a prototype. A is small (about 2 weeks)
   and acts at different points from C, so having both shows whether the structure is right before C's larger work
   depends on it.
2. **Build C**, as the option that scales to any number of tenants. Start with the coverage test suite, not the
   implementation, so every gap shows up as a failing test, and measure the cost of a codec registry per handle before
   settling on it.
3. **Finish and ship A** (provisioning, `withDatabase`, docs) before or after C. It doesn't depend on C, so it can go
   first if strong isolation turns out to be the more pressing need.
4. **Add the ambient resolver** (and the Kotlin coroutine element) once the handle exists, if users ask for it.
5. **Don't build B** without more demand; it costs a lot and offers little over A. One user has asked for it so far
   ([#2935](https://github.com/MorphiaOrg/morphia/issues/2935), now #3566). The structure leaves room to add it.

A tenancy strategy per entity (`@Entity(tenancy = DATABASE | FIELD | SHARED)`) is a natural follow-up once A and C both
exist, for applications that keep large tenants in their own databases and small ones in shared collections.

## Non-goals

- Tenant-per-cluster routing: one `Datastore` per `MongoClient` already does it.
- Authorization: Morphia scopes data by tenant but doesn't decide who may act as which tenant.
- Field-level encryption per tenant (per-tenant keys with CSFLE/Queryable Encryption): possible later, separate design.

## Docs and migration

All three options are opt-in and only add API: indexes on existing entities change only once an application adds a
tenant key. So none needs a rewrite recipe or a migration-guide entry. Each needs a new page in morphia-docs (for the
3.x release that ships it) on choosing a model and using tenant handles, and option C needs its effect on unique indexes
called out wherever `@Indexed(unique = true)` is documented.

Option C also needs an adoption procedure in the docs for applications that already have data, because Morphia won't
do these steps while building a handle and never drops an index on its own:

- **Backfill the tenant key.** A document without one is invisible to every scoped read until it's assigned, so the
  backfill runs before tenant handles are used, and the page says how to find unassigned documents (`allTenants()`).
- **Retire old unique indexes deliberately.** Creating `{tenantId: 1, email: 1}` leaves an existing global `email_1`
  unique index in place, still stopping two tenants from sharing an email, and reusing an explicit index name for the
  new keys fails with a key-specification conflict. The old index is dropped by the application, after the new one
  is built.
- **Roll out and back.** The order is: add the key and backfill, build the new indexes, switch to tenant handles,
  then drop the old indexes; rolling back before the last step only means going back to unscoped datastores.

## Open questions

- Which model ships first: C, the current leaning, or A?
- With `Tenancy.DATABASE`, should the root datastore reject entity operations? Otherwise a forgotten `tenant(...)`
  silently uses the configured default database, where option C would fail.
- With `Tenancy.DATABASE`, how are tenant ids that make bad database names handled (`admin`, `local`, `config`, the
  root datastore's own database, invalid characters, names that are too long or differ only in case)?
- What should an entity with a tenant key do when tenancy isn't `FIELD`? Failing at mapping catches a forgotten
  setting; treating the key as an ordinary property makes a staged rollout, and rolling back, easier.
- Should a tenant handle on a plain `Datastore` be `Datastore` itself, or a `TenantDatastore` subtype that exposes the
  tenant id and rejects foreign sessions? A subtype is clearer, a plain `Datastore` is easier to inject.
- For option C, a visible `@TenantId` property or a hidden key declared on `@Entity`? Visible is simpler to map and
  debug; hidden keeps tenancy out of domain classes.
- Handle cache defaults (size, idle expiry) for option A, and whether `ON_FIRST_USE` provisioning should ever be the
  default.
- Should `tenant(...)` on a session stay rejected, or return a session-bound handle so one transaction can write to
  several tenants?
- Should `tenant(...)` restrict tenant ids to an alphabet that can't collide under a collation (lowercase letters
  and digits, say), or leave that to the application?
- Should a tenant handle follow a `DBRef` into another database (shared reference data, say) instead of rejecting it?
