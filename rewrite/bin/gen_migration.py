#!/usr/bin/env python3
"""Generate migration artifacts from reports/revapi-enriched.json (see revapi_enrich.py).

  recipes     -> generated/rewrite-generated.yml   OpenRewrite YAML for mechanical rows
                 generated/recipe-stubs.md         rows that need a hand-written Java recipe
  directives  -> generated/agent-directives.md     per-type rules an agent follows after the recipes run
                 generated/notes-missing.md        rows whose rule still needs a hand-written note

Hand-written guidance lives in notes.json, keyed by the revapi "old" signature (or a type FQN, which applies to
the type and all its members):

  { "method dev.morphia.query.Query<T> dev.morphia.Datastore::createQuery(java.lang.Class<T>)":
        {"note": "Use `Datastore.find(Class)`.", "recipe": false} }

`note` replaces the generated text in the directives; `"skip": true` drops the row; `"recipe": false` keeps a
recipe:* row out of the generated YAML (e.g. a rename an existing Java recipe already does better).

stdlib only; `rewrite/bin/api-drift` runs it after revapi_enrich.py, or run
`python3 -I rewrite/bin/gen_migration.py [recipes|directives|coverage|all]` directly.
"""
import argparse
import collections
import json
import re
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
WORK = REPO / "rewrite" / "target" / "api-drift"
# the release the report compares against, and its major.minor for labels; set in main()
BASELINE = SERIES = None
RECIPE_NAME = "dev.morphia.UpgradeToMorphia30.Generated"


# --------------------------------------------------------------------------------------------- signatures

def strip_generics(s):
    depth, out = 0, []
    for ch in s:
        if ch == "<":
            depth += 1
        elif ch == ">":
            depth -= 1
        elif depth == 0:
            out.append(ch)
    return "".join(out).strip()


def split_top(s, sep):
    parts, depth, cur = [], 0, []
    for ch in s:
        if ch == "<":
            depth += 1
        elif ch == ">":
            depth -= 1
        if ch == sep and depth == 0:
            parts.append("".join(cur))
            cur = []
        else:
            cur.append(ch)
    if "".join(cur).strip():
        parts.append("".join(cur))
    return [p.strip() for p in parts]


def parse_method(old):
    """'method <T> ret a.b.Owner<T>::name(p1, p2) @ via' -> dict with FQN erased params, owner, name."""
    s = old.split(" @ ")[0][len("method "):].replace("===", "")
    dc = s.find("::")
    head, tail = s[:dc], s[dc + 2:]
    name = tail[:tail.find("(")]
    params = split_top(tail[tail.find("(") + 1:tail.rfind(")")], ",")
    head_parts = split_top(head, " ")
    owner = strip_generics(head_parts[-1])
    ret = strip_generics(head_parts[-2]) if len(head_parts) >= 2 else None
    tparams = set()
    if head.startswith("<"):
        tparams = {t.split()[0] for t in split_top(head[1:head.find(">")], ",")}
    raw_owner = head_parts[-1]
    if "<" in raw_owner:  # class type parameters, e.g. Query<T>
        tparams |= {t.split()[0] for t in split_top(raw_owner[raw_owner.find("<") + 1:raw_owner.rfind(">")], ",")}
    return {"owner": owner, "name": name, "params": [strip_generics(p) for p in params], "ret": ret,
            "tparams": tparams}


def matcher_type(t, tparams):
    """A revapi erased type for an OpenRewrite MethodMatcher: type variables become `*`."""
    base = t.replace("[]", "")
    dims = t.count("[]")
    if is_tvar(base, tparams):
        return "*" if dims == 0 else None  # T[] erases to its bound, which the report doesn't carry
    return t


def is_tvar(base, tparams):
    return "." not in base and (base in tparams or (len(base) <= 2 and base[:1].isupper()))


def method_pattern(old):
    """A MethodMatcher pattern, or None when a parameter can't be expressed safely (an array of a type variable)."""
    m = parse_method(old)
    types = [matcher_type(p, m["tparams"]) for p in m["params"]]
    if None in types:
        return None
    return f"{m['owner']} {m['name']}(" + ", ".join(types) + ")"


def simple(t):
    t = strip_generics(t or "")
    return re.sub(r"\b(?:[a-z_][\w]*\.)+", "", t)


def readable(c):
    """Human/agent-readable old signature: `Owner.name(SimpleParams)` or the type name."""
    e = c.get("element") or {}
    if e.get("kind") == "type":
        return f"`{simple(e['owner'])}` (`{e['owner']}`)"
    if e.get("kind") == "field":
        return f"`{simple(e['owner'])}.{e['name']}`"
    m = parse_method(c["old"].replace("(added) ", ""))
    name = simple(m["owner"]) if m["name"] == "<init>" else m["name"]
    prefix = "new " if m["name"] == "<init>" else ""
    return f"`{prefix}{name}({', '.join(simple(p) for p in m['params'])})`"


def new_return(c):
    if not c.get("new") or not c["new"].startswith("method "):
        return None
    return simple(parse_method(c["new"])["ret"])


def javadoc_text(note):
    if not note:
        return None
    note = re.sub(r"\{@link(?:plain)?\s+#?([\w.#]+)(?:\(([^)]*)\))?[^}]*\}",
                  lambda m: f"`{m.group(1).replace('#', '.')}({m.group(2) or ''})`" if m.group(2) is not None
                  else f"`{m.group(1).replace('#', '.')}`", note)
    note = re.sub(r"\{@code\s+([^}]*)\}", r"`\1`", note)
    note = re.sub(r"<[^>]+>", "", note)
    return re.sub(r"\s+", " ", note).strip()


# --------------------------------------------------------------------------------------------- inputs

def load(report, notes_path):
    changes = json.load(open(report))
    notes = json.load(open(notes_path)) if notes_path.exists() else {}
    return changes, notes


def note_for(c, notes):
    if c.get("old") in notes:
        return notes[c["old"]]
    e = c.get("element") or {}
    return notes.get(e.get("owner", ""), {}) if e.get("owner") in notes else {}


def owner_type(c):
    e = c.get("element") or {}
    via = c.get("exposed_via")
    return strip_generics(via) if via else e.get("owner", "?")


# --------------------------------------------------------------------------------------------- recipes

def gen_recipes(changes, notes, out):
    steps, covered, stubs = [], [], []
    for c in sorted(changes, key=lambda c: c.get("old") or ""):
        b = c["bucket"]
        if not b.startswith("recipe:"):
            continue
        n = note_for(c, notes)
        if n.get("skip"):
            continue
        if n.get("recipe") is False:
            covered.append((c, "notes.json: recipe=false"))
            continue
        if b == "recipe:changeMethodName":
            r = next(r for r in c["replacements"] if r["public_in_master"])
            if method_pattern(c["old"]) is None:
                stubs.append(c)
                continue
            step = ("org.openrewrite.java.ChangeMethodName", {
                "methodPattern": method_pattern(c["old"]),
                "newMethodName": r["member"],
            })
        elif b == "recipe:changeType":
            step = ("org.openrewrite.java.ChangeType", {
                "oldFullyQualifiedTypeName": c["element"]["owner"],
                "newFullyQualifiedTypeName": c["moved_to"][0],
            })
        else:
            stubs.append(c)
            continue
        if c.get("recipe_mentions"):
            covered.append((c, ", ".join(c["recipe_mentions"])))
        steps.append((c, step))

    y = ["# GENERATED by gen_migration.py from reports/revapi-enriched.json -- review before copying into",
         "# rewrite/src/main/resources/META-INF/rewrite/rewrite.yml. Rows marked `already mentioned` name a type and",
         "# member that an existing recipe also mentions: check whether it already handles them before keeping both.",
         "---", "type: specs.openrewrite.org/v1beta/recipe", f"name: {RECIPE_NAME}",
         "displayName: Morphia 3.0 generated renames and type moves",
         f"description: Mechanical renames and type moves derived from the revapi {BASELINE} -> 3.0 report.",
         "recipeList:"]
    mentioned = {id(c) for c, _ in covered}
    for c, (name, args) in steps:
        y.append(f"  # {c['old']}")
        if id(c) in mentioned:
            y.append("  #   already mentioned by: " + ", ".join(c["recipe_mentions"]))
        y.append(f"  - {name}:")
        for k, v in args.items():
            y.append(f"      {k}: {yaml_str(v)}")
    (out / "rewrite-generated.yml").write_text("\n".join(y) + "\n")

    s = ["# Recipe stubs: replacements that need a hand-written recipe", "",
         f"A {SERIES} `@deprecated` note names a 3.0 replacement, but the call can't be renamed in place: the receiver, the",
         "arguments, or the return type changes. Each needs a Java recipe (see `rewrite/src/main/java/.../datastore/`).",
         ""]
    for c in stubs:
        repl = [r for r in c["replacements"] if r["public_in_master"]]
        target = ", ".join(f"`{simple(r['type'])}{'.' + r['member'] if r['member'] else ''}`" for r in repl)
        mark = " (a recipe already mentions it)" if c.get("recipe_mentions") else ""
        on = "" if c["element"]["kind"] == "type" else f" on `{owner_type(c)}`"
        s.append(f"- {readable(c)}{on} → {target}{mark}")
        s.append(f"  - {SERIES} note: {javadoc_text(c.get('deprecated_note')) or '—'}")
        if "return type" in (c.get("why") or ""):
            s.append(f"  - {c['why'].split('(', 1)[1].rstrip(')')}")
    (out / "recipe-stubs.md").write_text("\n".join(s) + "\n")
    return len(steps), len(covered), len(stubs)


PRIMS = {"int": "0", "long": "0L", "double": "0d", "float": "0f", "boolean": "false", "char": "'a'",
         "short": "(short) 0", "byte": "(byte) 0"}


def arg(t, tparams):
    t = matcher_type(t, tparams)
    if t == "*":
        return "(Object) null"
    if t in PRIMS:
        return PRIMS[t]
    return f"({t.replace('$', '.')}) null"


def gen_callsites(changes, notes, out):
    """One call site per mechanical row, so a harness can run recipes over it and see which calls they rewrite.
    Rows notes.json skips are left out; rows it keeps out of the generated YAML are marked "suppressed"."""
    rows, body = [], []
    for c in sorted(changes, key=lambda c: c.get("old") or ""):
        if c["bucket"] not in ("recipe:changeMethodName", "recipe:changeType"):
            continue
        n = note_for(c, notes)
        if n.get("skip"):
            continue
        suppressed = n.get("recipe") is False
        i = len(rows)
        if c["bucket"] == "recipe:changeType":
            t = c["element"]["owner"]
            body.append(f"        {t} t{i} = null; // ROW {i}")
            new = c["moved_to"][0]
            rows.append({"row": i, "old": c["old"], "kind": "type", "probe": t,
                         "expect": new.split(".")[-1] + " t" + str(i), "old_fqn": t, "new_fqn": new,
                         "suppressed": suppressed})
        else:
            m = parse_method(c["old"])
            if method_pattern(c["old"]) is None:
                continue
            args = ", ".join(arg(x, m["tparams"]) for x in m["params"])
            recv = m["owner"] if c.get("old_static") else f"(({m['owner']}) null)"
            body.append(f"        {recv}.{m['name']}({args}); // ROW {i}")
            r = next(r for r in c["replacements"] if r["public_in_master"])
            rows.append({"row": i, "old": c["old"], "kind": "method", "probe": "." + m["name"] + "(",
                         "expect": "." + r["member"] + "(", "suppressed": suppressed})
    src = ["@SuppressWarnings(\"all\")", "public class CallSites {", "    public void calls() throws Exception {"] + \
          body + ["    }", "}", ""]
    (out / "CallSites.java").write_text("\n".join(src))
    (out / "callsites.json").write_text(json.dumps(rows, indent=1))
    return len(rows)


def migrated(r, line, text):
    """The call or declaration survived, no longer uses the old API, and uses the expected replacement."""
    if line is None or r["probe"] in line or r["expect"] not in line:
        return False
    if r["kind"] == "type":
        # a shortened name must resolve to the new type, not an import of the old one
        return f"import {r['old_fqn']};" not in text and (r["new_fqn"] in line or f"import {r['new_fqn']};" in text)
    return True


def coverage(out):
    """Compare the harness's rewritten CallSites (existing recipe and generated YAML) against the probes."""
    rows = json.load(open(out / "callsites.json"))
    res = {}
    for label in ("existing", "generated"):
        f = out / f"CallSites.{label}.java"
        if not f.exists():
            raise SystemExit(f"missing {f}: run rewrite/bin/api-drift --coverage")
        text = f.read_text()
        lines = {int(m.group(1)): l for l in text.splitlines() for m in [re.search(r"// ROW (\d+)$", l)] if m}
        res[label] = {r["row"]: migrated(r, lines.get(r["row"]), text) for r in rows}
    gap = [r for r in rows if not res["existing"][r["row"]]]
    bad = [r for r in rows if not r.get("suppressed") and not res["generated"][r["row"]]]
    suppressed = [r for r in rows if r.get("suppressed")]
    md = ["# Recipe coverage of the mechanical rows", "",
          f"{len(rows)} call sites. Existing `UpgradeToMorphia30` rewrites {len(rows) - len(gap)}; "
          f"the generated YAML rewrites {len(rows) - len(suppressed) - len(bad)} of the {len(rows) - len(suppressed)} "
          f"it has a step for.", "",
          "## Not rewritten by the existing recipe (add the generated step)", ""]
    md += [f"- `{r['old']}`" for r in gap] or ["- none"]
    md += ["", "## Not rewritten by the generated YAML (pattern bug)", ""]
    md += [f"- `{r['old']}`" for r in bad] or ["- none"]
    md += ["", "## Kept out of the generated YAML by notes.json (recipe: false)", ""]
    md += [f"- `{r['old']}`" + (" — the existing recipe misses it" if r in gap else "") for r in suppressed] \
        or ["- none"]
    (out / "coverage.md").write_text("\n".join(md) + "\n")
    print(f"coverage: existing recipe misses {len(gap)}/{len(rows)}; generated YAML misses {len(bad)}/{len(rows) - len(suppressed)}"
          + (f" ({len(suppressed)} suppressed by notes.json)" if suppressed else ""))


def yaml_str(v):
    return "'" + str(v).replace("'", "''") + "'"


# --------------------------------------------------------------------------------------------- directives

CODE_TEXT = {
    "java.class.noLongerImplementsInterface": "no longer implements an interface it implemented in {SERIES}",
    "java.class.nowImplementsInterface": "implements a different set of interfaces",
    "java.method.parameterTypeParameterChanged": "a parameter's generic type argument changed",
    "java.method.numberOfParametersChanged": "the number of parameters changed",
}


def rule(c, factories):
    """(category, text, needs_note) for one change."""
    b = c["bucket"]
    note = javadoc_text(c.get("deprecated_note"))
    dead = [r for r in c.get("replacements", []) if not r["public_in_master"]]
    if note and dead:
        gone = ", ".join(f"`{simple(r['type'])}{'.' + r['member'] if r['member'] else ''}`" for r in dead)
        note += f" ({gone} {'is' if len(dead) == 1 else 'are'} also gone in 3.0)"
    repl = [r for r in c.get("replacements", []) if r["public_in_master"]]
    target = ", ".join(f"`{simple(r['type'])}.{r['member']}`" if r["member"] else f"`{simple(r['type'])}`"
                       for r in repl)
    if b == "recipe:changeMethodName":
        return "recipe", f"Renamed to {target}. The recipe rewrites calls; if one survives, rename it by hand.", False
    if b == "recipe:changeType":
        return "recipe", f"Moved to `{c['moved_to'][0]}`. The recipe updates imports and references.", False
    if b == "recipe:replacement":
        # a @deprecated link names related API, not necessarily a drop-in replacement: say what the prior release said, and
        # ask for a hand-written rule unless it's a single same-owner target
        extra = f" ({c['why'].split('(', 1)[1].rstrip(')')})" if "return type" in (c.get("why") or "") else ""
        e = c.get("element") or {}
        simple_case = len(repl) == 1 and repl[0]["type"] == e.get("owner") and not extra
        return "rewrite", f"{SERIES} points to {target}{extra}." + (f" {SERIES} note: {note}" if note else ""), not simple_case
    if b == "doc:internalized":
        e = c.get("element") or {}
        fac = factories.get(e.get("owner")) if e.get("name") == "<init>" else None
        if fac:
            return "internal", f"Now internal API: use the static factory {fac} instead.", False
        return "internal", ("Now internal API: don't call it." +
                            (f" {SERIES} note: {note}" if note else " Use the public factory or builder for this type.")), \
            not note
    if b == "doc:removed-deprecated":
        return "removed", f"Removed (deprecated in {SERIES})." + (f" {SERIES} note: {note}" if note else ""), \
            not note or bool(dead)
    if b == "doc:removed-without-deprecation":
        return "removed", f"Removed without a {SERIES} deprecation.", True
    if b == "doc:overriders":
        e = c.get("element") or {}
        sig = f"`{e.get('name')}({', '.join(c.get('new_params') or [])})`"
        return "overriders", (f"Parameters widened; 3.0 declares {sig}. Calls still compile; if you subclass this "
                              f"type and override the method, change the override's signature to match."), False
    if b == "doc:implementors":
        return "implementors", "New abstract method: classes implementing this interface must implement it.", False
    if b == "doc:visibility-reduced":
        return "removed", "No longer accessible from user code." + (f" {SERIES} note: {note}" if note else ""), not note
    if b == "doc:covered-by-type":
        return None
    if b == "manual:type-changed":
        nr = new_return(c)
        return "types", ("Type changed" + (f" to `{nr}`" if nr else "") + ": update variables, casts and chained "
                                                                          "calls that relied on the old type."), True
    if b == "manual:overload-changed":
        e = c.get("element") or {}
        ovs = "; ".join(f"`{e.get('name')}({', '.join(o)})`" for o in c.get("overloads", []))
        return "overloads", f"Signature changed. 3.0 overloads: {ovs}.", True
    if b == "verify:inherited":
        return "inherited", (f"Inherited from `{simple(e_owner(c))}` in {SERIES}; may no longer be available here. "
                             f"Check the 3.0 javadoc for this type."), True
    if b == "manual:same-name-type":
        return "removed", ("Removed. A different type with the same name exists elsewhere; it is not a drop-in "
                           "replacement."), True
    if b.startswith("manual:"):
        what = "; ".join(CODE_TEXT.get(x, x.replace("java.", "")).replace("{SERIES}", SERIES) for x in c.get("codes", []))
        return "types", f"Changed incompatibly: {what}.", True
    return None  # no-action, verify:*, addition


def e_owner(c):
    return (c.get("element") or {}).get("owner", "?")


HEADINGS = {
    "recipe": "renamed or moved (the recipe handles it)",
    "rewrite": "replaced",
    "removed": "removed",
    "internal": "now internal",
    "types": "type changed",
    "overloads": "signature changed",
    "overriders": "affects subclasses",
    "implementors": "affects implementations",
    "inherited": "inherited members to check",
    "noted": "with hand-written notes only",
}

PREAMBLE = """# Migrating from Morphia {SERIES} to 3.0: agent directives

GENERATED by `gen_migration.py` from the revapi {BASELINE} → 3.0 report. Rules are keyed by the {SERIES} API element.

## How to migrate

1. Run the OpenRewrite recipe `dev.morphia.UpgradeToMorphia30` first. It ships in the
   `dev.morphia.morphia:morphia-rewrite` artifact; use the same version as the Morphia 3.0 release you're moving to.
   It handles every rule below that says *the recipe handles it*.
   - Maven:

     ```sh
     mvn -U org.openrewrite.maven:rewrite-maven-plugin:run \\
         -Drewrite.recipeArtifactCoordinates=dev.morphia.morphia:morphia-rewrite:<3.0 version> \\
         -Drewrite.activeRecipes=dev.morphia.UpgradeToMorphia30
     ```
   - Gradle: apply the `org.openrewrite.rewrite` plugin, add
     `rewrite("dev.morphia.morphia:morphia-rewrite:<3.0 version>")` to `dependencies`, set
     `activeRecipe("dev.morphia.UpgradeToMorphia30")` in the `rewrite` block, and run `gradle rewriteRun`.
2. Compile. For each remaining error, find the {SERIES} type in **Rules by type** and apply its rule.
3. Never call API annotated `@MorphiaInternal` or in an `.internal` package, even if it compiles.
4. If no rule fits, read the 3.0 javadoc for the type; don't reintroduce removed API through reflection or
   internal classes.
"""


def gen_directives(changes, notes, out):
    factories = {}
    for c in changes:
        if c["bucket"] == "recipe:changeMethodName" and c.get("old_static"):
            r = next(r for r in c["replacements"] if r["public_in_master"])
            factories.setdefault(c["element"]["owner"], f"`{simple(r['type'])}.{r['member']}(...)`")
    by_type = collections.defaultdict(list)
    missing = []
    counts = collections.Counter()
    for c in changes:
        n = note_for(c, notes)
        if n.get("skip"):
            continue
        r = rule(c, factories)
        if not r:
            if not n.get("note") or c["bucket"] == "addition":
                continue
            r = ("noted", n["note"], False)  # a hand-written note can surface a row the rules drop
        cat, text, needs = r
        if n.get("note"):
            text, needs = n["note"], False
        if needs:
            missing.append(c)
        counts[cat] += 1
        by_type[owner_type(c)].append((cat, readable(c), text, c))

    lines = [PREAMBLE.replace("{SERIES}", SERIES).replace("{BASELINE}", BASELINE), "## Summary", ""]
    for cat, h in HEADINGS.items():
        if counts[cat]:
            lines.append(f"- {counts[cat]} {h}")
    lines += ["", "## Rules by type", ""]
    for t in sorted(by_type):
        rows = by_type[t]
        lines.append(f"### `{t}`")
        lines.append("")
        type_rows = [r for r in rows if (r[3].get("element") or {}).get("kind") == "type"]
        for cat, sig, text, c in type_rows + sorted((r for r in rows if r not in type_rows), key=lambda r: r[1]):
            lines.append(f"- {sig}: {text}")
        lines.append("")
    (out / "agent-directives.md").write_text("\n".join(lines))

    m = ["# Directives that need a hand-written note", "",
         "Add an entry to `notes.json` keyed by the `old` signature (or the type FQN) with a `note` saying what to use",
         "instead. The generated rule is used until then.", ""]
    for c in sorted(missing, key=lambda c: (owner_type(c), c["old"] or "")):
        m.append(f"- [{c['bucket']}] `{c['old']}`")
    (out / "notes-missing.md").write_text("\n".join(m) + "\n")
    return sum(counts.values()), len(by_type), len(missing)


def read_baseline(report):
    meta = report.parent / "meta.json"
    if not meta.exists():
        raise SystemExit(f"missing {meta}: rerun revapi_enrich.py, or pass --baseline")
    return json.load(open(meta))["baseline"]


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("what", nargs="?", default="all", choices=["recipes", "directives", "coverage", "all"])
    ap.add_argument("--report", type=Path, default=WORK / "reports" / "revapi-enriched.json")
    ap.add_argument("--notes", type=Path, default=REPO / "rewrite" / "api-drift" / "notes.json")
    ap.add_argument("--out", type=Path, default=WORK / "generated")
    ap.add_argument("--baseline", help="the release the report compares against; default: the meta.json "
                                       "revapi_enrich.py writes beside the report")
    args = ap.parse_args()
    if args.what == "coverage":
        coverage(args.out)
        return
    global BASELINE, SERIES
    BASELINE = args.baseline or read_baseline(args.report)
    SERIES = BASELINE.rsplit(".", 1)[0]
    changes, notes = load(args.report, args.notes)
    args.out.mkdir(parents=True, exist_ok=True)
    if args.what in ("recipes", "all"):
        print(f"call sites: {gen_callsites(changes, notes, args.out)} (for the coverage harness)")
        n, cov, stubs = gen_recipes(changes, notes, args.out)
        print(f"recipes: {n} YAML steps ({cov} already mentioned by an existing recipe), {stubs} Java recipe stubs")
    if args.what in ("directives", "all"):
        n, types, missing = gen_directives(changes, notes, args.out)
        print(f"directives: {n} rules across {types} types; {missing} still need a hand-written note")


if __name__ == "__main__":
    main()
