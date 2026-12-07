# Critter criteria classes: what the old generator did

This describes the criteria generator in the retired standalone critter repo (`MorphiaOrg/critter`, module
`generator`), as a baseline for redesigning it in this repo. It records behavior, including the accidental parts; it
does not propose anything. The redesign lives in [critter-criteria.md](critter-criteria.md), and ships as an
experimental API.

Sources read (paths relative to the old repo, as of its unpublished `graven` branch at `d22d46e`, the last state of
the generator; published revisions differ in places, such as the hand-written `regex` handler):

| File | Role |
|------|------|
| `generator/.../java/JavaCriteriaBuilder.kt` | Emits Java criteria classes |
| `generator/.../kotlin/KotlinCriteriaBuilder.kt` | Emits Kotlin criteria classes |
| `generator/.../FilterSieve.kt`, `UpdateSieve.kt`, `OperationGenerator.kt` | Choose and emit the operator methods |
| `generator/.../java/JavaContext.kt`, `CritterType.kt`, `types/CritterClass.kt` | Java source model |
| `generator/.../java/extensions/PropertySourceExtensions.kt` | Mapped name, type classification |
| `tests/maven/java/.../JavaCriteriaTest.java` and its generated output | How it was used |

In this repo the feature is a stub: `critter/spec.md` specifies a `critter:generate-criteria` mojo, and
`CritterSourceProcessor.processEntity` is a TODO.

## What a user got

For every concrete entity, a `<Entity>Criteria` class with one static method per property. The methods chain the way
a dotted path reads, and the end of the chain offers the filter and update operators with the path already filled in:

```java
datastore.find(Invoice.class)
    .filter(InvoiceCriteria.orderDate().lte(cutoff),
            InvoiceCriteria.addresses().city().eq("Chicago"));

query.update(PersonCriteria.age().inc());

new FindOptions().sort(ascending(InvoiceCriteria.addresses().city().path()));   // "addresses.city"
datastore.find(Invoice.class).filter(eq(InvoiceCriteria.id, id));               // constant: "_id"
```

Renaming or removing a property changes the generated class, so stale queries stop compiling.

## Pipeline

1. **Scan.** `JavaContext.scan` walks the source directories and parses every `.java` file with Roaster, keeping
   top-level classes and interfaces keyed by qualified name. Kotlin sources go through a KSP processor instead.
2. **Select entities.** A type is an entity if it, a superclass, or an interface it implements carries one of
   `Mapper.MAPPING_ANNOTATIONS` (then `@Entity` and `@Embedded`). Only types found in the scan are known: anything
   that comes from a dependency jar is invisible.
3. **Emit.** `JavaCriteriaBuilder.build` writes one file per non-abstract entity to
   `<outputDirectory>/<package>/<Entity>Criteria.java`. The package is the `criteriaPackage` option if set, otherwise
   the entity's package plus `.criteria`.
4. **Compile.** The Maven or Gradle plugin adds the output directory as a source root.

Documented options: `criteriaPackage`, `force`, `format`, `outputType`. Only `criteriaPackage` shaped the Java
criteria output. `force` and `outputType` are declared by the plugins but never consulted (the Maven plugin marks
`outputType` deprecated and always runs the Java generator), the criteria writer does not format, and the KSP
processor ignores its options, so Kotlin output always used `<entity package>.criteria`.

## Shape of a generated Java class

For `Address { @Property("c") String city; String state; String zip; }`:

```java
public final class AddressCriteria {
    private static final AddressCriteriaImpl instance = new AddressCriteriaImpl();
    public static final String city = "c";            // mapped name
    public static final String state = "state";
    public static final String zip = "zip";

    private static String extendPath(String path, String addition) { ... }  // joins with "."

    public static CityFieldCriteria city() { return instance.city(); }
    ...

    public static final class AddressCriteriaImpl {   // a position in a path
        private final String path;                    // null at the root
        AddressCriteriaImpl() { ... }
        AddressCriteriaImpl(String fieldName) { ... }
        public CityFieldCriteria city() { return new CityFieldCriteria(extendPath(path, "city")); }  // Java name
        public String path() { return path; }
    }

    public static final class CityFieldCriteria {     // the end of a path
        CityFieldCriteria(String path) { ... }
        public Filter eq(Object val) { return Filters.eq(path, val); }
        public Filter exists() { ... }
        public RegexFilter regex(String pattern) { ... }
        public UpdateOperator set(Object value) { return UpdateOperators.set(path, value); }
        ...
        public String path() { return path; }
    }
}
```

Three kinds of thing are generated:

- **The outer class** `<Entity>Criteria`: static entry points, one `String` constant per property, and a shared
  root instance of the impl.
- **`<Entity>CriteriaImpl`**: a node in a path. It holds the path so far and has one method per property. It is what
  a property of that entity type returns, constructed with the path to that property, which is how chains nest.
- **`<Property>FieldCriteria`**: a leaf, one nested class per property, holding the full path and the operator
  methods. It has both filters and updates.

### How a property is classified

`JavaCriteriaBuilder.addField`, for each property from `allProperties()`:

| Property | Method returns | Notes |
|----------|----------------|-------|
| Annotated `@Reference` | its own `<Property>FieldCriteria` leaf | No traversal into the referenced entity |
| Type is a scanned entity | that entity's `<Type>CriteriaImpl` at the extended path | No leaf is generated, so the property itself has no operators |
| Anything else | its own `<Property>FieldCriteria` leaf | |

"Type" here is `concreteType()`: the last type argument if there is one, otherwise the declared type. So
`List<Address>` is treated as `Address`, and the chain `addresses().city()` yields `addresses.city` with no index or
positional step.

### Properties and inheritance

`CritterClass.allProperties()` is the superclass's properties (recursively, for superclasses found in the scan)
followed by the class's own Roaster properties, minus static, `transient`, and `@Transient` ones. Interfaces
contribute annotations but no properties.

Abstract classes get no criteria class. Each concrete class gets a flat, self-contained one that repeats the
inherited properties: `Person extends AbstractPerson` yields `PersonCriteria.age()` and no `AbstractPersonCriteria`.
The entity hierarchy is flattened, not mirrored, and there is no relationship between the criteria classes of a
parent and its subtypes.

### Names

- **Constants** hold the mapped name: `"_id"` for `@Id`, the literal text of `@Property`'s value if present,
  otherwise the Java name. The configured `NamingStrategy` is not consulted.
- **Paths** are built from **Java** names (`extendPath(path, "city")`, not `"c"`). The translation to stored names
  is not done by critter: it happens later, inside Morphia, when the filter, update, sort or projection resolves its
  path against the entity model (`PathTarget`). So `AddressCriteria.city().path()` is `"city"` while
  `AddressCriteria.city` is `"c"`.

### Operators

Most operator methods are not written by hand. At generation time `FilterSieve` and `UpdateSieve` reflect over
`Filters` and `UpdateOperators` (kotlin-reflect), index the static methods by name, and `OperationGenerator` emits a
forwarding method for each selected one: same name, same parameters minus the leading `String field`, same return
type, body `Filters.<name>(path, <args>)` or `UpdateOperators.<name>(path, <args>)`. A method whose first parameter
is not a `String` throws at generation time unless its enum entry overrides `handle` with a hand-written body, as
`exists`, `regex`, `addToSet`, `inc`, `dec` and `pullAll` do (and `in` and `elemMatch` for Kotlin).

Which operators a leaf gets depends on the property type:

| Group | Filters | Updates | Applies when |
|-------|---------|---------|--------------|
| common | `eq`, `ne`, `in`, `nin`, `exists`, `type` | `set`, `unset`, `rename`, `currentDate` | always |
| numeric | `gt`, `gte`, `lt`, `lte`, `mod`, `bitsAll*`, `bitsAny*` | `inc`, `dec`, `mul`, `min`, `max`, `and`, `or`, `xor` | boxed number types, `Temporal`, `Date` |
| text | `regex` | none | `String` |
| container | `all`, `elemMatch`, `size` | `addToSet`, `push`, `pull`, `pullAll`, `pop` | list and set types |
| geo | `box`, `center`, `geoWithin`, `near`, ... | none | `double[]`, `Geometry` |

Excluded on purpose: `and`, `or`, `nor`, `expr`, `where`, `text`, `comment`, `uniqueDocs`, `jsonSchema`,
`setOnInsert`, and the one-argument `set`.

Value parameters keep the types `Filters` declares, which is `Object` nearly everywhere: `city().eq(42)` compiles.

## Kotlin output

`KotlinCriteriaBuilder` emits the same idea with KotlinPoet, with a simpler shape: there is no separate impl. The
`<Entity>Criteria` class itself is the path node (`internal constructor(path: String? = null)`), its companion
object holds the constants, the root instance and the static-style entry points, and a property of entity type
returns `<Type>Criteria(path)` directly, but only when that type itself carries a Morphia annotation; an entity
recognized through an inherited annotation gets a leaf instead. Nested generic types are unwrapped all the way to the
innermost argument, where the Java builder unwraps one level. Geo operators are not attached.

## Behavior that looks accidental

Observed in the code and in the generated test output; recorded here so the redesign decides each one on purpose.

1. **Container and geo operators are not attached by type in Java output.** `isContainer()` and
   `isGeoCompatible()` test the property's *name* against the type lists, not its type. A `List<...>` leaf gets only
   the common operators (unless the property happens to be named `List` or `Set`).
2. **A property of entity type has no operators of its own.** `InvoiceCriteria.addresses()` returns
   `AddressCriteriaImpl`, which only has `city()`, `state()`, `zip()` and `path()`. `addresses` `exists`, `size`,
   `elemMatch` or `eq(address)` cannot be written as a chain; the user falls back to
   `Filters.exists(InvoiceCriteria.addresses().path())`.
3. **Paths and constants disagree** (Java names versus mapped names, above), and paths are only correct where
   Morphia translates them. Filters (including those in an aggregation `$match`), updates, sorts and projections
   do, even with validation disabled (that only stops unknown names from throwing). Aggregation expressions and
   other stage field names are sent as given, so they see the Java name.
4. **Maps.** `Map<String, Address>` is treated as `Address`, producing `map.city` with no key segment.
   `Map<String, List<Address>>` unwraps to `List` in Java (a leaf) and to `Address` in Kotlin.
5. **Cross-package entity properties.** The import for another entity's impl assumes it lives in the same criteria
   package as the current class. With the default `<entity package>.criteria` and entities in two packages, the
   output does not compile.
6. **Simple-name collisions.** With `criteriaPackage` set, two entities with the same simple name write the same
   file. A property named `path` or `instance` collides with generated members.
7. **Overloads collapse.** Operators are indexed by name, so only one overload survives unless hand-written
   (`addToSet`, `inc`, `dec`). The hand-written Java `regex` passes two methods to a call that keeps one, so
   `regex(Pattern)` is lost. Varargs come out as arrays (`type(Type[])`, `unset(String[])`).
8. **Generation depends on parameter names and on the exact shape of `Filters`/`UpdateOperators`** on the plugin's
   classpath. A new overload without a leading field name (today's `gt(Object)`, `elemMatch(Filter...)`) can win the
   by-name lookup over the wanted one and abort generation.
9. **`@Property` values are copied as source text**, so a constant reference (`@Property(Names.CITY)`) is emitted
   unqualified.
10. **Nested and inner entity classes are not scanned**, and neither are supertypes or embedded types from other
    modules; a property of such a type degrades to a leaf.
11. **`path()` on the root impl returns `null`.**
12. **Leaf classes are per property, not per type**: an entity with twenty `String` properties gets twenty identical
    nested classes (about 225 lines for the three-field `Address`).
