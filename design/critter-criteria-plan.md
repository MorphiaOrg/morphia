# Critter Criteria Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Generate, at compile time, a `<Entity>Criteria` class per mapped type whose call chains use Java property
names and end in `.path()`, which returns the stored name.

**Architecture:** One small public class family in core (`PropertyPath`) and a Java annotation processor in the
existing `morphia-critter` artifact. The processor reads the compiler's model of each mapped type, decides
properties and stored names with core's shared `DiscoveryRules`, and writes Java source through the `Filer`. Kotlin
entities reach the same processor through kapt.

**Tech Stack:** Java 17, Kotlin (the `critter/` module's language), `javax.annotation.processing`, JUnit 5,
`maven-invoker-plugin` for end-to-end tests.

**Spec:** [critter-criteria.md](critter-criteria.md). Read it before any task; this plan does not repeat its
reasoning. [critter-criteria-baseline.md](critter-criteria-baseline.md) describes the old generator.

**This file is temporary.** Its last task deletes it. The design doc stays.

## Global Constraints

- Everything is experimental: `@MorphiaExperimental(Experiment.CRITERIA)` and the `@morphia.experimental` javadoc
  tag on every public type this plan adds to core, and the annotation plus a javadoc sentence on every generated
  class.
- Generated code refers only to public Morphia API, by fully qualified name (no imports).
- Accessors carry Java property names; path strings carry stored names.
- The processor asks to see every type (`*`) and `process` always returns `false`.
- Processor options are `morphia.propertyNaming` and `morphia.propertyDiscovery`; the config-file keys are
  `morphia.property-naming` and `morphia.property-discovery` in `META-INF/morphia-config.properties`.
- No operators, no `String` constants, no Kotlin output, no Gradle plugin (spec non-goals and D6, D7).
- New public javadoc carries `@since 3.0`.
- Repo rules (`AGENTS.md`): run `./mvnw spotless:apply` after changes; run core mapper tests once with
  `-Dmorphia.mapper=critter` and once with `-Dmorphia.mapper=reflection`, critter first; `graphify update .` after
  modifying code; local review rounds before pushing; every PR gets milestone `3.0.0`; no agent attribution.
- Build order: `./mvnw install -pl :morphia-core -am -DskipTests -Ddeploy.skip=true` before working in `critter/`.

## Pull requests

Small PRs, in this order. Do not start one until the previous is reviewed, unless told to stack them.

| PR | Tasks | Contents |
|----|-------|----------|
| 1 | 1–2 | Core: shared `@IdField` rule, `Experiment.CRITERIA`, `PropertyPath` family |
| 2 | 3–7 | Processor for flat entities, invoker tests, stub mojo removed |
| 3 | 8–11 | Containers, inheritance and generics, stand-ins and cross-module linking, parity test |
| 4 | 12 | Kotlin through kapt |
| 5 | 13 | Docs (in `MorphiaOrg/morphia-docs`, cross-linked with PRs 2–4) |
| 6 | 14 | Delete this plan |

## Review Focus

Conditions the spec implies but does not spell out, most likely first. Each has a test in the task named.

1. **A self-referential entity** (`Category { List<Category> children; }`) must not recurse in the processor, and
   `children().children().name().path()` must be `"children.children.name"`. Task 8.
2. **Mapped types in different packages that refer to each other** must produce classes that compile. Task 6.
3. **Other processors and later rounds.** When another processor generates a source in round one, this processor
   runs again; it must not write a class twice, and must not treat its own generated classes as entities. Task 6.
4. **A property whose type is a mapped type from a dependency that has no criteria class** must become a plain
   `PropertyPath` and the build must pass. Task 10.
5. **A map key or filter identifier that would corrupt the path** (`key("a.b")`, `at(-1)`, `filtered("1x")`) must be
   rejected with `IllegalArgumentException`, not emitted. Task 2.

## File structure

```
annotations/src/main/java/dev/morphia/annotations/internal/Experiment.java      modify: add CRITERIA
core/src/main/java/dev/morphia/mapping/conventions/DiscoveryRules.java          modify: idFieldProperty
core/src/main/java/dev/morphia/mapping/conventions/ConfigureProperties.java     modify: use it
core/src/main/java/dev/morphia/critter/parser/PropertyFinder.java               modify: use it
core/src/main/java/dev/morphia/criteria/{PropertyPath,ListPropertyPath,MapPropertyPath,package-info}.java   create
core/src/test/java/dev/morphia/criteria/TestPropertyPath.java                   create

critter/pom.xml                                                                 modify: proc none; drop Roaster
critter/src/main/resources/META-INF/services/javax.annotation.processing.Processor   create
critter/src/main/kotlin/dev/morphia/critter/criteria/
    CriteriaProcessor.kt     entry point: rounds, diagnostics, writes files
    CriteriaConfig.kt        naming strategy and discovery mode from options and the config file
    Names.kt                 accessor and class names, reserved words
    Hierarchy.kt             which types are mapped; type-level annotations through the hierarchy
    PropertyReader.kt        a mapped type's properties, stored names and shapes
    CriteriaWriter.kt        model -> Java source text
critter/src/test/kotlin/dev/morphia/critter/criteria/
    Compilation.kt           test helper: compile sources with the processor, call accessor chains
    *Test.kt                 one per unit above, plus CriteriaParityTest.kt
critter/src/it/{criteria-java,criteria-stale,criteria-kotlin}/                  create: invoker projects
critter/src/main/kotlin/dev/morphia/critter/maven/{CritterSourcesMojo,CritterSourceProcessor}.kt   delete
critter/src/test/kotlin/dev/morphia/critter/maven/CritterSourceProcessorTest.kt                    delete
critter/spec.md                                                                 modify: drop "Sources Mojo"
```

---

### Task 1: Share the `@IdField` rule

Both mappers repeat "an `@IdField` names the id property unless a property is annotated `@Id`, and fails if it names
none". The processor needs the same rule, so it moves into `DiscoveryRules`.

**Files:**
- Modify: `core/src/main/java/dev/morphia/mapping/conventions/DiscoveryRules.java`
- Modify: `core/src/main/java/dev/morphia/mapping/conventions/ConfigureProperties.java` (the `IdField` block in `apply`)
- Modify: `core/src/main/java/dev/morphia/critter/parser/PropertyFinder.java` (`checkIdField`)
- Test: `core/src/test/java/dev/morphia/mapping/conventions/TestDiscoveryRules.java`

**Interfaces:**
- Produces: `DiscoveryRules.idFieldProperty(@Nullable IdField idField, boolean explicitId, Collection<String>
  propertyNames, String typeName)` returning `@Nullable String`: `null` when `idField` is null or `explicitId`;
  the named property otherwise; throws `MappingException("@IdField(\"%s\") on %s doesn't name a property")` when
  the name is not in `propertyNames`.

- [ ] **Step 1: Write the failing tests** in `TestDiscoveryRules`

```java
@IdField("key")
private static class Keyed {
}

@Test
void idFieldNamesTheIdProperty() {
    IdField idField = Keyed.class.getAnnotation(IdField.class);
    assertEquals("key", DiscoveryRules.idFieldProperty(idField, false, List.of("key", "name"), "Thing"));
    assertNull(DiscoveryRules.idFieldProperty(idField, true, List.of("key"), "Thing"));
    assertNull(DiscoveryRules.idFieldProperty(null, false, List.of("key"), "Thing"));
    MappingException e = assertThrows(MappingException.class,
            () -> DiscoveryRules.idFieldProperty(idField, false, List.of("name"), "Thing"));
    assertEquals("@IdField(\"key\") on Thing doesn't name a property", e.getMessage());
}
```

- [ ] **Step 2: Run it and see it fail**

Run: `./mvnw test -pl :morphia-core -Dtest="TestDiscoveryRules" -Ddeploy.skip=true`
Expected: compilation failure, `idFieldProperty` not found.

- [ ] **Step 3: Implement `idFieldProperty` and call it from both mappers.** `ConfigureProperties` and
  `PropertyFinder.checkIdField` keep their surrounding logic and drop their own copies of the check and message.

- [ ] **Step 4: Run the rule's test and the mapper suites under both mappers**

Run: `./mvnw test -pl :morphia-core -Dtest="TestDiscoveryRules,TestMapperParity,TestMapping,CodecHarnessTest" -Dmorphia.mapper=critter -Ddeploy.skip=true`
then the same with `-Dmorphia.mapper=reflection`.
Expected: all pass both times.

- [ ] **Step 5: Commit** `Share the @IdField rule between the mappers`

### Task 2: `PropertyPath` in core

**Files:**
- Modify: `annotations/src/main/java/dev/morphia/annotations/internal/Experiment.java`
- Create: `core/src/main/java/dev/morphia/criteria/PropertyPath.java`, `ListPropertyPath.java`,
  `MapPropertyPath.java`, `package-info.java`
- Test: `core/src/test/java/dev/morphia/criteria/TestPropertyPath.java`

**Interfaces:**
- Produces, all `@MorphiaExperimental(Experiment.CRITERIA)`:

```java
public class PropertyPath {
    public PropertyPath(@Nullable String path);       // null or "" is the document root
    public final String path();                       // "" at the root, never null
    @Override public final String toString();         // path()
    protected final String child(String segment);     // segment at the root, else path() + "." + segment
}
public class ListPropertyPath extends PropertyPath {
    public ListPropertyPath(String path);
    public PropertyPath at(int index);                 // path.index
    public PropertyPath matched();                     // path.$
    public PropertyPath each();                        // path.$[]
    public PropertyPath filtered(String identifier);   // path.$[identifier]
}
public class MapPropertyPath extends PropertyPath {
    public MapPropertyPath(String path);
    public PropertyPath key(String key);               // path.key
}
```

- `Experiment.CRITERIA`, javadoc: "Generated criteria classes and the property paths they return:
  {@code PropertyPath} and the {@code *Criteria} classes the critter annotation processor writes."
- `IllegalArgumentException` for: `at(index < 0)`; `filtered` unless the identifier matches `[a-z][a-zA-Z0-9]*`;
  `key` that is empty, contains `.`, or starts with `$`.

- [ ] **Step 1: Write the failing tests**

```java
@Test
void paths() {
    assertEquals("", new PropertyPath(null).path());
    assertEquals("a", new PropertyPath("a").toString());
    assertEquals("tags.0", new ListPropertyPath("tags").at(0).path());
    assertEquals("tags.$", new ListPropertyPath("tags").matched().path());
    assertEquals("tags.$[]", new ListPropertyPath("tags").each().path());
    assertEquals("tags.$[t]", new ListPropertyPath("tags").filtered("t").path());
    assertEquals("sites.hq", new MapPropertyPath("sites").key("hq").path());
}

@Test
void child() {
    class Node extends PropertyPath {
        Node(String path) { super(path); }
        String next(String name) { return child(name); }
    }
    assertEquals("c", new Node(null).next("c"));
    assertEquals("addresses.c", new Node("addresses").next("c"));
}

@Test
void rejectsSegmentsThatWouldCorruptThePath() {
    assertThrows(IllegalArgumentException.class, () -> new ListPropertyPath("tags").at(-1));
    assertThrows(IllegalArgumentException.class, () -> new ListPropertyPath("tags").filtered("1x"));
    assertThrows(IllegalArgumentException.class, () -> new ListPropertyPath("tags").filtered(""));
    assertThrows(IllegalArgumentException.class, () -> new MapPropertyPath("sites").key("a.b"));
    assertThrows(IllegalArgumentException.class, () -> new MapPropertyPath("sites").key(""));
    assertThrows(IllegalArgumentException.class, () -> new MapPropertyPath("sites").key("$x"));
}
```

- [ ] **Step 2: Run and see it fail**

Run: `./mvnw install -pl :morphia-annotations -DskipTests -Ddeploy.skip=true && ./mvnw test -pl :morphia-core -Dtest="TestPropertyPath" -Ddeploy.skip=true`
Expected: compilation failure.

- [ ] **Step 3: Implement the four files.** Javadoc on each public member, `@since 3.0`, `@morphia.experimental`.

- [ ] **Step 4: Run and see it pass.** Same command. Then `./mvnw spotless:apply`.

- [ ] **Step 5: Commit** `Add PropertyPath, an experimental typed field path`

Open PR 1 after local review rounds.

---

### Task 3: Processor skeleton and test helper

**Files:**
- Create: `critter/src/main/kotlin/dev/morphia/critter/criteria/CriteriaProcessor.kt`
- Create: `critter/src/main/resources/META-INF/services/javax.annotation.processing.Processor` containing
  `dev.morphia.critter.criteria.CriteriaProcessor`
- Modify: `critter/pom.xml`: `<proc>none</proc>` in the `maven-compiler-plugin` configuration, so the module does
  not run its own processor on itself or on its test fixtures
- Create: `critter/src/test/kotlin/dev/morphia/critter/criteria/Compilation.kt`
- Test: `critter/src/test/kotlin/dev/morphia/critter/criteria/CriteriaProcessorTest.kt`

**Interfaces:**
- Produces: `class CriteriaProcessor : AbstractProcessor()` with `getSupportedAnnotationTypes() = setOf("*")`,
  `getSupportedOptions() = setOf("morphia.propertyNaming", "morphia.propertyDiscovery")`,
  `getSupportedSourceVersion() = SourceVersion.latestSupported()`, and `process` returning `false`.
- Produces, for every later test:

```kotlin
/** Compiles Java sources (file name -> text) in memory with CriteriaProcessor on the processor path. */
fun compile(
    sources: Map<String, String>,
    options: List<String> = emptyList(),            // e.g. "-Amorphia.propertyNaming=snakeCase"
    resources: Map<String, String> = emptyMap(),    // class-output resources, path -> text
    processors: List<Processor> = emptyList(),      // extra processors run alongside
): Compilation

class Compilation {
    val success: Boolean
    val errors: List<String>                        // ERROR diagnostics' messages
    val warnings: List<String>
    val notes: List<String>
    val generated: Map<String, String>              // qualified class name -> generated source
    /** Calls a static accessor chain reflectively and returns path(). A step is a name or step(name, arg). */
    fun path(criteriaClass: String, vararg steps: Any): String
    fun returnType(criteriaClass: String, accessor: String): String   // qualified, $ for nesting
}
fun step(name: String, arg: Any): Any
```

  `compile` uses `ToolProvider.getSystemJavaCompiler()` with the test classpath as the compile classpath and a temp
  directory for output; `path` loads the result with a `URLClassLoader`.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test
fun `leaves unmapped classes alone and claims nothing`() {
    val seen = mutableListOf<String>()
    val spy = object : AbstractProcessor() {
        override fun getSupportedAnnotationTypes() = setOf("java.lang.Deprecated")
        override fun process(a: MutableSet<out TypeElement>, r: RoundEnvironment): Boolean {
            a.forEach { seen += it.qualifiedName.toString() }
            return false
        }
    }
    val result = compile(mapOf("a/Plain.java" to "package a; @Deprecated public class Plain { String name; }"),
        processors = listOf(spy))
    assertTrue(result.success)
    assertTrue(result.generated.isEmpty())
    assertEquals(listOf("java.lang.Deprecated"), seen)
}
```

- [ ] **Step 2: Run and see it fail**

Run: `./mvnw test -pl :morphia-critter -Dtest="CriteriaProcessorTest" -Ddeploy.skip=true -Dinvoker.skip=true`
Expected: compilation failure.

- [ ] **Step 3: Implement the processor shell, the services file, the pom change and `Compilation.kt`.**

- [ ] **Step 4: Run and see it pass.** Same command.

- [ ] **Step 5: Commit** `Add the criteria annotation processor's skeleton`

### Task 4: Names

**Files:**
- Create: `critter/src/main/kotlin/dev/morphia/critter/criteria/Names.kt`
- Test: `critter/src/test/kotlin/dev/morphia/critter/criteria/NamesTest.kt`

**Interfaces:**
- Produces:

```kotlin
class CriteriaException(message: String) : RuntimeException(message)

object Names {
    /** Names a property accessor may not take. Computed, not listed by hand, except the operator names. */
    val RESERVED: Set<String>
    /** The accessor for a property: its name, or name + "_" when reserved. */
    fun accessor(property: String, allProperties: Set<String>): String
    /** Outer.Inner -> "Outer_InnerCriteria". */
    fun criteriaClass(nestedSimpleNames: List<String>): String
}
```

- `RESERVED` is the union of: every no-argument method name of `PropertyPath` and `ListPropertyPath`, public or
  protected, including those inherited from `Object` (read by reflection, so a method added to core later is
  reserved automatically); the future operator names `exists`, `unset`, `inc`, `dec`, `pop`, `currentDate`; and
  every name for which `SourceVersion.isKeyword` is true.
- `accessor` throws `CriteriaException("Property '<p>' needs the accessor '<p>_', which is another property")` when
  the escaped name is itself in `allProperties`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test
fun accessors() {
    assertEquals("city", Names.accessor("city", setOf("city")))
    for (name in listOf("path", "matched", "each", "toString", "hashCode", "getClass", "clone",
        "exists", "unset", "inc", "dec", "pop", "currentDate", "default", "class", "new")) {
        assertEquals(name + "_", Names.accessor(name, setOf(name)), name)
    }
    for (name in listOf("at", "key", "filtered", "child", "equals")) {      // these take arguments
        assertEquals(name, Names.accessor(name, setOf(name)), name)
    }
    val e = assertThrows(CriteriaException::class.java) { Names.accessor("path", setOf("path", "path_")) }
    assertEquals("Property 'path' needs the accessor 'path_', which is another property", e.message)
}

@Test
fun classNames() {
    assertEquals("InvoiceCriteria", Names.criteriaClass(listOf("Invoice")))
    assertEquals("Outer_InnerCriteria", Names.criteriaClass(listOf("Outer", "Inner")))
}
```

- [ ] **Step 2: Run and see it fail.** `./mvnw test -pl :morphia-critter -Dtest="NamesTest" -Ddeploy.skip=true -Dinvoker.skip=true`
- [ ] **Step 3: Implement `Names.kt`.**
- [ ] **Step 4: Run and see it pass.**
- [ ] **Step 5: Commit** `Name criteria classes and accessors`

### Task 5: Configuration

**Files:**
- Create: `critter/src/main/kotlin/dev/morphia/critter/criteria/CriteriaConfig.kt`
- Test: `critter/src/test/kotlin/dev/morphia/critter/criteria/CriteriaConfigTest.kt`

**Interfaces:**
- Produces:

```kotlin
/** config: what DiscoveryRules needs. naming: the strategy as configured ("identity" by default).
 *  source: where the settings came from. Both are for the processor's note. */
class CriteriaConfig(val config: MorphiaConfig, val naming: String, val source: String)

/** resource(path) opens a resource of the compilation, or returns null; the processor backs it with the Filer. */
fun loadCriteriaConfig(options: Map<String, String>, resource: (String) -> InputStream?): CriteriaConfig
```

- Starts from `ManualMorphiaConfig.configure()`, which is defaults only; `MorphiaConfig.load()` would go looking
  for a config file through the context class loader. Reads `morphia.property-naming` and `morphia.property-discovery`
  from `META-INF/morphia-config.properties` when `resource` finds it; the options `morphia.propertyNaming` and
  `morphia.propertyDiscovery` override each one separately.
- Naming values go through `NamingStrategyConverter().convert(value)`. The converter loads a custom class through
  the thread's context class loader, which under `javac` is not the processor path's loader, so set the context
  loader to `CriteriaConfig::class.java.classLoader` around the call and restore it afterwards. Discovery is
  `fields` or `methods` (`PropertyDiscovery.FIELDS`, `METHODS`); anything else is a `CriteriaException`.
- A naming class that cannot be loaded (the converter throws `MappingException`):
  `CriteriaException("Naming strategy '<value>' is not on the annotation processor path")`.
- `source` is one of `"defaults"`, `"META-INF/morphia-config.properties"`, `"processor options"`, or
  `"META-INF/morphia-config.properties and processor options"`.

- [ ] **Step 1: Write the failing tests**

```kotlin
private val file = "morphia.property-naming=snakeCase\nmorphia.property-discovery=methods\n"
private fun resource(text: String?) = { path: String ->
    if (path == "META-INF/morphia-config.properties") text?.byteInputStream() else null
}

@Test
fun defaults() {
    val c = loadCriteriaConfig(emptyMap(), resource(null))
    assertEquals("firstName", c.config.propertyNaming().apply("firstName"))
    assertEquals(PropertyDiscovery.FIELDS, c.config.propertyDiscovery())
    assertEquals("identity", c.naming)
    assertEquals("defaults", c.source)
}

@Test
fun fileThenOptions() {
    val fromFile = loadCriteriaConfig(emptyMap(), resource(file))
    assertEquals("first_name", fromFile.config.propertyNaming().apply("firstName"))
    assertEquals(PropertyDiscovery.METHODS, fromFile.config.propertyDiscovery())
    assertEquals("snakeCase", fromFile.naming)
    assertEquals("META-INF/morphia-config.properties", fromFile.source)

    val both = loadCriteriaConfig(mapOf("morphia.propertyNaming" to "identity"), resource(file))
    assertEquals("firstName", both.config.propertyNaming().apply("firstName"))
    assertEquals(PropertyDiscovery.METHODS, both.config.propertyDiscovery())
    assertEquals("META-INF/morphia-config.properties and processor options", both.source)
}

@Test
fun unloadableStrategy() {
    val e = assertThrows(CriteriaException::class.java) {
        loadCriteriaConfig(mapOf("morphia.propertyNaming" to "com.acme.Missing"), resource(null))
    }
    assertEquals("Naming strategy 'com.acme.Missing' is not on the annotation processor path", e.message)
}
```

- [ ] **Step 2: Run and see it fail.** `-Dtest="CriteriaConfigTest"`, same flags as Task 4.
- [ ] **Step 3: Implement `CriteriaConfig.kt`.**
- [ ] **Step 4: Run and see it pass.**
- [ ] **Step 5: Commit** `Read the naming strategy and discovery mode for criteria`

### Task 6: Flat entities end to end

Scalars, references, and single embedded properties; the writer handles every shape now so later tasks only
extend the reader.

**Files:**
- Create: `critter/src/main/kotlin/dev/morphia/critter/criteria/Hierarchy.kt`, `PropertyReader.kt`,
  `CriteriaWriter.kt`
- Modify: `critter/src/main/kotlin/dev/morphia/critter/criteria/CriteriaProcessor.kt`
- Test: `CriteriaWriterTest.kt`, `FlatEntitiesTest.kt` in the test package

**Interfaces:**
- Consumes: `Names`, `loadCriteriaConfig`, `DiscoveryRules.isIgnoredField`, `accessorPairs`, `mappedName`,
  `idFieldProperty`, `compile`.
- Produces:

```kotlin
class Hierarchy(elements: Elements, types: Types) {
    /** The first type that declares the annotation among the type, its superclasses and their interfaces, in the
     *  order ClassHierarchy.annotations documents. Callers read the annotation from it, as an instance
     *  (getAnnotation) or, for members that hold classes, as a mirror. */
    fun declaring(type: TypeElement, annotation: Class<out Annotation>): TypeElement?
    /** True if Morphia maps the type: declaring() finds @Entity or @ExternalEntity. */
    fun isMapped(type: TypeElement): Boolean
}

enum class Shape { VALUE, VALUE_LIST, VALUE_MAP, ENTITY, ENTITY_LIST, ENTITY_MAP }

/** target: the criteria class to link to (qualified name), for the ENTITY shapes. */
data class CriteriaProperty(val name: String, val storedName: String, val shape: Shape, val target: String?)

data class CriteriaClass(val packageName: String, val simpleName: String, val entity: String,
                         val properties: List<CriteriaProperty>)

class PropertyReader(env: ProcessingEnvironment, config: CriteriaConfig, hierarchy: Hierarchy) {
    fun read(type: TypeElement): CriteriaClass
}

object CriteriaWriter { fun write(model: CriteriaClass): String }
```

- `CriteriaWriter.write` emits exactly this layout (shown for one property of each shape family); accessor names
  come from `Names.accessor`:

```java
package com.acme;

/**
 * Property paths for {@link com.acme.Invoice}. Generated by Morphia; experimental and subject to change.
 */
@dev.morphia.annotations.internal.MorphiaExperimental(dev.morphia.annotations.internal.Experiment.CRITERIA)
public final class InvoiceCriteria {
    private static final Node ROOT = new Node(null);

    private InvoiceCriteria() {
    }

    public static dev.morphia.criteria.PropertyPath total() {
        return ROOT.total();
    }

    public static class Node extends dev.morphia.criteria.PropertyPath {
        public Node(String path) {
            super(path);
        }

        public dev.morphia.criteria.PropertyPath total() {              // VALUE
            return new dev.morphia.criteria.PropertyPath(child("total"));
        }
        // VALUE_LIST: dev.morphia.criteria.ListPropertyPath, VALUE_MAP: dev.morphia.criteria.MapPropertyPath
        // ENTITY: <target>.Node, ENTITY_LIST: <target>.ListNode, ENTITY_MAP: <target>.MapNode
    }

    public static class ListNode extends Node {
        public ListNode(String path) {
            super(path);
        }

        public Node at(int index) {
            return new Node(new dev.morphia.criteria.ListPropertyPath(path()).at(index).path());
        }
        // matched(), each(), filtered(String identifier): same pattern
    }

    public static class MapNode extends dev.morphia.criteria.PropertyPath {
        public MapNode(String path) {
            super(path);
        }

        public Node key(String key) {
            return new Node(new dev.morphia.criteria.MapPropertyPath(path()).key(key).path());
        }
    }
}
```

- `PropertyReader.read` in this task: members of the type itself only; discovery mode from the config (fields:
  non-ignored fields; methods: `accessorPairs`); stored name from `mappedName`, with `idFieldProperty` applied
  when no property has `@Id`; a property with `@Reference` is `VALUE`; a property whose declared type is a mapped
  type in this compilation is `ENTITY` with that type's criteria class; everything else is `VALUE`.
- `CriteriaProcessor` backs `loadCriteriaConfig`'s `resource` with `Filer.getResource`, trying
  `StandardLocation.CLASS_OUTPUT` and then `CLASS_PATH`, and treating a missing file as `null`.
- `CriteriaProcessor`: in each round, collect every root type and nested type where `isMapped` is true and no
  criteria class has been written for it in this compilation; read them all; check the whole set for errors; and
  only then write. If any type in the round has an error, nothing is written in that round. Errors are reported
  through the `Messager` on the offending element, as errors, never thrown. After the first class is written, one
  `NOTE`: `Morphia criteria generation is experimental (naming: <naming>, discovery: <fields|methods>, from
  <source>)`.
- Errors: every `CriteriaException`, and the `MappingException` from `idFieldProperty`, becomes a diagnostic:
  - two mapped types producing the same criteria class: `<Class> would be generated for both <A> and <B>`;
  - an all-digit stored name: `Property '<p>' of <Type> is stored as '<n>', which MongoDB reads as an array index`;
  - a class of the generated name already in the module's sources (`Filer.createSourceFile` throws
    `FilerException`): `<Class> already exists; criteria for <Type> cannot be generated`.

- [ ] **Step 1: Write the failing tests**

`CriteriaWriterTest`: build a `CriteriaClass("com.acme", "InvoiceCriteria", "com.acme.Invoice", ...)` with one
property of each `Shape` (targets `com.acme.AddressCriteria`), write it next to a hand-written minimal
`AddressCriteria` source, compile both with `compile(...)` and no processor-generated input, and assert it compiles
and that `returnType("com.acme.InvoiceCriteria", <accessor>)` is, per shape: `dev.morphia.criteria.PropertyPath`,
`...ListPropertyPath`, `...MapPropertyPath`, `com.acme.AddressCriteria$Node`, `$ListNode`, `$MapNode`.

`FlatEntitiesTest`:

```kotlin
private val invoice = "com/acme/Invoice.java" to """
    package com.acme;
    import dev.morphia.annotations.*;
    @Entity public class Invoice {
        @Id org.bson.types.ObjectId id;
        java.time.LocalDateTime orderDate;
        @Reference Person person;
        com.acme.geo.Address billing;
        Double total;
        String path;
        transient int cached;
        static int COUNT;
    }"""
private val address = "com/acme/geo/Address.java" to """
    package com.acme.geo;
    import dev.morphia.annotations.*;
    @Entity public class Address { @Property("c") String city; com.acme.Invoice invoice; }"""
private val person = "com/acme/Person.java" to """
    package com.acme;
    import dev.morphia.annotations.*;
    @Entity public class Person { @Id String name; }"""

@Test
fun storedNamesAndChains() {
    val r = compile(mapOf(invoice, address, person))
    assertTrue(r.success, r.errors.toString())
    assertEquals("_id", r.path("com.acme.InvoiceCriteria", "id"))
    assertEquals("orderDate", r.path("com.acme.InvoiceCriteria", "orderDate"))
    assertEquals("billing.c", r.path("com.acme.InvoiceCriteria", "billing", "city"))
    assertEquals("billing.invoice.total", r.path("com.acme.InvoiceCriteria", "billing", "invoice", "total"))
    assertEquals("c", r.path("com.acme.geo.AddressCriteria", "city"))
    assertEquals("path", r.path("com.acme.InvoiceCriteria", "path_"))
    assertEquals("dev.morphia.criteria.PropertyPath", r.returnType("com.acme.InvoiceCriteria", "person"))
    assertFalse(r.generated.getValue("com.acme.InvoiceCriteria").contains("cached"))
    assertFalse(r.generated.getValue("com.acme.InvoiceCriteria").contains("COUNT"))
    assertTrue(r.notes.any {
        it == "Morphia criteria generation is experimental (naming: identity, discovery: fields, from defaults)" })
    assertTrue(r.generated.getValue("com.acme.InvoiceCriteria").contains("Experiment.CRITERIA"))
}

@Test
fun namingStrategyAndIdField() {
    val src = "a/Thing.java" to """
        package a; import dev.morphia.annotations.*;
        @Entity @IdField("legacyKey") public class Thing { String legacyKey; String firstName; }"""
    val r = compile(mapOf(src), options = listOf("-Amorphia.propertyNaming=snakeCase"))
    assertEquals("_id", r.path("a.ThingCriteria", "legacyKey"))
    assertEquals("first_name", r.path("a.ThingCriteria", "firstName"))
}

@Test
fun methodDiscovery() {
    val src = "a/Bean.java" to """
        package a; import dev.morphia.annotations.*;
        @Entity public class Bean {
            private String hidden;
            public String getDefault() { return null; } public void setDefault(String s) { }
        }"""
    val r = compile(mapOf(src), options = listOf("-Amorphia.propertyDiscovery=methods"))
    assertEquals("default", r.path("a.BeanCriteria", "default_"))
    assertFalse(r.generated.getValue("a.BeanCriteria").contains("hidden"))
}

@Test
fun emptyEntityAndRounds() {
    // another processor generates a source in round one, forcing a second round
    val generator = object : AbstractProcessor() {
        var done = false
        override fun getSupportedAnnotationTypes() = setOf("*")
        override fun process(a: MutableSet<out TypeElement>, r: RoundEnvironment): Boolean {
            if (!done) { done = true
                processingEnv.filer.createSourceFile("a.Late").openWriter().use { it.write("package a; class Late {}") } }
            return false
        }
    }
    val r = compile(mapOf("a/Empty.java" to "package a; @dev.morphia.annotations.Entity public class Empty {}"),
        processors = listOf(generator))
    assertTrue(r.success, r.errors.toString())
    assertEquals(setOf("a.EmptyCriteria"), r.generated.keys - "a.Late")
}

@Test
fun errors() {
    val digits = compile(mapOf("a/D.java" to
        """package a; import dev.morphia.annotations.*; @Entity public class D { @Property("0") String zero; }"""))
    assertEquals(listOf("Property 'zero' of a.D is stored as '0', which MongoDB reads as an array index"), digits.errors)

    val clash = compile(mapOf(
        "a/Outer.java" to "package a; public class Outer { @dev.morphia.annotations.Entity public static class Inner {} }",
        "a/Outer_Inner.java" to "package a; @dev.morphia.annotations.Entity public class Outer_Inner {}"))
    assertEquals(listOf("a.Outer_InnerCriteria would be generated for both a.Outer.Inner and a.Outer_Inner"), clash.errors)
    assertTrue(clash.generated.isEmpty())

    val exists = compile(mapOf(
        "a/Foo.java" to "package a; @dev.morphia.annotations.Entity public class Foo { String name; }",
        "a/FooCriteria.java" to "package a; public class FooCriteria {}"))
    assertEquals(listOf("a.FooCriteria already exists; criteria for a.Foo cannot be generated"), exists.errors)

    val idField = compile(mapOf("a/T.java" to
        """package a; import dev.morphia.annotations.*; @Entity @IdField("missing") public class T { String name; }"""))
    assertEquals(listOf("@IdField(\"missing\") on a.T doesn't name a property"), idField.errors)
}
```

- [ ] **Step 2: Run and see them fail.** `-Dtest="CriteriaWriterTest,FlatEntitiesTest"`.
- [ ] **Step 3: Implement `CriteriaWriter`, `Hierarchy`, `PropertyReader`, and the processor's round handling.**
  `@IdField` comes from `hierarchy.declaring(type, IdField::class.java)?.getAnnotation(IdField::class.java)`.
  Read `@Property`'s members through `AnnotationMirror`s where they hold classes; the rest can go to
  `DiscoveryRules.mappedName` as annotation instances from `Element.getAnnotation`.
- [ ] **Step 4: Run and see them pass.** Then `./mvnw spotless:apply`.
- [ ] **Step 5: Commit** `Generate criteria classes for flat entities`

### Task 7: Invoker tests; remove the stub mojo

**Files:**
- Create: `critter/src/it/criteria-java/` (`pom.xml`, `invoker.properties`, `verify.groovy`,
  `src/main/java/com/example/{Invoice,Address,Queries}.java`,
  `src/main/resources/META-INF/morphia-config.properties`)
- Create: `critter/src/it/criteria-stale/` (same shape, `invoker.buildResult = failure`)
- Delete: `critter/src/main/kotlin/dev/morphia/critter/maven/CritterSourcesMojo.kt`, `CritterSourceProcessor.kt`,
  `critter/src/test/kotlin/dev/morphia/critter/maven/CritterSourceProcessorTest.kt`
- Modify: `critter/pom.xml` (remove `roaster-api`, `roaster-jdt`; remove their versions from the root `pom.xml` if
  nothing else uses them); `critter/spec.md` (delete the "Sources Mojo" section, its configuration table, the
  Roaster lines under "Dependencies", and the "both mojos" wording that no longer applies)

**Interfaces:**
- Consumes: the processor, through `annotationProcessorPaths` with
  `dev.morphia.morphia:morphia-critter:@project.version@`.

- [ ] **Step 1: Write `criteria-java`.** `morphia-config.properties` sets `morphia.property-naming=snakeCase`.
  `Invoice` has `@Id ObjectId id`, `String customerName`, `Address billing`; `Address` has
  `@Property("c") String city`. `Queries` holds
  `static final String CITY = InvoiceCriteria.billing().city().path();`. `invoker.properties`:
  `invoker.goals = -e clean compile`. `verify.groovy` asserts that
  `target/generated-sources/annotations/com/example/InvoiceCriteria.java` exists and contains
  `child("customer_name")` (which proves the config file was read) and `child("_id")`, and that
  `AddressCriteria.java` contains `child("c")`.
- [ ] **Step 2: Write `criteria-stale`.** Same entities; `Queries` uses `InvoiceCriteria.customer().path()`, a
  property that does not exist. `invoker.buildResult = failure`; `verify.groovy` asserts `build.log` contains
  `cannot find symbol` and `customer()`.
- [ ] **Step 3: Run them**

Run: `./mvnw verify -pl :morphia-critter -Ddeploy.skip=true -Dinvoker.test="criteria-*"`
Expected: both projects report SUCCESS (the stale one because its build failed as required).

- [ ] **Step 4: Delete the stub and its dependencies; edit `critter/spec.md`.** The spec asks for edits to be
  offered for review: show the diff in the PR description.
- [ ] **Step 5: Run the whole module**

Run: `./mvnw verify -pl :morphia-critter -Ddeploy.skip=true`
Expected: all unit and invoker tests pass, including the existing `simple-test`, `generation-test`,
`kotlin-entities`.

- [ ] **Step 6: Commit** `Test criteria generation end to end and remove the criteria mojo stub`

Open PR 2 after local review rounds.

---

### Task 8: Collections and maps

**Files:**
- Modify: `critter/src/main/kotlin/dev/morphia/critter/criteria/PropertyReader.kt`
- Test: `critter/src/test/kotlin/dev/morphia/critter/criteria/ContainersTest.kt`

**Interfaces:**
- Changes `PropertyReader.read`: a property whose type is assignable to `java.util.Collection`, or is an array, is
  `ENTITY_LIST` when its element type is a mapped type and `VALUE_LIST` otherwise; one assignable to
  `java.util.Map` is `ENTITY_MAP` when its value type is mapped and `VALUE_MAP` otherwise. Only one level: an
  element or value type that is itself a collection, array or map gives `VALUE_LIST` or `VALUE_MAP`. `byte[]` is
  `VALUE`. `@Reference` still wins and gives `VALUE`.

- [ ] **Step 1: Write the failing tests**

```kotlin
private val src = mapOf(
    "a/Invoice.java" to """
        package a; import dev.morphia.annotations.*; import java.util.*;
        @Entity public class Invoice {
            List<Address> addresses; Set<Address> seen; Address[] old; Map<String, Address> sites;
            List<String> tags; Map<String, Integer> counts; byte[] blob;
            List<List<Address>> grid; Map<String, List<Address>> byRegion;
            @Reference List<Invoice> related;
        }""",
    "a/Address.java" to """
        package a; import dev.morphia.annotations.*;
        @Entity public class Address { @Property("c") String city; }""",
    "a/Category.java" to """
        package a; import dev.morphia.annotations.*; import java.util.*;
        @Entity public class Category { String name; List<Category> children; }""")

@Test
fun chains() {
    val r = compile(src)
    assertTrue(r.success, r.errors.toString())
    val c = "a.InvoiceCriteria"
    assertEquals("addresses", r.path(c, "addresses"))
    assertEquals("addresses.c", r.path(c, "addresses", "city"))
    assertEquals("addresses.0.c", r.path(c, "addresses", step("at", 0), "city"))
    assertEquals("addresses.$.c", r.path(c, "addresses", "matched", "city"))
    assertEquals("addresses.$[].c", r.path(c, "addresses", "each", "city"))
    assertEquals("addresses.$[a].c", r.path(c, "addresses", step("filtered", "a"), "city"))
    assertEquals("sites.hq.c", r.path(c, "sites", step("key", "hq"), "city"))
    assertEquals("tags.0", r.path(c, "tags", step("at", 0)))
    assertEquals("counts.x", r.path(c, "counts", step("key", "x")))
    assertEquals("children.children.name", r.path("a.CategoryCriteria", "children", "children", "name"))
}

@Test
fun shapes() {
    val r = compile(src)
    val c = "a.InvoiceCriteria"
    assertEquals("a.AddressCriteria\$ListNode", r.returnType(c, "seen"))
    assertEquals("a.AddressCriteria\$ListNode", r.returnType(c, "old"))
    assertEquals("a.AddressCriteria\$MapNode", r.returnType(c, "sites"))
    assertEquals("dev.morphia.criteria.PropertyPath", r.returnType(c, "blob"))
    assertEquals("dev.morphia.criteria.ListPropertyPath", r.returnType(c, "grid"))
    assertEquals("dev.morphia.criteria.MapPropertyPath", r.returnType(c, "byRegion"))
    assertEquals("dev.morphia.criteria.PropertyPath", r.returnType(c, "related"))
}
```

- [ ] **Step 2: Run and see them fail.** `-Dtest="ContainersTest"`.
- [ ] **Step 3: Extend `PropertyReader`.**
- [ ] **Step 4: Run and see them pass.**
- [ ] **Step 4a: Extend the `criteria-java` invoker project** from Task 7, so the end-to-end build covers
  containers: give its `Invoice` a `List<Address> addresses` and a `Map<String, Address> sites`, add to `Queries`
  `InvoiceCriteria.addresses().at(0).city().path()` and `InvoiceCriteria.sites().key("hq").city().path()`, and
  have `verify.groovy` also assert `InvoiceCriteria.java` contains `AddressCriteria.ListNode addresses()` and
  `AddressCriteria.MapNode sites()`. Run `./mvnw verify -pl :morphia-critter -Ddeploy.skip=true
  -Dinvoker.test="criteria-java"`; expected SUCCESS.
- [ ] **Step 5: Commit** `Traverse collections and maps in criteria chains`

### Task 9: Inheritance and generics

**Files:**
- Modify: `PropertyReader.kt`
- Test: `critter/src/test/kotlin/dev/morphia/critter/criteria/InheritanceTest.kt`

**Interfaces:**
- Changes `PropertyReader.read`: properties come from the type and every superclass (mapped or not), superclass
  first; when a subclass declares a property a superclass already has, there is one entry and the subclass's
  declaration decides it. Inherited members are resolved against the subclass (`Types.asMemberOf`), so type
  arguments are substituted. A property whose type is an unresolved type variable is `VALUE`; a wildcard uses its
  upper bound. `@Property(concreteClass = X.class)` replaces the declared type before the shape is decided.
  Abstract mapped classes and mapped interfaces get a criteria class; an unmapped superclass does not.

- [ ] **Step 1: Write the failing tests**

```kotlin
private val src = mapOf(
    "a/Base.java" to "package a; public abstract class Base { Long age; String label; }",
    "a/Animal.java" to """
        package a; import dev.morphia.annotations.*;
        @Entity public abstract class Animal extends Base { @Id String name; }""",
    "a/Dog.java" to """
        package a; import dev.morphia.annotations.*;
        public class Dog extends Animal { @Property("l") String label; boolean barks; }""",
    "a/Box.java" to "package a; public class Box<T> { T value; java.util.List<T> items; }",
    "a/AddressBox.java" to """
        package a; import dev.morphia.annotations.*;
        @Entity public class AddressBox extends Box<Address> { }""",
    "a/OpenBox.java" to """
        package a; import dev.morphia.annotations.*;
        @Entity public class OpenBox<T> extends Box<T> { java.util.List<? extends Address> bounded; }""",
    "a/Address.java" to "package a; @dev.morphia.annotations.Entity public class Address { String city; }",
    "a/Shape.java" to "package a; @dev.morphia.annotations.Entity public interface Shape { }",
    "a/Circle.java" to "package a; public class Circle implements Shape { double radius; }",
    "a/Holder.java" to """
        package a; import dev.morphia.annotations.*;
        @Entity public class Holder { @Property(concreteClass = Address.class) Object thing; }""")

@Test
fun flattening() {
    val r = compile(src)
    assertTrue(r.success, r.errors.toString())
    assertEquals(setOf("a.AnimalCriteria", "a.DogCriteria", "a.AddressBoxCriteria", "a.OpenBoxCriteria",
        "a.AddressCriteria", "a.ShapeCriteria", "a.CircleCriteria", "a.HolderCriteria"), r.generated.keys)
    assertEquals("radius", r.path("a.CircleCriteria", "radius"))      // mapped only through its interface
    assertEquals("age", r.path("a.AnimalCriteria", "age"))
    assertEquals("_id", r.path("a.DogCriteria", "name"))
    assertEquals("l", r.path("a.DogCriteria", "label"))
    assertEquals("label", r.path("a.AnimalCriteria", "label"))
    assertEquals("barks", r.path("a.DogCriteria", "barks"))
}

@Test
fun generics() {
    val r = compile(src)
    assertEquals("value.city", r.path("a.AddressBoxCriteria", "value", "city"))
    assertEquals("a.AddressCriteria\$ListNode", r.returnType("a.AddressBoxCriteria", "items"))
    assertEquals("dev.morphia.criteria.PropertyPath", r.returnType("a.OpenBoxCriteria", "value"))
    assertEquals("a.AddressCriteria\$ListNode", r.returnType("a.OpenBoxCriteria", "bounded"))
    assertEquals("thing.city", r.path("a.HolderCriteria", "thing", "city"))
}
```

- [ ] **Step 2: Run and see them fail.** `-Dtest="InheritanceTest"`.
- [ ] **Step 3: Extend `PropertyReader`.** If the mappers turn out to reject a redeclared field (`Dog.label`
  hiding `Base.label`) instead of letting the subclass win, make the processor report the same error, change that
  assertion, and correct the spec's D3 to match.
- [ ] **Step 4: Run and see them pass.**
- [ ] **Step 5: Commit** `Flatten inherited properties into criteria classes`

### Task 10: Stand-ins and types from other modules

**Files:**
- Modify: `PropertyReader.kt`, `CriteriaProcessor.kt`
- Test: `critter/src/test/kotlin/dev/morphia/critter/criteria/LinkingTest.kt`

**Interfaces:**
- Changes how a property's type resolves to a criteria class (`CriteriaProperty.target`), in this order:
  1. the type is a mapped type in this compilation: its criteria class;
  2. exactly one `@ExternalEntity` stand-in in this compilation has that type as its `target`: the stand-in's
     criteria class; with more than one, no link, and a warning
     `<Type> has more than one stand-in (<A>, <B>); '<property>' of <Owner> is a plain path`;
  3. the type is mapped (by `Hierarchy.isMapped`) but comes from the classpath: `<package>.<Names.criteriaClass>`
     if `Elements.getTypeElement` finds it;
  4. otherwise no link: the `VALUE` shapes.
- A stand-in's criteria class is named after the stand-in and lives in its package; its properties are the
  stand-in's. `target` is read as a type mirror.

- [ ] **Step 1: Write the failing tests.** The classpath cases need compiled classes: compile a "library" first
  with `compile(...)`, then compile the "application" with the library's output directory added to the classpath.
  Give `compile` an optional `classpath: List<File> = emptyList()` parameter and `Compilation` an `output: File`.

```kotlin
@Test
fun standIn() {
    val r = compile(mapOf(
        "ext/Money.java" to "package ext; public class Money { public String currency; }",
        "a/MoneyStandIn.java" to """
            package a; import dev.morphia.annotations.*;
            @ExternalEntity(target = ext.Money.class) public class MoneyStandIn { @Property("cur") String currency; }""",
        "a/Invoice.java" to "package a; @dev.morphia.annotations.Entity public class Invoice { ext.Money price; }"))
    assertTrue(r.success, r.errors.toString())
    assertEquals("price.cur", r.path("a.InvoiceCriteria", "price", "currency"))
    assertEquals("cur", r.path("a.MoneyStandInCriteria", "currency"))
}

@Test
fun twoStandIns() {
    // as standIn(), plus a second stand-in a.MoneyStandIn2 for ext.Money
    assertEquals("dev.morphia.criteria.PropertyPath", r.returnType("a.InvoiceCriteria", "price"))
    assertEquals(listOf("ext.Money has more than one stand-in (a.MoneyStandIn, a.MoneyStandIn2); " +
        "'price' of a.Invoice is a plain path"), r.warnings)
}

@Test
fun dependencyWithCriteria() {
    val lib = compile(mapOf("lib/Address.java" to
        """package lib; import dev.morphia.annotations.*; @Entity public class Address { @Property("c") String city; }"""))
    val app = compile(mapOf("a/Invoice.java" to
        "package a; @dev.morphia.annotations.Entity public class Invoice { lib.Address billing; }"),
        classpath = listOf(lib.output))
    assertEquals("billing.c", app.path("a.InvoiceCriteria", "billing", "city"))
    assertEquals(setOf("a.InvoiceCriteria"), app.generated.keys)
}

@Test
fun dependencyWithoutCriteria() {
    // lib compiled with options = listOf("-proc:none"), so lib.AddressCriteria does not exist
    assertTrue(app.success, app.errors.toString())
    assertEquals("dev.morphia.criteria.PropertyPath", app.returnType("a.InvoiceCriteria", "billing"))
}

@Test
fun inheritedFromDependency() {
    // lib: public abstract class Audited { @Property("ts") java.util.Date created; }  (unmapped)
    // app: @Entity class Order extends lib.Audited { }
    assertEquals("ts", app.path("a.OrderCriteria", "created"))
}
```

- [ ] **Step 2: Run and see them fail.** `-Dtest="LinkingTest"`.
- [ ] **Step 3: Implement the resolution order and the `compile` helper's new parameter.**
- [ ] **Step 4: Run and see them pass.**
- [ ] **Step 5: Commit** `Link criteria across stand-ins and modules`

### Task 11: Parity with the mappers

**Files:**
- Create: `critter/src/test/kotlin/dev/morphia/critter/criteria/CriteriaParityTest.kt`
- Create fixtures as needed under `critter/src/test/java/dev/morphia/critter/criteria/fixtures/`

**Interfaces:**
- Consumes: `ReflectiveMapper(config)`, `CritterMapper(config)`, `Mapper.mapEntity`, `Names.accessor`, and the
  compiler's ability to run processors over already-compiled classes: `JavaCompiler.getTask(..., classes, null)`
  with `-proc:only`. Add `fun process(classNames: List<String>, options: List<String>): Compilation` to
  `Compilation.kt`; it compiles the generated sources afterwards so `path` and `returnType` work.

The corpus is the fixture classes compiled by the module's own test build: the existing
`dev.morphia.critter.maven.fixtures` (`AbstractAnimal`, `Cat`, `CatStandIn`, `Dog`, `GetterId`, `Named`) plus new
fixtures covering what Tasks 6, 8 and 9 test from source strings: `@Property` rename, `@IdField`, `@Reference`,
`@Version`, `transient` and `@Transient` members, a list, a set, an array and a map of a mapped type, a generic
superclass bound by a subclass, and a redeclared property.

- [ ] **Step 1: Write the test.** Parameterized over naming (`identity`, `snakeCase`), discovery (`FIELDS`,
  `METHODS`) and mapper (reflective, critter). For each mapped fixture class and its `EntityModel`:
  - the criteria class's static accessors are exactly
    `model.getProperties().map { Names.accessor(it.name, allNames) }`;
  - for each property, `path(criteria, accessor) == property.mappedName`;
  - `property.isReference` implies return type `dev.morphia.criteria.PropertyPath`;
  - any other property whose (element or value) type the mapper also maps returns that type's `Node`, `ListNode`
    or `MapNode`.

  For each combination, first ask the mapper which fixtures it rejects (an `@IdField` naming a field, under method
  discovery). Process all the accepted fixtures in one `process(names, ...)` call, so they link to each other's
  nodes, and make the comparisons on those. Process each rejected fixture in a call of its own and assert the
  processor reported an error for it; an error stops everything in its round from being written, so it cannot
  share a call with the others.

- [ ] **Step 2: Run it**

Run: `./mvnw test -pl :morphia-critter -Dtest="CriteriaParityTest" -Ddeploy.skip=true -Dinvoker.skip=true`
Expected: pass. A failure here is a real disagreement with the mappers: fix `PropertyReader`, not the test, and add
the case to the task that owns it.

- [ ] **Step 3: Commit** `Check generated criteria against both mappers`

Open PR 3 after local review rounds.

---

### Task 12: Kotlin through kapt

**Files:**
- Create: `critter/src/it/criteria-kotlin/` (`pom.xml`, `invoker.properties`, `verify.groovy`,
  `src/main/kotlin/com/example/{Invoice,Address,Queries}.kt`, `src/main/java/com/example/Legacy.java`)

**Interfaces:**
- Consumes: the processor through `kotlin-maven-plugin`'s `kapt` goal with `annotationProcessorPaths`.

- [ ] **Step 1: Write the project.** `kotlin-maven-plugin` with a `kapt` execution (`sourceDirs`:
  `src/main/kotlin`, `src/main/java`; `annotationProcessorPaths`: `morphia-critter`;
  `annotationProcessorArgs`: `morphia.propertyNaming=snakeCase`), then Kotlin `compile` and `test-compile`
  executions ordered ahead of `javac`'s, as the Kotlin documentation's "compile Kotlin and Java sources" setup
  shows (move `maven-compiler-plugin`'s default executions to run after Kotlin's); the existing `kotlin-entities`
  fixture only configures main compilation and is not enough to copy. `maven-compiler-plugin` gets
  `<proc>none</proc>`, since kapt already ran the processor over the Java sources. Entities:

```kotlin
@Entity
class Invoice(@Id var id: ObjectId? = null, var customerName: String = "",
              var addresses: MutableList<Address> = mutableListOf(), var `default`: String = "")

@Entity
class Address(@field:Property("c") var city: String = "")
```

  `Legacy.java` is a Java `@Entity` with a `List<Invoice> invoices`. `Queries.kt`:

```kotlin
val city: String = InvoiceCriteria.addresses().city().path()
val legacy: String = LegacyCriteria.invoices().customerName().path()
```

  `invoker.goals = -e clean test`. Check the kapt option names (`annotationProcessorPaths`,
  `annotationProcessorArgs`) against the Kotlin documentation for the repo's `kotlin.version`.
- [ ] **Step 2: Add the Kotlin parity test** to the project, `src/test/kotlin/com/example/ParityTest.kt`, with
  JUnit 5 and surefire in its pom. For `Invoice`, `Address` and `Legacy`, under both
  `ReflectiveMapper(config)` and `CritterMapper(config)` with `config =
  MorphiaConfig.load().propertyNaming(NamingStrategy.snakeCase())`: for every property of the mapped model that
  has an accessor on the criteria class, calling it reflectively gives a `path()` equal to the property's mapped
  name; and the only properties with no accessor are those whose names are not legal Java identifiers (`default`).
- [ ] **Step 3: Write `verify.groovy`.** Assert the generated `InvoiceCriteria.java` (under
  `target/generated-sources/kapt/compile`) contains `child("customer_name")` and `child("_id")`, that
  `AddressCriteria.java` contains `child("c")`, that `LegacyCriteria.java` exists exactly once in the build output,
  and that `InvoiceCriteria.java` has no accessor for `default` (kapt hides the field; spec D1).
- [ ] **Step 4: Run it**

Run: `./mvnw verify -pl :morphia-critter -Ddeploy.skip=true -Dinvoker.test="criteria-kotlin"`
Expected: SUCCESS. If the Kotlin compiler cannot see the generated classes, stop and report: the spec says D6 is
reopened in that case.

- [ ] **Step 5: Commit** `Test criteria generation for Kotlin entities through kapt`

Open PR 4 after local review rounds.

---

### Task 13: Documentation

In `~/dev/morphia.dev/morphia-docs` (`MorphiaOrg/morphia-docs`), branch `docs-redesign`. That repo has no
milestones. The docs PR and the code PRs link to each other.

**Files:**
- Create: `content/morphia/3.0/criteria.md`
- Modify: `content/morphia/3.0/maven-plugin.md` (a pointer to the new page), `content/morphia/3.0/kotlin.md`
  (kapt setup), `content/morphia/3.0/migrating.md` and `migrating-with-agents.md` (a note for users of the old
  standalone critter's criteria classes: same class names, but chains now end in `.path()` and carry no operators)

- [ ] **Step 1: Write `criteria.md`.** It opens by saying the feature is experimental. Then: what it is, with the
  `eq(InvoiceCriteria.addresses().city().path(), "Chicago")` example; Maven setup (`annotationProcessorPaths`);
  the chain rules (properties, `at`, `matched`, `each`, `filtered`, `key`); where stored names come from and the
  two settings, with both spellings (`morphia.property-naming` in the file, `-Amorphia.propertyNaming` as an
  option); reserved names and the `_` suffix; Kotlin through kapt and its two limits; what is not generated
  (operators, constants). Do not name any `@MorphiaInternal` type.
- [ ] **Step 2: Update the other four pages.**
- [ ] **Step 3: Build the site the way that repo's README says and check the new page renders.**
- [ ] **Step 4: Commit and open the docs PR,** cross-linked with the code PRs.

### Task 14: Delete this plan

Once PRs 1–5 are merged.

**Files:**
- Delete: `design/critter-criteria-plan.md`
- Modify: `design/critter-criteria.md`: change the status line from "not yet implemented" to "implemented", and
  correct anything implementation showed to be wrong.

- [ ] **Step 1: Check nothing links to the plan.** `grep -rn "critter-criteria-plan" . --include="*.md"` returns
  only the plan itself.
- [ ] **Step 2: Delete the file, update the design's status, commit** `Remove the critter criteria plan`, and open
  the PR.
