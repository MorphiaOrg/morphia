# Generated per-entity codecs in Critter (#4819)

> **Status: not pursued (2026-12-13).** Measuring this design before building it found that most of the gap it
> targeted was in shared code, not in dispatch. Two small shared fixes recovered most of it for both mappers:
> #4827 (`shouldSerialize`'s container checks, 18–41% faster encode) and #4831 (remembering subtype handoffs,
> 15% faster polymorphic encode). Each is backported to 2.5.x and 2.4.x. On top of those, encoders shaped like this
> design would save only 7–15% of encode time. The design's decoders would also have to work around a C2 inlining
> cliff that #4826 ran into. That doesn't justify ~3.6–5.3k lines of generator kept in step with the shared codecs,
> so #4819 and #4745 were closed. The measurements are in #4825 (`benchmarks/results/a0-designed-59f625128f1/`).
> The rest of this document is the design as reviewed, kept for the record.

Step 1 of #4819. It settles what Critter generates for each entity's codec, what stays shared, how generated codecs
are admitted, checked and found, and in what order the work lands. The design is about internals, so it names
internal classes. Line references are to `origin/master` at `4d75f5c70ac`.

## Why now

`design/mapping-game-plan.md` deferred a generated-codec backend (Phase 6 #24, decision 1.5), expecting it to save
~65–80 ns/doc. #4818 (A1) measured the critter AOT codecs against hand-written ones that produce identical bytes:
1.44–2.37× on decode and 1.69–2.04× on encode, for example SIMPLE decode at 838 vs 488 ns and mixed encode at 9,181
vs 4,494 ns (`benchmarks/results/a1-4d75f5c70ac/README.md` on `a1-codec-backend-gate`). Encode allocates nearly the same on
both sides (within ~10%, e.g. POLYMORPHIC 4,200 vs 3,822 B), so most of that gap is dispatch and per-property
overhead. The hand-written codecs also write primitives directly, which this design defers (§1), so not all of it
is dispatch. Decode allocates 570–2,230 B more (POLYMORPHIC is the largest). About 500–850 B of
that is session, `peekId` and `_t` work that a generated codec still has to do, so less of the decode gap can be
recovered. #4745 (lifecycle calls generated into codecs) is blocked on this backend.

## Summary of decisions

1. **A generated codec is a generated `EntityEncoder`/`EntityDecoder` pair, installed on an ordinary `MorphiaCodec`**
   through the existing `setEncoder`/`setDecoder` seam. It is not a `MorphiaCodec` subclass. Every place that casts
   to `MorphiaCodec` or checks for that exact class keeps working: merge, refresh, plan reuse, the discriminator and
   subtype caches, and the handoff check.
2. **The bytecode bakes in only the entity's structure:** the number of slots, which slot is the id, which slots are
   `@LoadOnly`, whether a discriminator is written, and how instances are created. Accessors, property codecs, mapped
   names, the discriminator key and value, and the serialization and conversion state are read from the *final*
   model (after conventions have run) when the codec is constructed, and kept in final fields, one per slot. The
   expected speedup comes from one call site per slot: each accessor and codec call should be monomorphic and
   inlinable, where the shared loop's calls are megamorphic. That is a hypothesis: a generated class is shared by
   every datastore over the same shape, and datastores that resolve a slot to different codec classes pollute that
   slot's profile. The benchmark gates in §9 test it before anything is switched on by default.
3. **Compatibility is a structural check against the final model** when the codec is constructed. Kotlin's
   delegated-property convention only renames properties, swaps accessors and clears `isFinal`, all of which are read
   at construction, so it passes. Any structural change fails the check. The fallback goes runtime-generated codec →
   shared codecs (AOT codec first, once that deferred work lands), and the first one whose check passes is used.
4. **Shared and unchanged:** decode-session coordination (extracted into one owner first), reading `_id` and `_t`
   ahead and handing off to subtypes, the fallbacks for reordered fields, unusual ids and schema drift, references,
   `MergingEncoder`, refresh, `LifecycleEncoder`/`LifecycleDecoder`, and customized codec subclasses.
5. **Until #4745 lands, entities with lifecycle work keep the shared lifecycle codecs for that direction.** An entity
   with only `@PostLoad` gets a generated encoder and the shared `LifecycleDecoder`.
6. **The handoff admits generated decoders through an internal base class, `GeneratedEntityDecoder`.** Its
   continuation entry point is final, so generated subclasses can't change the handoff. Custom subclasses still
   don't get the fast path.
7. **Codecs are generated at runtime first.** Build-time (AOT) codecs are deferred until a first-use benchmark shows
   runtime generation costs too much (Q1, §7).

## Current code (what the design builds on)

- `MorphiaCodecProvider.get` builds a `MorphiaCodec` and installs `LifecycleEncoder`/`LifecycleDecoder` when the
  entity, or a configured global listener, handles a persist or load event (`MorphiaCodecProvider.java:70-78`,
  `83-108`).
- `MorphiaCodec` holds the per-datastore `CodecPlan`: property codecs by slot, the encode order, and bitmasks of
  the BSON types each codec reads directly (`MorphiaCodec.java:98-115`, `CodecPlan.java:72-92`). `decode` installs a
  `DecodeSession` when none is active (`MorphiaCodec.java:117-124`).
- `EntityEncoder.encode` checks `encodesDirectly`, hands subtypes to `codecForSubtype`, writes the id (generating
  one for a collectible document) and the discriminator, then loops over `plan.encodeOrder()`
  (`EntityEncoder.java:36-57`, `101-113`).
- `EntityDecoder.decode` reads `_id` and `_t` in one pass and continues with the same decoder or the subtype's
  (`EntityDecoder.java:47-102`). `continuingDecoder` only continues when the codec's class is exactly
  `MorphiaCodec` and the decoder's class is exactly `EntityDecoder`, or a `LifecycleDecoder` that doesn't need the
  document (`EntityDecoder.java:108-127`). `decodeFields` registers the entity with the session as soon as its id is
  known. When the id comes first and decodes the way references read ids, that one read serves both. A compound id
  is registered before it is decoded. When a property comes before the id, the id is scanned ahead
  (`EntityDecoder.java:154-235`). `decodeModel` skips the reader mark for types the codec reads directly, and
  otherwise falls back to `Object` decoding plus `Conversions` (`EntityDecoder.java:361-392`).
- `LifecycleDecoder` repeats the registration protocol around `@PreLoad`/`@PostLoad`. The entity is published
  eagerly, or marked as under construction and published once it has been built. The entry is completed only after
  `@PostLoad`, and discarded on any failure (`LifecycleDecoder.java:216-295`). It reads leading fields and decodes
  subtypes itself, using the subtype's model and plan (`LifecycleDecoder.java:86-132`, `137-156`).
- Merge builds a `MergingEncoder` over the registry's codec, cast to `MorphiaCodec` (`MorphiaDatastore.java:754-756`).
  Refresh builds an anonymous `MorphiaCodec` whose decoder is an anonymous `EntityDecoder`, reusing the regular
  codec's plan (`MorphiaCodecProvider.java:119-153`, `MorphiaDatastore.java:783-798`).
- Critter models run the ServiceLoader conventions when they load, after properties are configured
  (`CritterEntityModel.java:164-181`). The Kotlin convention replaces a `x$delegate` property's accessor with a
  `ReadWritePropertyAccessor`, clears `isFinal`, and renames it to `x` without moving its slot
  (`KotlinDelegatedPropertiesDiscovery.kt:10-27`, `EntityModel.java:189-212`).
- Pre-generated models are found by name, then checked for Morphia version, build stamps and generation key
  (`CritterMapper.java:73-101`, `251-286`). Runtime-generated model classes are cached in `RuntimeModels`, shared per
  parent loader and comparable configuration (`CritterMapper.java:356-450`). The build plugin generates with a
  `ReflectiveMapper` over the build's configuration (`CritterProcessor.kt:26`, `118`).

## 1. What a generated codec specializes

A generated codec is two classes for each entity type, `<Simple>Encoder extends GeneratedEntityEncoder<T>` and
`<Simple>Decoder extends GeneratedEntityDecoder<T>`. Both new internal base classes live in
`dev.morphia.mapping.codec.pojo`. The generated classes refer only to Morphia and BSON types, never to the entity
class, so they need no nestmate access and can be defined in any loader that sees Morphia.

**Baked into bytecode (the shape):**

| Element | Encoder | Decoder |
|---|---|---|
| Slot count, and one call site per slot | yes | yes |
| Encode order (the model's slot order minus the id and `@LoadOnly` slots, as in `CodecPlan.java:87-91`) | yes | — |
| Id slot, or none | yes (written first) | yes (handed to the coordinator) |
| Whether the discriminator is written or skipped | yes | yes |
| How instances are created: eager (`ConstructorCreator.isEagerInstanceSafe()`: no constructor parameter maps to a property, `ConstructorCreator.java:246-248`) or through a constructor taking properties | — | yes |

**Bound when the codec is constructed (final fields):** for each slot, its `PropertyModel`, its `PropertyAccessor`,
its codec from `CodecPlan`, its bitmask of directly read BSON types, its mapped name, its boxed type and
`isIgnoredFinal()`, plus the discriminator key and value. `isIgnoredFinal()` depends on the configuration (the build
plugin's may differ), so the generated code branches on the bound flag rather than baking the skip in. All of these come from the final model the
`MorphiaCodec` was built with, and from that datastore's plan, so per-datastore codecs such as `ReferenceCodec`
stay per datastore (`MorphiaCodec.java:303-320`).

The generated decoder dispatches with `model.getProperty(name)`, the same lookup as today, which covers mapped
names, `@AlsoLoad` names and Java names. It then switches on the slot. Baking a string switch on the names is left
until measurements show the lookup matters (Q3).

Not specialized in this issue: writing primitives directly without boxing (accessors return `Object`), and lifecycle
calls (#4745).

### Java rendering: a simple entity

This is what the generated classes for the benchmark `SimpleEntity` would do, shown as Java. The real output is
bytecode emitted with the Class-File API. `T` is erased to `Object`.

```java
// SimpleEntity (@Entity("simple"), so useDiscriminator=true):
// slot 0 id (ObjectId), 1 name, 2 age, 3 count, 4 score, 5 active, 6 status, 7 created
public final class SimpleEntityEncoder extends GeneratedEntityEncoder<Object> {
    public static final String __morphiaVersion = "3.0.0";
    public static final int __codecFormat = 1;
    public static final String __codecShape = "slots=8;id=0;loadOnly=;discriminator=true;creator=eager";

    private final PropertyModel p0, p1, p2, p3, p4, p5, p6, p7;
    private final PropertyAccessor<Object> a0, a1, a2, a3, a4, a5, a6, a7;
    private final Codec<Object> c0, c1, c2, c3, c4, c5, c6, c7;
    private final String n1, n2, n3, n4, n5, n6, n7;
    private final String discriminatorKey, discriminator;

    public SimpleEntityEncoder(MorphiaCodec<Object> codec) {
        super(codec, __codecShape);            // throws ShapeMismatch if the final model differs
        p0 = property(0); a0 = accessor(0); c0 = codec(0);
        p1 = property(1); a1 = accessor(1); c1 = codec(1); n1 = mappedName(1);
        // ... one line per slot
    }

    @Override
    protected void encodeEntity(BsonWriter writer, Object value, EncoderContext context) {
        writer.writeStartDocument();
        Object id = a0.get(value);
        if (id == null && context.isEncodingCollectibleDocument()) {
            IdGenerator generator = getIdGenerator();   // inherited: non-null only for ObjectId-assignable ids
            if (generator != null) {
                id = generator.generate();
                a0.set(value, id);                      // as EntityEncoder.java:104-109 does
            }
        }
        if (p0.shouldSerialize(id)) {
            writer.writeName(p0.getMappedName());
            if (id == null) writer.writeNull(); else c0.encode(writer, id, CHILD);
        }
        writer.writeString(discriminatorKey, discriminator);
        Object v1 = a1.get(value);
        if (p1.shouldSerialize(v1)) {
            writer.writeName(n1);
            if (v1 == null) writer.writeNull(); else c1.encode(writer, v1, CHILD);
        }
        // ... slots 2-7, each its own call sites
        writer.writeEndDocument();
    }
}
```

`CHILD` is a static constant in each base class equal to the driver's default child context
(`EncoderContext.builder().build()` and `DecoderContext.builder().build()`), which is all
`encodeWithChildContext`/`decodeWithChildContext` pass on. The generated code calls the codec itself rather than
going through those driver methods: they make the `encode`/`decode` call inside their own body, and HotSpot keeps
one type profile for that call site however many callers it is inlined into. Every slot would share one
megamorphic profile, defeating the per-slot call sites. Step 3's tests also check that no generated
encoder calls `encodeWithChildContext`, and step 4's checks that no generated decoder calls
`decodeWithChildContext`.

`GeneratedEntityEncoder.encode` is final. It runs `encodesDirectly` and the subtype handoff
(`EntityEncoder.java:40,54-55`) and calls `encodeEntity` only for values it encodes itself.

```java
public final class SimpleEntityDecoder extends GeneratedEntityDecoder<Object> {
    // same constants and per-slot fields, plus d1..d7 (direct-type masks) and b1..b7 (boxed types)

    @Override
    protected void decodeSlot(int slot, BsonReader reader, DecoderContext context, DecodeRegistration registration) {
        switch (slot) {
            case 1 -> {
                if (f1) { reader.skipValue(); return; }             // bound isIgnoredFinal(), as EntityDecoder.java:366-369
                if (reader.getCurrentBsonType() == BsonType.NULL) { reader.readNull(); return; }
                Object v = (d1 & (1 << reader.getCurrentBsonType().ordinal())) != 0
                        ? c1.decode(reader, CHILD)
                        : decodeMarked(reader, context, c1, p1);    // shared: mark, fallback to Object + Conversions
                Object entity = registration.instance();           // eager creator: the instance already exists
                if (b1.isInstance(v)) a1.set(entity, v); else p1.setValue(entity, v);
            }
            // case 0 (the id) is an ordinary case too: an id that isn't the first field, or arrives under an
            // @AlsoLoad name, is decoded like any other property, as EntityDecoder does today
            // ... cases 2-7
            default -> reader.skipValue();
        }
    }
}
```

The loop that calls `decodeSlot` lives in the final `GeneratedEntityDecoder.decodeFields`. It reads each name,
skips the discriminator, and looks up the property. For the first field only, it lets the registration apply the
shared rules from `EntityDecoder.java:174-210`: an id read ahead, an id first (consumed when it reads as a key), a
compound id, or a scan ahead. Every other field, including a later or alternate-named id, goes to
`decodeSlot(model.slot(), ...)`. The `switch` compiles
to a `tableswitch` inside the generated class, so each case keeps its own profile. If the loop turns out to stop
the JIT inlining `decodeSlot`, step 4 moves the loop into the generated class. The shape stays the same.

A constructor-created entity's cases pass the value to the shared `MorphiaInstanceCreator.set(v, p)` instead of
setting it directly, because the constructor needs the buffered values (`ConstructorCreator.java:287-310`).

### Java rendering: a polymorphic, embedded case

`Drawing { @Id ObjectId id; String title; List<Shape> shapes; }` holds `Circle extends Shape` values, with `_t`
written.

- `DrawingEncoder` slot 2's `c2` is the collection codec `CodecPlan` resolved. It encodes each `Circle` through the
  registry's `Shape` codec, whose encoder is `ShapeEncoder`. `ShapeEncoder.encode` finds that a `Circle` is not
  encoded directly and hands it to `codecForSubtype(Circle.class)`, so `CircleEncoder` writes it. The generated
  code makes no polymorphism decisions. It reuses the shared handoff.
- `CircleEncoder.encodeEntity` writes `_t` from a field bound at construction:

```java
writer.writeStartDocument();
writer.writeString(discriminatorKey, discriminator);   // both read from the final model
Object v0 = a0.get(value);                              // color, inherited from Shape
// ...
```

- To decode, `c2` asks the registry's `Shape` codec to decode each element. `ShapeDecoder` inherits
  `EntityDecoder.decode`/`decodeWithDiscriminator`, reads `_t`, gets `Circle`'s codec from `codecForDiscriminator`,
  and the widened `continuingDecoder` admits `CircleDecoder`. `CircleDecoder.decodeFields` then carries on from the
  field after `_t`. A late or missing `_t`, or a subtype codec that isn't admitted, takes the existing reset and
  read-ahead path (`EntityDecoder.java:100-101`, `442-464`) and decodes through whatever decoder that codec has.

## 2. What stays shared

| Concern | Where it stays | Note |
|---|---|---|
| Decode-session registration, completion, discard | new `DecodeRegistration` (§4) | generated code calls it and never touches `DecodeSession` |
| `_id`/`_t` lead-in pass and subtype handoff | `EntityDecoder.decode`, `decodeWithDiscriminator`, `continuingDecoder` | inherited; the generated part starts at `decodeFields` |
| Reordered fields, id read ahead, compound ids, `peekId` | `DecodeRegistration` and `EntityDecoder` helpers | `EntityDecoder.java:189-210`, `256-342`, `479-527` |
| Schema drift (mark, then fall back to `Object` + `Conversions`) | `GeneratedEntityDecoder.decodeMarked` | the same code as `EntityDecoder.java:380-391`, moved into a static helper both call |
| References, lazy references | `ReferenceCodec` in the plan | the slot's codec, called like any other |
| Embedded entities, collections, maps | the plan's codecs | each embedded entity uses its own codec, generated or not |
| Merge | `MergingEncoder` | built on the `MorphiaCodec` and uses `EntityEncoder`'s hooks, never the installed encoder |
| Refresh | anonymous `MorphiaCodec`/`EntityDecoder` in `getRefreshCodec` | reuses the plan only |
| Lifecycle | `LifecycleEncoder`/`LifecycleDecoder` | until #4745 (§6) |
| Customized codecs | `MorphiaCodec`/`EntityDecoder` subclasses, other `CodecProvider`s | never generated or admitted |

## 3. Admitting generated decoders in the subtype handoff

The check at `EntityDecoder.java:114-121` becomes:

```java
boolean continues = decoder.getClass() == EntityDecoder.class
        || decoder instanceof GeneratedEntityDecoder<?>
        || decoder.getClass() == LifecycleDecoder.class && !((LifecycleDecoder<?>) decoder).needsDocument();
```

The codec still has to be exactly `MorphiaCodec`, which generated codecs are, since only the decoder is generated.
`GeneratedEntityDecoder` is abstract and `@MorphiaInternal`. It makes `decode`, `decodeFields`, `continuesAfter`
and `getInstanceCreator` final, so no subclass can change what the handoff bypasses or calls, and only the generator subclasses it. So admitting it is as safe as admitting the exact
`EntityDecoder` class: the continuation semantics live in the base class. Refresh's anonymous `EntityDecoder`, test
codecs like `TestDecodeOrder.CountingCodec`, and any other subclass keep today's behavior. `continuesAfter` keeps
`EntityDecoder`'s rule (`EntityDecoder.java:133-135`), because the generated loop handles an id later in the
document the same way.

A `LifecycleDecoder` base that reads the leading fields decodes a subtype with its own `decode` and the subtype's
plan (`LifecycleDecoder.java:127`, `155`, `203`), never calling the subtype's decoder. A generated subtype reached
that way is bypassed entirely and decoded by the shared path. That is today's behavior, and #4745 removes it.

`GeneratedEntityEncoder` needs no admission. The encoder handoff already dispatches through
`codecForSubtype(...).encode`.

## 4. Shared decode-session coordinator (#4819 step 2)

`EntityDecoder.decodeFields` and `LifecycleDecoder.decode` each implement a version of the registration protocol,
and the two versions differ:

| | `EntityDecoder` | `LifecycleDecoder` |
|---|---|---|
| Finding the key | `readKey`/`scanForId` mid-stream, no entity-id guard (`EntityDecoder.java:189-210`) | read up front: `peekId(..., false)`, `document.get`, or the id read before `_t` (`LifecycleDecoder.java:222-231`) |
| Constructor path | `registerConstructing`; `complete` in the `finally` (drops the marker), then `register` the built instance under the stored key (`EntityDecoder.java:215-232`) | `registerConstructing`, `registerInFlight` once built, then the callbacks, then `complete` (`LifecycleDecoder.java:244-284`) |
| Boundary | properties only | properties and both callbacks |

Step 2 moves both into one owner, `DecodeRegistration` in `dev.morphia.mapping.codec.pojo` (next to its callers, so the `EntityDecoder` statics it absorbs, `readsAsKey`, `defaultIdClass` and `readSimpleId`, stay package-private), **without changing either
behavior**. The registration is started in one of two modes, `STREAMING` (today's `EntityDecoder` rules) and
`CALLBACKS` (today's `LifecycleDecoder` rules), and the differences above live in the mode, not in the callers.
Generated decoders use `STREAMING`. #4745 moves lifecycle entities onto `CALLBACKS`. Whether to converge the two
modes is a separate behavior decision (Q7). The owner covers:

- **Stored-id normalization.** Keys are the id as stored, read the way references read ids: `readsAsKey`,
  `defaultIdClass`, `readSimpleId`, `ObjectCodec.forIds` (`EntityDecoder.java:256-342`). In `CALLBACKS` mode,
  `peekId` doesn't read an id that decodes as an entity, so a nested entity's callbacks don't run an extra time (`EntityDecoder.java:479-504`,
  `LifecycleDecoder.java:222-231`). The document path's key comes from `document.get(mappedName)`. When no key could
  be read ahead, the entity is registered late under its mapped id (`EntityDecoder.java:226-232`,
  `LifecycleDecoder.java:285-292`). `DecodeSession.idKey` stays in `DecodeSession`.
- **Eager cycles.** `registerInFlight` before any property when `isEagerInstanceSafe()`.
- **Rejecting cycles through constructors.** `registerConstructing`, then publishing once the instance exists
  (`LifecycleDecoder.java:265-271`). A reference back before then fails fast in `DecodeSession.lookup`.
- **Cleanup after callback failures.** One success/finally boundary around the properties and both load callbacks:
  `complete` on success, otherwise `discard`, exactly once.

API (`@MorphiaInternal`; one small object per entity decode, allocated only while a session is active). `start` and
`Mode` are package-private, used only by the base decoders; the methods generated code calls (`instance`, `built`)
are public:

```java
public final class DecodeRegistration {
    enum Mode { STREAMING, CALLBACKS }
    static DecodeRegistration start(Mode mode, @Nullable DecodeSession session, EntityModel model,
            MorphiaInstanceCreator creator, Codec<Object> idKeyCodec);
    boolean tracking();                    // session != null && model has an id
    void readAhead(@Nullable Object storedId);  // id read before _t, or by peekId; registers now
    boolean onField(String name, @Nullable PropertyModel property, BsonReader reader, DecoderContext context,
            CodecPlan plan);               // first field: registers via id-first / compound / scan-ahead; true if it consumed the value
    Object instance();                     // eager instance; registered in flight when keyed
    Object built();                        // constructor path: getInstance(); CALLBACKS publishes it in flight now,
                                           // STREAMING registers it under the stored key after finish()
    void succeeded();                      // after properties and callbacks
    void finish();                         // in finally: complete or discard, then late registration by mapped id
}
// STREAMING keeps EntityDecoder's order: finish() first (complete drops the constructing marker), then built()
// constructs and registers the instance (EntityDecoder.java:215-232). CALLBACKS calls built() inside the try,
// before the callbacks, as LifecycleDecoder does.
```

`EntityDecoder.decodeFields`, `LifecycleDecoder.decode` and `GeneratedEntityDecoder.decodeFields` all become
`start` / properties (`onField`, then each value) / callbacks / `succeeded` in a `try`, with `finish` in the
`finally`. #4745 puts its generated `@PreLoad`/`@PostLoad` calls inside that boundary and never completes or
discards entries itself, as its §4 step 5 requires.

The alternative was static helpers with the state kept in the caller's locals, which allocates nothing. It was
rejected because the order and the exactly-once rules would again be spread over three implementations, the very
duplication step 2 removes. The object is ~32 B, against the 570–2,230 B of extra decode allocation A1 measured. Escape
analysis may remove it in the generated path. If PR 1's benchmark shows it matters, its fields can move into the generated
decoder's locals without changing the protocol.

## 5. Post-convention compatibility

Conventions run when the model loads, so the final model can differ from the one the build plugin saw. Because only
the shape is baked in (§1), the check is:

```
shape(final model) == __codecShape
  shape = slots=<n>;id=<slot|->;loadOnly=<sorted slots>;discriminator=<bool>;creator=<eager|constructor>
```

It runs in the `GeneratedEntityEncoder`/`GeneratedEntityDecoder` constructor, once per codec, which means once per
datastore and entity.

- **Kotlin delegated properties:** renames, accessor swaps and `isFinal` changes keep slot and order
  (`EntityModel.java:189-212`), and all three are read at construction, so a codec generated before the convention ran (an AOT codec, once that
  deferred work lands, or a runtime codec cached for the same shape) still applies. The
  `ReadWritePropertyAccessor` sits behind the slot's own call site.
- **A convention that adds, removes or reorders properties, or changes the id or `@LoadOnly`:** the shape differs.
  A cached or AOT codec for the old shape is rejected, and the codec is generated at runtime from the final model.
- **The creator kind** depends on the final model's constructors and is part of the shape.

The decisive test is whether a convention changes anything that is baked in. §1's table lists everything that is,
and step 3 adds a test that fails if the generator bakes in something the shape doesn't cover.

## 6. Lifecycle until and after #4745

Until #4745, `MorphiaCodecProvider` installs a generated encoder only when `runsLifecycle(model, PrePersist,
PostPersist)` is false, and a generated decoder only when `runsLifecycle(model, PreLoad, PostLoad)` is false
(`MorphiaCodecProvider.java:92-99`). Otherwise the shared lifecycle codec stays. So a configured global listener that
applies to every type keeps every entity on the shared path for that direction, the case `ListenerBenchmark`
measures. LIFECYCLE's 2.37× gap is #4745's to recover.

Where #4745 plugs in:

- **Encoder:** `encodeEntity` gains the `@PrePersist` calls before the id is read and the `@PostPersist` calls after
  `writeEndDocument`, both emitted from the resolved chain (#4745 §1/B1). When the chain needs the `Document`, the
  shared base runs a document path like `LifecycleEncoder.java:63-71` around the generated `encodeEntity`.
  `encode` already hands subtypes off before anything runs, so callbacks can't run twice.
- **Decoder:** `@PreLoad` goes after `registration.instance()` for eager creators, and after
  `registration.built()` for constructor creators. `@PostLoad` goes before `registration.succeeded()`. All of them
  run inside the coordinator's boundary. A load chain that needs the document makes the generated decoder decline
  the continuation (`continuesAfter` returns false), and the shared base reads the document, as `LifecycleDecoder`
  does.
- **Codec key (B2):** the shape is the codec key. #4745 §2 adds the canonical listener description and the lifecycle
  metadata to it: `__codecShape` becomes `shape + ";lifecycle=" + digest(description)`, `__codecFormat` is bumped,
  and the runtime cache key in §7 is extended the same way. #4745 §2 also proposes including the model's generation
  key. Under this design that isn't needed: the bytecode doesn't depend on naming, discriminator or discovery
  settings beyond what the shape captures, and those values are read from the final model. Leaving it out lets
  configurations with custom strategies share codecs. If #4745's generator bakes in anything config-dependent, it
  must add that to the key.
- Listener instances, as #4745 §3 asks, come into the constructor through the `MorphiaCodec` and its datastore,
  never through static state. This design already binds everything per instance.

## 7. Selection, runtime generation and AOT artifacts

**Selection.** `MorphiaCodecProvider.get`, after building the `MorphiaCodec`, asks the mapper for generated
encoder and decoder factories when the mapper is a `CritterMapper`. This covers every entity a `CritterMapper` maps,
including models that fell back to reflection. The codec needs only the final model, so that fallback doesn't
matter (Q2). `ReflectiveMapper` keeps the shared codecs. `getRefreshCodec` and merge don't change.
`MorphiaCodecProvider` subclasses that override `get` are unaffected.

**Order, per entity type and codec direction.** AOT codecs are deferred (Q1), so until that work lands the
order is runtime, then shared; step 1 below describes the AOT lookup for when it does.

1. **AOT (deferred).** Look up `<critterPackage>.<Simple>Encoder`/`Decoder` through the entity's loader, cached per class in a
   `ClassValue` like `PREGENERATED` (`CritterMapper.java:73-101`). Accept it only if `__morphiaVersion` matches,
   `__codecFormat` equals the runtime's `CODEC_FORMAT`, and the shape matches the final model. An AOT pair has one
   fixed name per entity, so there is only one shape per entity on the classpath. No build-stamp check
   is needed: generated codecs call no woven members. Accessors and instantiators reach woven code through the
   model, which has its own guard.
2. **Runtime.** Generate from the final model into the mapper's `RuntimeModels` loader. Cache in `RuntimeModels`
   under `(entity type, direction, __codecFormat, shape)`. The runtime class name carries a digest of the shape
   (`<Simple>Encoder$<digest>`): `CritterClassLoader` hands back a class it already defined under the same name, so
   two shapes of one entity in one loader would otherwise collide. The shape covers everything the bytecode depends on, so
   two mappers sharing a `RuntimeModels` can't reuse incompatible classes. #4745 extends the key (§6).
3. **Shared.** If generation or construction fails (`LinkageError`, `ShapeMismatch`, any exception), use
   `EntityEncoder`/`EntityDecoder`. Log once per entity and reason, as `ignored()` does
   (`CritterMapper.java:107-110`). A rejected AOT artifact logs once at `warn`, naming the reason. Falling to the
   shared codec also logs at `warn`.

**Build plugin (deferred, Q1).** `CritterGenerator.generate(type, loader, false)` emits property generators and the model's
bytecode, not a finished `EntityModel`: conventions run only when a model is instantiated
(`CritterEntityModel.java:177-179`). To get the shape and the creator kind, the plugin instantiates the model it
just generated, against a new `ReflectiveMapper` built over a throwaway loader (described next), as `tryRuntimeGeneration` does at runtime (`CritterMapper.java:316-318`).
It must not do that in the output `CritterClassLoader`: `findClass` removes a class's bytes from that loader's
definitions when it defines it (`CritterClassLoader.java:83`), and `CritterProcessor.writeGeneratedClasses` writes
only the definitions left (`CritterProcessor.kt:125-140`), so the instantiated models and their support classes
would be missing from the output. The plugin instead copies the definitions (`getTypeDefinitions()` returns a
copy) into a throwaway `CritterClassLoader`, builds a separate `ReflectiveMapper` over it, and instantiates there;
the existing mapper (`CritterProcessor.kt:26`) is bound to the output loader and must not be used for this. The output loader is never asked to define
anything, and an invoker IT asserts that every generated model class is still written. That runs whatever conventions are on the
plugin's classpath and gives the build-time final model, from which the codec pair is emitted. If instantiating it
fails in the plugin, no AOT codec is written for that entity, and runtime generation covers it. Conventions that
differ at runtime are caught by the shape check. Whether the plugin can instantiate every model it emits is the AOT
work's main risk.

**Format marker.** `__codecFormat` is an `int` constant on each generated codec. It is bumped whenever the contract
between generated code and `GeneratedEntityEncoder`/`GeneratedEntityDecoder`/`DecodeRegistration` changes, so the
snapshot builds of one version that `__morphiaVersion` can't tell apart are rejected too. Codecs that lack the
constant, from a critter-maven run before this design, aren't found by name in the first place. If a type has the
name but not the constant, it is rejected with "generated by an earlier version of the critter plugin".

## 8. Test strategy

Verify every step with `-Dmorphia.mapper=critter` first, then `reflection`.

- **Differential harness (`CodecHarnessTest`).** It already compares reflection with critter and pins golden BSON.
  Once critter selects generated codecs, critter vs reflection *is* generated vs shared. Add:
  - an assertion in every critter case that the codec in use has a `GeneratedEntityEncoder`/
    `GeneratedEntityDecoder` wherever §6 allows one. A list of the cases expected to stay shared (lifecycle, refresh)
    is part of the test, so a silent fallback fails it;
  - a critter run with generated codecs switched off through the internal `morphia.internal.generatedCodecs=false`
    system property (Q4), so a
    divergence can be traced to codec generation rather than to the critter models;
  - foreign documents for each fallback: reordered fields, an id after properties, an id under an `@AlsoLoad`
    name, a compound id, a late or missing `_t`, `_t` stored as non-string or null, schema drift for a direct and a
    marked type, `@AlsoLoad` names, ignored finals (and, with the deferred AOT work, an AOT codec built under a
    different `ignoreFinals` setting than the runtime's), and a slot with no resolved codec. The known drifted-document divergence (#4451) stays as it is.
- **Shape tests.** A convention that adds or renames a property (a rename should pass, an addition should fail and
  regenerate at runtime). With the deferred AOT work, an AOT artifact with a wrong `__codecFormat` or `__morphiaVersion`. A generator check that
  every input the emitted bytecode reads is covered by the shape. A bytecode check that no generated encoder calls
  `encodeWithChildContext` (PR 2) and no generated decoder calls `decodeWithChildContext` (PR 3), so codec calls
  keep their per-slot call sites (§1).
- **Handoff tests** (extend `TestDecodeOrder`): a generated base with a generated subtype, with a shared
  (`LifecycleDecoder`) subtype, and with a custom `MorphiaCodec` subclass subtype, which must not continue. A
  shared lifecycle base with a generated subtype.
- **Integration (beyond the harness):**
  - Kotlin: the `kotlin` module's delegated-property entities, encoded and decoded with the runtime-generated codec
    in use (`TestKotlinMapping`), and with the AOT codec once that lands (`critter/src/it/kotlin-entities` gains a
    verify step).
  - Refresh (`TestRefreshCodec`): refreshing an entity whose regular codec is generated gives the same results, and
    the refresh codec stays shared.
  - References (`TestReferences` and friends): eager cycles, constructor-cycle rejection, deduplication. Identity
    across boundaries: the same document reached twice within one decode gives one instance. Separate `find`s, a
    `startSession()` datastore and a `new MorphiaDatastore(ds)` copy each get their own instances. Reference codecs
    fetch through their own datastore (`TestDatastoreCopies`).
  - Merge (`merge` with `unsetMissing`): the `$set`/`$unset` updates match the shared encoder's for the same entity.
  - Lifecycle (`TestLifecycleStreaming`): entities with callbacks still get the lifecycle codecs, and mixed
    hierarchies (a lifecycle base with generated subtypes, and the reverse) run each callback once.
- **AOT (deferred, Q1).** CI's critter AOT job runs the harness and the integration tests against plugin-generated codecs, and
  asserts that the AOT class, not a runtime one, is in use.
- **Benchmarks (step 6).** Re-run `CodecCeilingBenchmark` and `MixedCodecCeilingBenchmark` (from #4818) and the full
  suite with the same machine, JVM and settings as `a1-4d75f5c70ac`, on a quiet machine. Record the results in
  `benchmarks/results/<step>-<sha>/` with the share of each row's gap that was recovered. Startup needs a new
  measurement: `MappingBenchmark` only maps models, and `DatastoreBenchmark` resolves its codecs during setup. PR 2 adds a
  single-shot, fresh-fork benchmark of the first encode and decode per entity, with runtime generation and with
  shared codecs (and AOT codecs once they exist). PR 2 covers the first encode and PR 3 adds the first decode. Its numbers decide whether the deferred AOT work
  is needed.
- **Design-shaped ceiling (PR 0).** `HandwrittenCodecs` bakes names, writes primitives directly, switches on
  strings and calls nested codecs statically, all of which §1 defers, so A1's ceiling bounds a different design.
  PR 0 adds a `designed` variant to `CodecCeilingBenchmark`/`MixedCodecCeilingBenchmark`: hand-written encoders
  shaped like §1's renderings (final per-slot `PropertyAccessor`/`Codec` fields bound from the model, direct codec
  calls), installed on Morphia's codecs through `setEncoder`. Its gap to `critter` is what generated encoders can be
  expected to recover, and it is the bar the gates in §9 are read against. It covers encode only: a design-shaped
  decoder needs PR 1's registration and PR 3's handoff admission, so decode is first measured by PR 3 itself.

## 9. PR breakdown (#4819 steps 2–6)

**Every PR that changes what critter generates includes, in its description, a Java source rendering of the
generated classes for a representative entity** (at least a simple entity, plus a polymorphic or embedded case when
the change touches them). When existing output changes, it shows both before and after. Reviewing the rendering is
easier than reviewing the Class-File API code that emits it.

| PR | Step | Content | Size (lines, incl. tests) | Depends on |
|---|---|---|---|---|
| 0 | — | `designed` encode ceiling variant (§8) and its results (#4825). If `designed` itself is not at least a third of the way from `critter` to `handwritten` on the encode rows, this design can't pass PR 2's gate: revisit §1 before PR 2. | 250–400, plus JSON | #4818 |
| 1 | 2 | `DecodeRegistration` with its two modes. `EntityDecoder.decodeFields` and `LifecycleDecoder.decode` rewritten on it; `decodeMarked` extracted. No behavior change; the harness and `TestDecodeOrder`/`TestLifecycleStreaming` unchanged and passing. `CodecBenchmark` decode rows (both mappers) show no time or allocation regression. | 500–800 | — |
| 2 | 3 | `GeneratedEntityEncoder`, shape computation and check, runtime encoder generation and the `RuntimeModels` cache, provider selection behind the internal switch (off by default). Harness and shape tests (including the no-`encodeWithChildContext` check) with the switch on. First-use benchmark (§8), encode side. Rendering: `SimpleEntity`, `Circle`. | 900–1,300 | 0 (can go in parallel with PR 1) |
| 3 | 4 | `GeneratedEntityDecoder`, runtime decoder generation, the `continuingDecoder` admission, eager and constructor creation, fallback cases. Handoff tests and the no-`decodeWithChildContext` check. First-use benchmark, decode side. Rendering: `SimpleEntity`, `Drawing`/`Circle`, a constructor-mapped entity. Decode gate: ceiling benchmarks with the switch on, time and allocation. | 1,300–1,800 | 1, 2 |
| 4 | 5a | Switch generated codecs on by default for critter. The "generated codec is in use" assertions across the harness and suites, integration tests (Kotlin runtime, refresh, references and identity, merge, mixed lifecycle hierarchies), fallback logging. | 700–1,000 | 3 |
| 5 | 5b | **Deferred (Q1)** until the first-use benchmark shows runtime generation costs too much. Build plugin emits codecs (through a throwaway loader, §7); `__codecFormat`/`__codecShape`; AOT lookup and guard; invoker ITs (`generation-test`, `kotlin-entities`) and the CI AOT job asserting AOT codecs are used. Rendering of the emitted AOT classes. | 500–800 | 3 (ahead of PR 4 if first use is too slow) |
| 6 | 6 | Benchmark re-run and results README; update the game plan with the recovered share. | small code, large JSON | 4; #4818 merged |

**PR 0 result (#4825, 2026-12-13): the gate failed.** `designed` recovers 20% (SIMPLE), 19% (NESTED) and 17%
(POLYMORPHIC) of the `critter` → `handwritten` encode gap, and 23% of the mixed one. Per-slot call sites and direct
codec calls are worth about 10% of encode time. So §1 is to be revisited before PR 2, which waits until it is. The
candidates are what §1 now defers or keeps: boxed accessors and codec calls for scalar slots (a first profile
charges most SIMPLE time to the generated accessors), per-value `shouldSerialize`, names written apart from values,
the `encodesDirectly` check, and the `MorphiaCodec` hop per nested entity. PR 1 doesn't depend on §1 and can
proceed.

Total without the deferred PR 5: 6 PRs, about 3.6–5.3k lines without the benchmark JSON, in line with #4819's
3–5k estimate. Decode is the largest piece. PR 0 sets the expectation before any generator is written. After PR 2,
check the gate with a `CodecCeilingBenchmark` run on the encode rows the design generates: SIMPLE, NESTED and
POLYMORPHIC. LIFECYCLE stays on the shared lifecycle codecs until #4745 (§6), so it is reported but not gated, and
the mixed rows, which include LIFECYCLE, are reported with that share noted. PR 0's check uses the same rows. The stop rule uses the `critter` →
`handwritten` gap: if the generated encoder recovers under a third of it, stop and revisit §1 (e.g. baking names,
direct primitive writes) before PR 3. The `designed` row doesn't change that rule; it says why a shortfall
happened. Close to `designed` but short of the gate means the design is the limit; well short of `designed` means
the generator emits worse code than the hand-written equivalent, which is fixed in PR 2. PR 3's gate
runs all of `CodecCeilingBenchmark` and `MixedCodecCeilingBenchmark`, encode and decode, time and allocation, plus
the first-use benchmark from §8. PR 4 doesn't switch generated codecs on by default unless every steady-state row,
LIFECYCLE and mixed included, is at least no worse than the shared path. First use is judged separately: if
runtime generation makes it too slow, the deferred AOT work (PR 5) is taken up and lands before PR 4. PR 6 is then the final full-suite record, not the first look. From PR 4 on, any behavior change to the shared codecs needs a matching generator change, and the harness
enforces it.

## Options considered

- **Generate a `MorphiaCodec` subclass instead of an encoder/decoder pair.** One less call per document, but every
  exact-class check and `MorphiaCodec` cast (merge, refresh, `continuingDecoder`, `LifecycleDecoder.codecFor`) would
  need changing, and refresh would need its own generated variant. Rejected. The extra call is monomorphic.
- **Bake names, codecs' classes and serialization flags into bytecode.** That would need the model's generation key
  plus every configuration input in the key, and Kotlin entities would always fall back. The measured gap is
  dispatch, which per-slot call sites remove without baking these in. Deferred until measured.
- **Copy the session state machine into each generated decoder.** Rejected, for the reasons #4745 gives.

## Settled questions (2026-12-13)

The first draft's open questions, as the maintainer settled them. The body cites them as Q1–Q7, apart from the
numbered summary at the top.

- **Q1.** **AOT codecs are deferred.** Runtime codec generation needs no special access (§1), so AOT codecs only save
   generation time at first use, and the plugin needs the throwaway-loader mechanism in §7. PR 5 waits for the
   first-use benchmark (§8): it is taken up only if runtime generation measurably costs too much.
- **Q2.** **Generated codecs cover critter entities whose model fell back to reflection.** The codec needs only the final
   model.
- **Q3.** **Name dispatch stays `model.getProperty(name)` plus a slot switch.** A baked string `switch` would tie the
   bytecode to naming settings and put Kotlin's renamed properties off the generated path. Revisit after PR 3's
   numbers.
- **Q4.** **The off switch is the internal system property `morphia.internal.generatedCodecs`** (default on once PR 4
   lands, off before), read by the critter codec selection. It is undocumented and not a `MorphiaConfig` setting,
   so it adds no public API, but unlike a test-only hook it lets a user step around a generated-codec bug.
- **Q5.** **The codec key leaves out the model generation key** (§6). The shape covers what the bytecode depends on, and
   step 3's test that fails when the generator bakes in something the shape doesn't cover is the safety net.
- **Q6.** **The gate thresholds stand** (§9), read against PR 0's `designed` ceiling as well as the hand-written one, with
   direct codec calls (§1) in place, so the gate isn't the first measurement of the approach. The stop rule
   stays on the `critter` → `handwritten` gap; `designed` diagnoses a shortfall.
- **Q7.** **The two registration modes stay separate in #4819.** Converging them changes behavior; it gets its own issue
   after #4745 moves lifecycle entities onto `CALLBACKS`.
