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

Neither approach scales, and the second is unsafe by default. This design offers three ways Morphia could support
tenancy, says what each costs in work and in API, and recommends an order to build them.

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
  query, update, delete, insert, replace and change stream go through that cache.
- **The mapper holds no database-bound state.** A session datastore is already a cheap copy that shares the mapper and
  only rebuilds codecs, and both mappers have a copy constructor that takes a new config without remapping. Pointing a
  datastore at another database is therefore cheap to add.
- **A collection name is a static property of the entity model.** It's computed once from `@Entity` and the
  `collectionNaming` strategy, and it's used far beyond `getCollection`: `$lookup`, `$graphLookup`, `$unionWith`,
  `$out`, `$merge`, reference loading (`@Reference`, `DBRef`), the reverse lookup from collection name to class, the
  "shared collection" check behind discriminator filtering, and the decode-session cache keys.
- **There's one place every query filter is built.** A `Query`'s filter document is assembled in one method, which
  already appends the discriminator `$in` for polymorphic and shared collections. `find`, `count`, `update`, `delete`,
  `findAndModify`, `refresh`, `delete(entity)` and reference loading all pass through it. `replace`, `merge` and
  `save` build their own id/version filters, and aggregations and change streams build none.
- **Every driver call goes through one internal operations interface** (`find`, `insertOne`, `insertMany`,
  `replaceOne`, `updateOne`, `aggregate`, `watch`, ...), with a plain and a session implementation. It's a single
  choke point where a write could be checked or stamped.
- **`QueryFactory` is already pluggable** through config, so an application can wrap every `Query` today, though not
  aggregations, inserts or replaces.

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

Both answers resolve to the same tenant-scoped datastore internally, so the resolver is a thin layer on top of the
handle and can ship later.

## Option A: database per tenant

### API

```java
Datastore acme = datastore.tenant("acme");          // database named by the tenant strategy
Datastore other = datastore.withDatabase("archive"); // general form, useful beyond tenancy

MorphiaConfig.load()
    .tenantDatabase(tenant -> "app_" + tenant)       // naming; default: the tenant id itself
    .tenantProvisioning(Provisioning.ON_FIRST_USE);   // apply indexes/validation/caps to a new tenant database
```

- `tenant(String)` returns a cached, lightweight datastore that shares the mapper, the client and the importers, and
  differs only in its `MongoDatabase` and collection cache. Handles are cached in a bounded map (size and idle expiry
  configurable), since tenant counts can be large.
- `provisionTenant(String)` applies the configured caps, indexes, validation and sharding to a tenant's database, for
  onboarding jobs. `Provisioning.ON_FIRST_USE` does it the first time a handle is built; `NEVER` leaves it to the
  application (the right default for large fleets, where index builds belong in a migration job).
- `withSession`/`withTransaction` on a tenant handle run in that tenant's database. A transaction may span databases
  on one replica set, so a session started on one handle and used on another is allowed by the server; Morphia should
  not silently allow it, and can reject a session handle used through a different tenant.

### What changes inside

- A datastore copy that takes a target database name (today's copy always reads `config.database()`), and a cache of
  tenant handles.
- Aggregations whose `$lookup`/`$out`/`$merge` name no database already resolve relative to the datastore's database,
  so they follow the tenant for free. `aggregateDatabase(..., options.database(x))` stays an explicit override.
- `@Reference` stored as a bare id resolves in the handle's database. A `DBRef` that names a database keeps naming it:
  cross-tenant references are possible only if the entity asked for them.
- Index/validation/caps/shard application takes a target database instead of assuming the configured one.

### Pros

- Strongest isolation Morphia can offer short of separate clusters: a missed filter can't cross tenants, because there
  is no filter. Per-tenant backup, restore, drop and database-level roles come from MongoDB itself.
- Smallest change: no entity, query or codec changes, and every existing operation works through the handle unchanged.
- `withDatabase` is useful on its own (archives, per-region databases), which de-risks the work.
- Both mappers benefit equally: the work is in the datastore, not the generated code.

### Cons

- Server-side ceiling on tenant count (namespaces and files), and per-tenant index builds on onboarding and on every
  index change.
- Cross-tenant reporting needs `$unionWith` across databases (not supported) or an external pipeline.
- A bounded handle cache means a rarely used tenant pays a handle rebuild (cheap: codecs only, no remapping).

### Effort

**Small: about 1–2 weeks.** Datastore copy with a target database, the handle cache, provisioning, tests under both
mappers (including sessions and references), and a docs page. No public API is removed or changed, so no rewrite recipe
or migration-guide entry is needed.

## Option B: collection per tenant

### API

```java
MorphiaConfig.load().tenantCollection((tenant, name) -> name + "_" + tenant);
Datastore acme = datastore.tenant("acme");
acme.find(Invoice.class)...     // reads invoices_acme
```

Entities could opt out with `@Entity(tenancy = SHARED)` for global data (plans, feature flags) that every tenant reads.

### What changes inside

The collection name stops being a property of the model and becomes a function of (model, tenant), resolved where the
operation runs:

- The per-type collection cache becomes per tenant handle.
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
    @TenantId String tenant;     // or a type-level @Entity(tenantKey = "tenantId") for a hidden field
    ...
}

Datastore acme = datastore.tenant("acme");
acme.save(invoice);                          // tenant stamped to "acme"
acme.find(Invoice.class).filter(...)         // { tenantId: "acme", ... } added
acme.aggregate(Invoice.class).match(...)     // leading { $match: { tenantId: "acme" } }
```

Entities without a tenant property are global and aren't filtered. A plain (non-tenant) datastore querying a tenant
entity fails unless the call opts out explicitly (`FindOptions.allTenants()`, intended for admin and reporting code), so
forgetting to scope is an error, not a leak.

### What changes inside

Morphia already appends a discriminator to every query filter; the tenant filter is the same mechanism, with stricter
coverage rules:

- **Queries** (find, count, update, delete, find-and-modify, refresh, delete-by-entity, reference loading): append
  `tenantId: <tenant>` in the one place query filters are built.
- **Upserts**: the equality filter already copies `tenantId` into an inserted document.
- **Inserts, saves, replaces, merges**: stamp the tenant on the entity before encoding; reject an entity that already
  carries a different tenant. Replace and merge filters add the tenant next to the id and version.
- **Aggregations**: insert a leading `$match` for a tenant-entity source; add the tenant to `$lookup`/`$graphLookup`
  (as a `pipeline` match, or a `restrictSearchWithMatch`) and to `$unionWith` sources; reject `$out`/`$merge` into a
  tenant collection without the tenant field in the output.
- **Change streams**: a leading `$match` on `fullDocument.tenantId`, with a documented caveat for deletes (no
  `fullDocument` unless pre-images are enabled).
- **Indexes**: every index on a tenant entity gets `tenantId` as its leading key, so `@Indexed(unique = true)` means
  unique per tenant, and filters stay selective. `shardCollections` can use `tenantId` as the shard-key prefix.
- **Escape hatches stay unscoped**: `getCollection(type)` and `getDatabase()` return driver objects Morphia can't
  police. They're documented as such, and the operations choke point can at least check writes in debug/strict mode.

### Pros

- Scales to any number of tenants with one set of collections and indexes; onboarding a tenant is free.
- Cross-tenant reporting is an ordinary query with `allTenants()`.
- Fits SaaS products with many small tenants, which is the commonest case and the one options A and B serve worst.
- Builds on the discriminator machinery, so the query-side work is a known shape.

### Cons

- Isolation is only as good as Morphia's coverage. A gap (a new aggregation stage, a codec path, a raw `$lookup`
  string) is a data leak, so this option needs an exhaustive test matrix and has to fail closed.
- Changes the meaning of existing annotations for tenant entities (unique indexes become per-tenant), which has to be
  explicit and documented.
- Noisy neighbors: one large tenant's working set and index size affect every tenant in the collection.
- Per-tenant backup, restore and deletion are queries, not drops.
- The tenant property has to be handled by both mappers' generated and reflective code paths, with parity tests.

### Effort

**Large: about 5–8 weeks.** About 2 weeks for the annotation, model support in both mappers, stamping and query
filters; about 2–3 weeks for aggregation stages, change streams, indexes and sharding; the rest for a coverage test
suite that runs every operation through a tenant handle and checks no other tenant's documents are read or written.

## Comparison

| | A: database per tenant | B: collection per tenant | C: tenant field |
|---|---|---|---|
| Isolation | Physical (namespace) | Physical (namespace) | Logical (filter) |
| Failure mode of a Morphia bug | Wrong database, rare | Base collection used, data mixed | Cross-tenant read or write |
| Tenant count | Hundreds–low thousands | Same or lower | Unbounded |
| Onboarding a tenant | Create indexes/validation | Create indexes/validation | Nothing |
| Offboarding a tenant | `dropDatabase` | Drop each collection | `deleteMany` per collection |
| Cross-tenant queries | Hard (per database) | Hard (per collection) | Easy (`allTenants()`) |
| Entity changes | None | None (optional opt-out) | Tenant property or key |
| Public API added | `tenant`, `withDatabase`, `provisionTenant`, config | A's, plus collection naming | A's handle, `@TenantId`, `allTenants()`, config |
| Existing API changed | None | None | Unique indexes on tenant entities become per-tenant |
| Mapper impact | None | Low (names resolved at runtime) | Medium (new property role, parity tests) |
| Effort | 1–2 weeks | 4–6 weeks | 5–8 weeks |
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

1. **Build A first**, with the tenant handle and `withDatabase`. It's small, safe, has no breaking change, gives users
   the strongest isolation, and lays down the handle and provisioning API that C reuses.
2. **Add the ambient resolver** (and the Kotlin coroutine element) once the handle exists, if users ask for it.
3. **Build C next** as the scalable option, behind the same handle, so an application can move a tenant from shared
   collections to its own database without changing its call sites. Start it with the coverage test suite, not the
   implementation, so every gap shows up as a failing test.
4. **Don't build B** unless users with no way to create databases ask for it; it costs the most for the least.

A tenancy strategy per entity (`@Entity(tenancy = DATABASE | FIELD | SHARED)`) is a natural follow-up once A and C both
exist, for applications that keep large tenants in their own databases and small ones in shared collections.

## Non-goals

- Tenant-per-cluster routing: one `Datastore` per `MongoClient` already does it.
- Authorization: Morphia scopes data by tenant but doesn't decide who may act as which tenant.
- Field-level encryption per tenant (per-tenant keys with CSFLE/Queryable Encryption): possible later, separate design.

## Docs and migration

All three options only add API, so none needs a rewrite recipe or a migration-guide entry. Each needs a new page in
morphia-docs (`content/morphia/3.0/`) on choosing a model and using tenant handles, and option C needs its effect on
unique indexes called out wherever `@Indexed(unique = true)` is documented.

## Open questions

- Should a tenant handle on a plain `Datastore` be `Datastore` itself, or a `TenantDatastore` subtype that exposes the
  tenant id and rejects foreign sessions? A subtype is clearer, a plain `Datastore` is easier to inject.
- For option C, a visible `@TenantId` property or a hidden key declared on `@Entity`? Visible is simpler to map and
  debug; hidden keeps tenancy out of domain classes.
- Handle cache defaults (size, idle expiry) for option A, and whether `ON_FIRST_USE` provisioning should ever be the
  default.
