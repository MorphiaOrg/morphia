#!/usr/bin/env python3
"""Enrich revapi JSON reports (the prior release -> this checkout) into a migration worklist.

revapi supplies exact signatures; this adds what revapi can't know:

  * whether a "removed" element was really removed or only made @MorphiaInternal / @hidden
    (revapi's filter drops internal elements from the new API, so they look removed);
  * whether a removed type moved (same simple name is public elsewhere in master);
  * the prior release's @Deprecated flag and @deprecated javadoc, with {@link} replacement targets
    resolved against master;
  * whether a shipped recipe mentions the element.

Each change is then sorted into an action bucket (recipe / doc / no-action / manual).

stdlib only; `rewrite/bin/api-drift` picks the prior release, runs revapi, extracts that release's sources and then
this script.
"""
import argparse
import collections
import json
import os
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
WORK = REPO / "rewrite" / "target" / "api-drift"
# the release revapi compared against, and its major.minor for labels; set from --baseline in main()
BASELINE = SERIES = None
MODULES = ["core", "kotlin", "validation"]
OLD_SRC = ["core", "kotlin", "validation", "util"]
NEW_SRC = ["core", "kotlin", "validation", "util", "annotations"]
INTERNAL_ANNOS = ("MorphiaInternal", "MorphiaExperimental")
SOURCE_SAFE = {"NON_BREAKING", "EQUIVALENT"}
KEYWORDS = {"if", "for", "while", "switch", "catch", "return", "new", "synchronized", "throw", "else", "try",
            "do", "assert", "super", "this", "case"}


# --------------------------------------------------------------------------------------------- source index

def mask(text):
    """Blank out comments and literals (same length) so braces/parens inside them don't count.
    Returns (masked, javadocs) where javadocs is a list of (start, end, body)."""
    out = list(text)
    docs = []
    i, n = 0, len(text)
    while i < n:
        c = text[i]
        if text.startswith("/*", i):
            end = text.find("*/", i + 2)
            end = n if end < 0 else end + 2
            if text.startswith("/**", i) and not text.startswith("/**/", i):
                docs.append((i, end, text[i:end]))
            for k in range(i, end):
                if out[k] != "\n":
                    out[k] = " "
            i = end
        elif text.startswith("//", i):
            end = text.find("\n", i)
            end = n if end < 0 else end
            for k in range(i, end):
                out[k] = " "
            i = end
        elif text.startswith('"""', i):
            end = text.find('"""', i + 3)
            end = n if end < 0 else end + 3
            for k in range(i + 1, end - 1):
                if out[k] != "\n":
                    out[k] = " "
            i = end
        elif c in "\"'":
            k = i + 1
            while k < n and text[k] != c and text[k] != "\n":
                k += 2 if text[k] == "\\" else 1
            for j in range(i + 1, min(k, n)):
                out[j] = " "
            i = k + 1
        else:
            i += 1
    return "".join(out), docs


def match_close(s, i, open_c, close_c):
    depth = 0
    for k in range(i, len(s)):
        if s[k] == open_c:
            depth += 1
        elif s[k] == close_c:
            depth -= 1
            if depth == 0:
                return k
    return len(s) - 1


def erase(t):
    """'final @Nullable java.util.List<Foo> ...' -> 'List[]'-style simple erased name."""
    t = re.sub(r"@[\w.]+(\([^)]*\))?", " ", t)
    t = t.replace("final ", " ").strip()
    depth, buf = 0, []
    for ch in t:
        if ch == "<":
            depth += 1
        elif ch == ">":
            depth -= 1
        elif depth == 0:
            buf.append(ch)
    t = "".join(buf).replace(" ", "")
    varargs = t.endswith("...")
    t = t.replace("...", "[]")
    dims = t.count("[]")
    base = t.replace("[]", "").split(".")[-1]
    return base + "[]" * (dims - 1) + "..." if varargs else base + "[]" * dims


def type_params(t):
    """'<T extends Foo<T> & Bar, U>' at the start of `t` -> {'T': 'Foo', 'U': 'Object'} (each variable's erasure)."""
    t = t.lstrip()
    if not t.startswith("<"):
        return {}
    out = {}
    for part in split_outside_generics(t[1:match_close(t, 0, "<", ">")], ","):
        m = re.match(r"\s*(?:@[\w.]+\s*)*(\w+)(?:\s+extends\s+(.*))?$", part.strip(), re.S)
        if m:
            bound = split_bounds(m.group(2)) if m.group(2) else None
            out[m.group(1)] = erase(bound) if bound else "Object"
    return out


def split_outside_generics(t, sep):
    """Split `t` on `sep` outside any <...>."""
    parts, depth, start = [], 0, 0
    for k, ch in enumerate(t):
        if ch == "<":
            depth += 1
        elif ch == ">":
            depth -= 1
        elif ch == sep and depth == 0:
            parts.append(t[start:k])
            start = k + 1
    parts.append(t[start:])
    return parts


def split_bounds(b):
    """The first bound of 'Foo<T> & Bar'."""
    return split_outside_generics(b, "&")[0].strip()


def norm(params):
    return tuple(p.replace("...", "[]") for p in params) if params is not None else None


def split_params(p):
    parts, depth, cur = [], 0, []
    for ch in p:
        if ch in "<([":
            depth += 1
        elif ch in ">)]":
            depth -= 1
        if ch == "," and depth == 0:
            parts.append("".join(cur))
            cur = []
        else:
            cur.append(ch)
    if "".join(cur).strip():
        parts.append("".join(cur))
    types = []
    for part in parts:
        part = part.strip()
        if not part:
            continue
        m = re.match(r"(.*?)(\w+)\s*$", part, re.S)
        types.append(erase(m.group(1) if m and m.group(1).strip() else part))
    return tuple(types)


TYPE_RE = re.compile(r"\b(class|interface|enum|record|@\s*interface)\s+(\w+)")
METHOD_RE = re.compile(r"(\w+)\s*\(")
FIELD_RE = re.compile(r"(\w+)\s*(=|;|,)")


class Decl:
    __slots__ = ("kind", "owner", "name", "params", "public", "internal", "deprecated", "doc", "file",
                 "ret", "static", "final", "tparams", "inner")

    def __init__(self, **kw):
        self.ret, self.static, self.final, self.tparams, self.inner = None, False, False, {}, False
        for k, v in kw.items():
            setattr(self, k, v)

    @property
    def fqn(self):
        return self.owner + ("." + self.name if self.kind == "type" and self.owner else "")


def header(masked, start):
    """The modifier/annotation run preceding a declaration at `start`."""
    k = start - 1
    depth = 0
    while k >= 0:
        ch = masked[k]
        if ch == ")":
            depth += 1
        elif ch == "(":
            depth -= 1
        elif ch in ";{}" and depth == 0:
            break
        k -= 1
    return k + 1, masked[k + 1:start]


def doc_for(docs, hstart, start):
    best = None
    for (s, e, body) in docs:
        if e <= start and e >= hstart - 1 and s < start:
            best = body
        # javadoc sits before the header run; header() stopped at ;{} so the doc lies inside [hstart, start)
    if best is None:
        for (s, e, body) in docs:
            if hstart <= s < start:
                best = body
    return best


def flags(text, hdr, doc):
    internal = any(re.search(r"@(?:[\w.]*\.)?" + a + r"\b", text[hdr[0]:hdr[1]]) for a in INTERNAL_ANNOS)
    internal = internal or bool(doc and "@hidden" in doc)
    deprecated = bool(re.search(r"@(?:java\.lang\.)?Deprecated\b", text[hdr[0]:hdr[1]])) or bool(
        doc and "@deprecated" in doc)
    return internal, deprecated


def index_file(path, pkg_root, index):
    text = path.read_text(errors="replace")
    masked, docs = mask(text)
    m = re.search(r"^\s*package\s+([\w.]+)\s*;", masked, re.M)
    pkg = m.group(1) if m else ""
    pkg_internal = "internal" in pkg.split(".") or "experimental" in pkg.split(".")
    # stack of (type_fqn, body_depth, kind, public, internal, deprecated)
    stack = []
    depth = 0
    i, n = 0, len(masked)
    pending = []  # type decls waiting for their '{'
    for tm in TYPE_RE.finditer(masked):
        pending.append(tm)
    pend_i = 0
    while i < n:
        if pend_i < len(pending) and pending[pend_i].start() == i:
            tm = pending[pend_i]
            pend_i += 1
            # skip "class" used as `Foo.class`
            if i > 0 and masked[i - 1] == ".":
                i += 1
                continue
            hstart, h = header(masked, tm.start())
            name = tm.group(2)
            parent = stack[-1] if stack else None
            if parent and depth != parent[1]:
                i += 1
                continue  # local/anonymous class
            owner = parent[0] if parent else pkg
            fqn = (owner + "." if owner else "") + name
            doc = doc_for(docs, hstart, tm.start())
            internal, deprecated = flags(text, (hstart, tm.start()), doc)
            in_iface = parent and parent[2] in ("interface", "@interface")
            public = bool(re.search(r"\b(public|protected)\b", h)) or bool(in_iface)
            if parent:
                public = public and parent[3]
                internal = internal or parent[4]
            internal = internal or pkg_internal
            brace = masked.find("{", tm.end())
            kind = tm.group(1).replace(" ", "")
            index.add(Decl(kind="type", owner=owner, name=name, params=None, public=public, internal=internal,
                           deprecated=deprecated, doc=doc, file=str(path),
                           final=bool(re.search(r"\bfinal\b", h)) or tm.group(1) in ("enum", "record"),
                           tparams=type_params(masked[tm.end():brace]),
                           # an inner (non-static nested) class sees its outer type's type variables; nested
                           # interfaces, enums and records are implicitly static
                           inner=bool(parent) and kind == "class" and not re.search(r"\bstatic\b", h)))
            stack_entry = (fqn, depth + 1, kind, public, internal, deprecated, name, brace)
            stack.append(stack_entry)
            # members are scanned when we hit the brace
            i += 1
            continue
        c = masked[i]
        if c == "{":
            depth += 1
            if stack and stack[-1][1] == depth and stack[-1][7] == i:
                scan_members(text, masked, docs, stack[-1], i, index)
        elif c == "}":
            if stack and stack[-1][1] == depth:
                stack.pop()
            depth -= 1
        i += 1


def scan_members(text, masked, docs, owner, brace, index):
    fqn, body_depth, kind, opub, ointernal, odep, simple, _ = owner
    close = match_close(masked, brace, "{", "}")
    body = masked[brace + 1:close]
    base = brace + 1
    # walk top-level statements of the body
    depth = 0
    seg_start = 0
    k = 0
    in_iface = kind in ("interface", "@interface")
    if kind == "enum":
        # enum constants: until the first top-level ';'
        semi = -1
        d = 0
        for j, ch in enumerate(body):
            if ch in "({":
                d += 1
            elif ch in ")}":
                d -= 1
            elif ch == ";" and d == 0:
                semi = j
                break
        consts = body[:semi] if semi >= 0 else body
        d = 0
        names, cur = [], []
        for ch in consts:
            if ch in "({":
                d += 1
                continue
            if ch in ")}":
                d -= 1
                continue
            if d == 0 and ch == ",":
                names.append("".join(cur))
                cur = []
            elif d == 0:
                cur.append(ch)
        names.append("".join(cur))
        for nm in names:
            mm = re.search(r"(\w+)\s*$", re.sub(r"@\w+", "", nm).strip())
            if mm:
                index.add(Decl(kind="field", owner=fqn, name=mm.group(1), params=None, public=opub,
                               internal=ointernal, deprecated=False, doc=None, file=""))
        k = seg_start = (semi + 1) if semi >= 0 else len(body)
    pdepth = 0
    while k < len(body):
        ch = body[k]
        if ch == "(":
            pdepth += 1
        elif ch == ")":
            pdepth -= 1
        elif pdepth > 0:
            pass
        elif ch == "{" :
            if depth == 0:
                emit(text, masked, docs, fqn, simple, in_iface, opub, ointernal, base + seg_start, base + k, index)
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth == 0:
                seg_start = k + 1
        elif ch == ";" and depth == 0:
            emit(text, masked, docs, fqn, simple, in_iface, opub, ointernal, base + seg_start, base + k, index)
            seg_start = k + 1
        k += 1


def emit(text, masked, docs, owner, simple, in_iface, opub, ointernal, s, e, index):
    seg = masked[s:e]
    if TYPE_RE.search(seg) and "(" not in seg.split("class")[0]:
        return  # nested type header; handled by index_file
    # skip leading annotations (and their argument lists) so `@Deprecated(since = "x")` isn't a "method"
    k = 0
    while True:
        am = re.match(r"\s*@\s*(?!interface\b)[\w.]+\s*", seg[k:])
        if not am:
            break
        k += am.end()
        if k < len(seg) and seg[k] == "(":
            k = match_close(seg, k, "(", ")") + 1
    paren = seg.find("(", k)
    eq = seg.find("=", k)
    if paren >= 0 and (eq < 0 or paren < eq):
        m = None
        for mm in METHOD_RE.finditer(seg[:paren + 1]):
            m = mm
        if not m or m.group(1) in KEYWORDS:
            return
        name = m.group(1)
        pclose = match_close(seg, paren, "(", ")")
        params = split_params(seg[paren + 1:pclose])
        mods = seg[:m.start()]
        if name == simple:
            name = "<init>"
        elif not re.search(r"\S", mods.replace("default", "")) and not in_iface:
            return  # no return type: not a declaration
        decl_start = s + m.start()
        kind = "method"
    else:
        target = seg[:eq] if eq >= 0 else seg
        m = None
        for mm in re.finditer(r"(\w+)\s*$", target):
            m = mm
        if not m:
            return
        name, params, kind = m.group(1), None, "field"
        mods = target[:m.start()]
        if not mods.strip() or name in KEYWORDS:
            return
        decl_start = s + m.start()
    lead = len(seg) - len(seg.lstrip())
    hs = s + lead
    doc = None
    for (ds, de, body) in docs:
        if s <= ds < decl_start:
            doc = body
    internal, deprecated = flags(text, (hs, decl_start), doc)
    if in_iface:
        public = "private" not in mods
    else:
        public = bool(re.search(r"\b(public|protected)\b", mods))
    ret = return_type(mods) if kind == "method" and name != "<init>" else None
    index.add(Decl(kind=kind, owner=owner, name=name, params=params, public=public and opub,
                   internal=internal or ointernal, deprecated=deprecated, doc=doc, file="", ret=ret,
                   static=bool(re.search(r"\bstatic\b", mods)), final=bool(re.search(r"\bfinal\b", mods)),
                   tparams=type_params(strip_modifiers(mods)) if kind == "method" else {}))


MODIFIERS = r"\b(public|protected|private|static|final|abstract|default|synchronized|native|strictfp|transient|volatile)\b"


def strip_modifiers(mods):
    t = re.sub(r"@\s*[\w.]+(\s*\([^)]*\))?", " ", mods)
    return re.sub(MODIFIERS, " ", t).strip()


def return_type(mods):
    t = strip_modifiers(mods)
    if t.startswith("<"):  # method type parameters
        t = t[match_close(t, 0, "<", ">") + 1:].strip()
    return erase(t) if t else None


def same_type(a, b):
    if a is None or b is None:
        return True  # unknown: don't block
    tv = lambda x: len(x.rstrip("[]")) <= 2 and x[:1].isupper()
    return a == b or (tv(a) and tv(b))


class Index:
    def __init__(self):
        self.types = {}  # fqn -> Decl
        self.by_simple = collections.defaultdict(list)
        self.members = collections.defaultdict(list)  # (owner_fqn, name) -> [Decl]

    def add(self, d):
        if d.kind == "type":
            fqn = (d.owner + "." if d.owner else "") + d.name
            self.types[fqn] = d
            self.by_simple[d.name].append(fqn)
        else:
            self.members[(d.owner, d.name)].append(d)

    def type(self, fqn):
        return self.types.get(fqn)

    def erased(self, d):
        """`d`'s parameter types with type variables replaced by their erasures: a {@link #save(Object)} names
        `<T> save(T)` by its erasure. Method type variables shadow the enclosing types' ones."""
        scope = {}
        owner = d.owner
        while owner:
            t = self.types.get(owner)
            if t is None:
                break
            for k, v in t.tparams.items():
                scope.setdefault(k, v)
            if not t.inner:
                break
            owner = t.owner
        scope = {**scope, **d.tparams}

        def one(p):
            p = p.replace("...", "[]")
            base = p.rstrip("[]")
            return scope.get(base, base) + p[len(base):]
        return tuple(one(p) for p in d.params)

    def find_member(self, owner, name, params=None):
        cands = self.members.get((owner, name), [])
        if params is None:
            return cands
        params = norm(params)
        exact = [c for c in cands if norm(c.params) == params]
        if exact:
            return exact
        erased = [c for c in cands if c.params is not None and self.erased(c) == params]
        if erased:
            return erased
        # type variables (T, S, ...) and erasure differences: fall back to arity + non-typevar matches
        def tv(x):
            x = x.rstrip("[]")
            return len(x) <= 2 and x[:1].isupper()

        # only a type variable may stand in for another (T vs S); never T for a concrete type
        loose = [c for c in cands if c.params is not None and len(c.params) == len(params) and all(
            a == b or (tv(a) and tv(b)) for a, b in zip(norm(c.params), params))]
        return loose


def build_index(root, modules):
    idx = Index()
    for mod in modules:
        src = root / mod / "src" / "main" / "java"
        if not src.is_dir():
            continue
        for p in sorted(src.rglob("*.java")):
            if p.name in ("package-info.java", "module-info.java"):
                continue
            try:
                index_file(p, src, idx)
            except Exception as ex:  # keep going, but say so
                print(f"warn: could not index {p}: {ex}", file=sys.stderr)
    return idx


# --------------------------------------------------------------------------------------------- revapi parsing

SIG_RE = re.compile(r"^(?P<kind>method|parameter|field|class|interface|enum|@interface|annotation)\s+(?P<rest>.*)$")


def parse_element(s):
    """Parse a revapi element string into (kind, owner_fqn, name, params) ; params are erased simple names."""
    if s is None:
        return None
    s = s.split(" @ ")[0].strip()
    m = SIG_RE.match(s)
    if not m:
        return None
    kind, rest = m.group("kind"), m.group("rest")
    if kind in ("class", "interface", "enum", "@interface", "annotation"):
        fqn = re.sub(r"<.*$", "", rest.split()[0] if rest.split() else rest)
        return ("type", fqn, None, None)
    if kind == "field":
        tok = rest.split()[-1]
        owner, _, name = tok.rpartition(".")
        return ("field", strip_generics(owner), name, None)
    # method / parameter: "<T> ret owner::name(params)"
    rest = rest.replace("===", "")
    dc = rest.find("::")
    paren = rest.find("(", dc)
    name = rest[dc + 2:paren]
    head = rest[:dc]
    owner = strip_generics(split_top(head)[-1])
    params = split_types(rest[paren + 1:rest.rfind(")")])
    return ("method", owner, name, params)


def revapi_return(s):
    if not s or not s.startswith("method "):
        return None
    rest = s.split(" @ ")[0][len("method "):].replace("===", "")
    parts = split_top(rest[:rest.find("::")])
    return erase(parts[-2]) if len(parts) >= 2 else None


def split_types(p):
    """revapi parameter lists are bare types (no names): 'java.util.List<X>, dev.morphia.Foo[]'."""
    parts, depth, cur = [], 0, []
    for ch in p:
        if ch == "<":
            depth += 1
        elif ch == ">":
            depth -= 1
        if ch == "," and depth == 0:
            parts.append("".join(cur))
            cur = []
        else:
            cur.append(ch)
    if "".join(cur).strip():
        parts.append("".join(cur))
    return tuple(erase(x) for x in parts if x.strip())


def split_top(s):
    out, depth, cur = [], 0, []
    for ch in s:
        if ch == "<":
            depth += 1
        elif ch == ">":
            depth -= 1
        if ch == " " and depth == 0:
            if cur:
                out.append("".join(cur))
            cur = []
        else:
            cur.append(ch)
    if cur:
        out.append("".join(cur))
    return out


def strip_generics(s):
    depth, buf = 0, []
    for ch in s:
        if ch == "<":
            depth += 1
        elif ch == ">":
            depth -= 1
        elif depth == 0:
            buf.append(ch)
    return "".join(buf)


def src_class(fqn):
    """Map a binary nested name (a.b.Outer$Inner) to the source form (a.b.Outer.Inner)."""
    return fqn.replace("$", ".")


def source_compat(finding):
    for c in finding.get("classification", []):
        if c["compatibility"] == "SOURCE":
            return c["severity"]
    return None


# --------------------------------------------------------------------------------------------- enrichment

LINK_RE = re.compile(r"\{@link(?:plain)?\s+([\w.]*)(?:#(\w+)(?:\(([^)]*)\))?)?[^}]*\}")


def deprecated_text(doc):
    if not doc:
        return None
    m = re.search(r"@deprecated\b(.*?)(?=\n\s*\*\s*@\w|\*/)", doc, re.S)
    if not m:
        return None
    return re.sub(r"\s*\n\s*\*\s?", " ", m.group(1)).strip() or None


def resolve_links(text, owner, old_idx, new_idx):
    """{@link X#y} targets in a @deprecated note, resolved against master."""
    out = []
    if not text:
        return out
    pkg = owner.rpartition(".")[0]
    for m in LINK_RE.finditer(text):
        tname, member, params = m.group(1), m.group(2), m.group(3)
        if not tname:
            tfqn = owner
        elif "." in tname and tname[0].islower():
            tfqn = tname
        else:
            simple = tname.split(".")[-1]
            cands = new_idx.by_simple.get(simple, []) or old_idx.by_simple.get(simple, [])
            same = [c for c in cands if c.startswith(pkg + ".")]
            tfqn = (same or cands or [tname])[0]
        t = new_idx.type(tfqn)
        target = {"type": tfqn, "member": member, "in_master": False, "public_in_master": False}
        if member:
            # honor the overload the link names; {@link #x(Foo)} must not resolve to an unrelated x()
            lparams = split_types(params) if params is not None else None
            # link params are prior-release types (sortByCount(Expression) is sortByCount(Object) now): when the exact
            # overload is gone, consider them all and let accepts() decide whether old calls still bind
            ms = new_idx.find_member(tfqn, member, lparams)
            if not ms:
                ms = [x for x in new_idx.find_member(tfqn, member)
                      if lparams is None or (x.params is not None and accepts(x.params, lparams))]
            pub = [x for x in ms if x.public and not x.internal]
            target["overloads"] = [{"params": list(x.params), "ret": x.ret} for x in pub if x.params is not None]
            if ms:
                target["in_master"] = True
                target["public_in_master"] = bool(pub)
        elif t:
            target["in_master"] = True
            target["public_in_master"] = t.public and not t.internal
        out.append(target)
    return out


class Recipes:
    def __init__(self, repo):
        self.files = []
        for d in ("rewrite/src/main", "upgrading"):
            base = repo / d
            if base.is_dir():
                for p in base.rglob("*"):
                    if p.is_file() and p.suffix in (".java", ".kt", ".yml", ".yaml"):
                        self.files.append((str(p.relative_to(repo)), p.read_text(errors="replace")))

    def mentions(self, owner, name):
        simple = owner.split(".")[-1]
        hits = []
        for rel, text in self.files:
            if owner in text or re.search(r"\b" + re.escape(simple) + r"\b", text):
                if name is None or name == "<init>" or re.search(r"\b" + re.escape(name) + r"\b", text):
                    if name is not None or owner in text:
                        hits.append(rel)
        return hits


def status_in(idx, el):
    """'public' | 'internal' | 'nonpublic' | 'missing' for a parsed element in an index."""
    kind, owner, name, params = el
    owner = src_class(owner)
    if kind == "type":
        t = idx.type(owner)
        if not t:
            return "missing", None
        return ("internal" if t.internal else "public" if t.public else "nonpublic"), t
    t = idx.type(owner)
    if not t:
        return "missing", None
    ms = idx.find_member(owner, name, params if kind == "method" else None)
    if not ms:
        return "missing", None
    pub = [m for m in ms if m.public]
    if not pub:
        return "nonpublic", ms[0]
    if all(m.internal for m in pub):
        return "internal", pub[0]
    return "public", next(m for m in pub if not m.internal)


GROUP_PRIORITY = ["java.class.removed", "java.method.removed", "java.field.removed", "java.field.removedWithConstant",
                  "java.method.numberOfParametersChanged", "java.method.parameterTypeChanged",
                  "java.method.returnTypeChanged", "java.field.typeChanged", "java.method.visibilityReduced"]


def enrich(repo, modules, old_root):
    old_idx = build_index(old_root, OLD_SRC)
    new_idx = build_index(repo, NEW_SRC)
    recipes = Recipes(repo)
    added_types = collections.defaultdict(list)
    raw = []
    for mod in modules:
        path = repo / mod / "target" / "revapi.json"
        if not path.exists():
            raise SystemExit(f"missing {path}: run revapi first (rewrite/bin/api-drift without --skip-revapi)")
        findings = json.load(open(path))
        check_baseline(path, findings)
        for f in findings:
            f["module"] = mod
            raw.append(f)
            if f["code"] == "java.class.added":
                el = parse_element(f["new"])
                if el:
                    added_types[el[1].split(".")[-1].split("$")[-1]].append(el[1])

    # group findings by the old element (or new, for additions)
    groups = collections.OrderedDict()
    for f in raw:
        key = f["old"] or ("+" + (f["new"] or ""))
        if f["code"].startswith("java.method.") or f["code"].startswith("java.element.") or \
                f["code"].startswith("java.annotation."):
            # parameter-level findings belong to their method
            el = parse_element(f["old"]) if f["old"] else None
            if el and el[0] == "method":
                key = "method:" + el[1] + "::" + el[2] + "(" + ",".join(el[3]) + ")" + \
                      ("@" + exposed_via(f["old"]) if exposed_via(f["old"]) else "")
        groups.setdefault(key, []).append(f)

    changes = []
    for gkey, fs in groups.items():
        mod = ",".join(sorted({f["module"] for f in fs}, key=MODULES.index))
        codes = sorted({f["code"] for f in fs})
        primary = min(fs, key=lambda f: GROUP_PRIORITY.index(f["code"]) if f["code"] in GROUP_PRIORITY else 99)
        old_el = parse_element(primary["old"])
        new_el = parse_element(primary["new"])
        sources = {source_compat(f) for f in fs}
        worst = "BREAKING" if "BREAKING" in sources else "POTENTIALLY_BREAKING" if "POTENTIALLY_BREAKING" in sources \
            else "NON_BREAKING" if "NON_BREAKING" in sources else "EQUIVALENT"
        c = {
            "module": mod,
            "codes": codes,
            "old": primary["old"],
            "new": primary["new"],
            "source": worst,
            "binary": next((x["severity"] for f in fs for x in f["classification"] if x["compatibility"] == "BINARY"),
                           None),
        }
        if old_el is None:
            c["bucket"] = "addition" if primary["old"] is None else "unparsed"
            if primary["old"] is None and worst not in SOURCE_SAFE:
                # e.g. a new abstract method on an interface users implement
                c["bucket"], c["why"] = "doc:implementors", "breaking addition: " + ", ".join(codes)
                if new_el:
                    c["element"] = {"kind": new_el[0], "owner": new_el[1], "name": new_el[2],
                                    "params": list(new_el[3]) if new_el[3] else new_el[3]}
                # an inherited addition (AutoCloseable.close() @ Aggregation) belongs to the type that exposes it
                c["exposed_via"] = exposed_via(primary["new"])
                c["old"] = "(added) " + (primary["new"] or "")
            changes.append(c)
            continue
        c["exposed_via"] = exposed_via(primary["old"])
        c["old_return"] = revapi_return(primary["old"])
        kind, owner, name, params = old_el
        c["element"] = {"kind": kind, "owner": owner, "name": name, "params": list(params) if params else params}
        ost, odecl = status_in(old_idx, old_el)
        nst, ndecl = status_in(new_idx, old_el)
        c["old_status"], c["master_status"] = ost, nst
        owner_old = old_idx.type(src_class(owner))
        dep = bool(odecl and odecl.deprecated) or bool(owner_old and owner_old.deprecated)
        dtext = deprecated_text(odecl.doc if odecl else None) or (
            deprecated_text(owner_old.doc) if owner_old and kind != "type" else None)
        c["deprecated_in_baseline"] = dep
        c["deprecated_note"] = dtext
        c["replacements"] = resolve_links(dtext, src_class(owner), old_idx, new_idx)
        c["recipe_mentions"] = recipes.mentions(src_class(owner), None if kind == "type" else name)
        c["old_static"] = bool(odecl and odecl.static)
        c["_odecl"] = odecl
        classify(c, old_el, new_el, nst, old_idx, new_idx, added_types)
        c.pop("_odecl", None)
        changes.append(c)
    return changes


def accepts(new, old):
    """Would a call written against `old` parameter types still bind to `new`? Handles widening to Object
    and a trailing varargs parameter (which erases to X[] and may absorb zero or more old arguments)."""
    prims = {"int", "long", "double", "float", "boolean", "char", "short", "byte"}

    def ok(n, o):
        n = n.replace("...", "[]")
        return n == o or (n == "Object" and True) or (
                n == "Object[]" and o.endswith("[]") and o[:-2] not in prims)

    if len(new) == len(old) and all(ok(n, o) for n, o in zip(new, old)):
        return True
    if new and new[-1].endswith("..."):
        head, var = new[:-1], new[-1][:-3]
        if len(old) >= len(head) and all(ok(n, o) for n, o in zip(head, old)):
            return all(ok(var, o) for o in old[len(head):])
    return False


def exposed_via(s):
    """revapi suffixes inherited members with ' @ <exposing type>'."""
    return s.split(" @ ", 1)[1].strip() if s and " @ " in s else None


def classify(c, old_el, new_el, nst, old_idx, new_idx, added_types):
    kind, owner, name, params = old_el
    codes = set(c["codes"])
    removed = bool(codes & {"java.class.removed", "java.method.removed", "java.field.removed",
                            "java.field.removedWithConstant"})
    good_repl = [r for r in c["replacements"] if r["public_in_master"]]

    if c["source"] in SOURCE_SAFE:
        c["bucket"], c["why"] = "no-action", "source-compatible (recompile only)"
        return
    if codes <= {"java.annotation.attributeValueChanged"}:
        c["bucket"], c["why"] = "no-action", "annotation value change (kotlin.Metadata etc.)"
        return
    via = c.get("exposed_via")
    if via and removed:
        vt = new_idx.type(src_class(strip_generics(via)))
        if vt and vt.public and not vt.internal:
            c["bucket"] = "verify:inherited"
            c["why"] = f"declared in {owner}, inherited by public {via}; check master still exposes it"
        else:
            c["bucket"], c["why"] = "doc:covered-by-type", f"inherited by {via}, which is itself gone/internal"
        return
    if c.get("old_status") == "internal":
        c["bucket"], c["why"] = "no-action", f"already internal/@hidden in {SERIES}"
        return
    if not owner.startswith("dev.morphia."):
        c["bucket"] = "doc:driver-superclass"
        c["why"] = "inherited driver method no longer exposed: " + (c["old"].split(" @ ")[-1] if " @ " in c["old"] else "")
        return
    if removed and nst == "public":
        c["bucket"] = "verify:still-public"
        c["why"] = "revapi says removed, but master still declares it publicly (moved artifact, e.g. morphia-annotations)"
        return
    if nst == "internal":
        c["bucket"] = "doc:internalized"
        c["why"] = "still in master but @MorphiaInternal/@hidden/internal"
        if good_repl:
            c["bucket"], c["why"] = "recipe:replacement", f"internalized; {SERIES} @deprecated names a public replacement"
        return
    if kind == "type" and removed:
        simple = owner.split(".")[-1].split("$")[-1]
        moved = [f for f in new_idx.by_simple.get(simple, []) if f != src_class(owner)
                 and new_idx.type(f).public and not new_idx.type(f).internal]
        if moved:
            c["moved_to"] = moved
            new_only = [m for m in moved if not old_idx.type(m)]
            if not new_only:
                c["bucket"] = "manual:same-name-type"
                c["why"] = f"a same-named type exists, but it already existed in {BASELINE} (different API, not a move)"
                return
            c["moved_to"] = new_only
            c["bucket"] = "recipe:changeType" if len(new_only) == 1 else "manual:ambiguous-move"
            c["why"] = "same simple name is public elsewhere in master"
            return
        if good_repl:
            c["bucket"], c["why"] = "recipe:replacement", f"{SERIES} @deprecated names a public replacement"
            return
        c["bucket"] = "doc:removed-deprecated" if c["deprecated_in_baseline"] else "doc:removed-without-deprecation"
        c["why"] = "type gone from master"
        return
    if kind in ("method", "field") and (removed or nst == "missing"):
        if good_repl:
            r = good_repl[0]
            same_owner = r["type"] == src_class(owner)
            bind = [o for o in r.get("overloads", []) if accepts(tuple(o["params"]), params)] if kind == "method" else []
            keeps = [o for o in bind if same_type(o["ret"], c.get("old_return"))]
            c["bucket"] = "recipe:changeMethodName" if (kind == "method" and r["member"] and same_owner
                                                        and r["member"] != name and keeps) else "recipe:replacement"
            c["why"] = f"{SERIES} @deprecated names a public replacement"
            if bind and not keeps:
                c["why"] += f" (return type changes: {c.get('old_return')} -> {bind[0]['ret']})"
            return
        if kind == "method":
            # an overload survived with different params: callers may still compile with an adjusted argument
            others = [m for m in new_idx.find_member(src_class(owner), name) if m.public and not m.internal]
            if others:
                if "java.method.returnTypeChanged" in codes:
                    c["bucket"], c["why"] = "manual:type-changed", "params widened but return type changed"
                    return
                c["overloads"] = [list(o.params) for o in others]
                accepting = [o for o in others if accepts(o.params, params)]
                if accepting:
                    c["new_params"] = list(accepting[0].params)
                    odecl = c.get("_odecl")
                    owner_old = old_idx.type(src_class(owner))
                    overridable = name != "<init>" and not (odecl and (odecl.static or odecl.final)) and not (
                            owner_old and owner_old.final)
                    if overridable:
                        c["bucket"] = "doc:overriders"
                        c["why"] = "params widened: callers compile, but subclasses overriding the old signature break"
                    else:
                        c["bucket"], c["why"] = "no-action", "parameters widened to Object; callers still compile"
                    return
                c["bucket"] = "manual:overload-changed"
                c["why"] = "same-name public overload(s) remain: " + "; ".join(
                    "(" + ",".join(o.params) + ")" for o in others)
                return
        c["bucket"] = "doc:removed-deprecated" if c["deprecated_in_baseline"] else "doc:removed-without-deprecation"
        c["why"] = "no replacement named"
        return
    if codes & {"java.method.returnTypeChanged", "java.field.typeChanged"}:
        c["bucket"], c["why"] = "manual:type-changed", "return/field type changed"
        return
    if codes & {"java.method.visibilityReduced"}:
        c["bucket"], c["why"] = "doc:visibility-reduced", "no longer callable from user code"
        if good_repl:
            c["bucket"] = "recipe:replacement"
        return
    if codes & {"java.method.addedToInterface", "java.method.nowAbstract", "java.method.noLongerDefault"}:
        c["bucket"], c["why"] = "doc:implementors", "affects user implementations only"
        return
    c["bucket"], c["why"] = "manual:other", ", ".join(sorted(codes))


# --------------------------------------------------------------------------------------------- report

def render(changes, out_md):
    actionable = [c for c in changes if c["bucket"] not in ("addition",)]
    counts = collections.Counter(c["bucket"] for c in actionable)
    covered = collections.Counter(c["bucket"] for c in actionable if c.get("recipe_mentions"))
    lines = [f"# revapi {BASELINE} → this checkout: enriched migration worklist", "",
             f"{len(actionable)} grouped changes from {sum(1 for _ in changes)} revapi groups "
             f"(additions excluded).", "",
             "| bucket | changes | recipe mentions it |", "|---|---|---|"]
    order = sorted(counts, key=lambda b: (b.split(":")[0] != "recipe", b.split(":")[0] != "doc",
                                          b.split(":")[0] != "manual", b))
    for b in order:
        lines.append(f"| {b} | {counts[b]} | {covered[b]} |")
    auto = sum(v for k, v in counts.items() if k.startswith("recipe:") or k.startswith("doc:") or k == "no-action")
    lines += ["", f"Classified mechanically (recipe/doc/no-action): **{auto}/{len(actionable)}**; "
                  f"needs a person: **{sum(v for k, v in counts.items() if k.startswith('manual:'))}**; "
                  f"needs a check of master (inheritance / moved artifact): "
                  f"**{sum(v for k, v in counts.items() if k.startswith('verify:'))}**.", ""]
    for b in order:
        if b == "no-action":
            continue
        lines += [f"## {b} ({counts[b]})", ""]
        for c in sorted((c for c in actionable if c["bucket"] == b), key=lambda c: c["old"] or ""):
            mark = " ✅" if c.get("recipe_mentions") else ""
            extra = []
            if c.get("moved_to"):
                extra.append("→ " + ", ".join(f"`{m}`" for m in c["moved_to"]))
            for r in c.get("replacements", []):
                if r["public_in_master"]:
                    extra.append(f"→ `{r['type'].split('.')[-1]}{'#' + r['member'] if r['member'] else ''}`")
            if b.startswith("manual:") and c.get("why"):
                extra.append(c["why"])
            elif b.startswith("doc:") and c.get("deprecated_note") and not c.get("replacements"):
                extra.append("“" + c["deprecated_note"][:120] + "”")
            dep = " *(dep)*" if c.get("deprecated_in_baseline") else ""
            lines.append(f"- `{c['old']}`{dep}{mark}" + (" — " + " · ".join(extra) if extra else ""))
        lines.append("")
    out_md.write_text("\n".join(lines))
    return counts, covered


def check_baseline(path, findings):
    """Every finding names the old archive revapi compared against: it must be the --baseline release, or a cached
    report from another baseline would be classified against the wrong release's sources."""
    old = {a["value"].rsplit(":", 1)[-1] for f in findings for a in f.get("attachments", [])
           if a.get("name") == "oldArchive" and "morphia" in a.get("value", "")}
    if old and old != {BASELINE}:
        raise SystemExit(f"{path} compares against {', '.join(sorted(old))}, not --baseline {BASELINE}: rerun revapi "
                         f"(rewrite/bin/api-drift without --skip-revapi) or pass --baseline {min(old)}")


def series(version):
    """'2.5.3' -> '2.5'"""
    if not re.fullmatch(r"\d+\.\d+\.\d+", version):
        raise SystemExit(f"--baseline must be a release version such as 2.5.3, not {version!r}")
    return version.rsplit(".", 1)[0]


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--repo", type=Path, default=REPO)
    ap.add_argument("--baseline", required=True, help="the release revapi compared against, e.g. 2.5.3")
    ap.add_argument("--old-src", type=Path, help="that release's sources (core/kotlin/validation/util src/main); "
                                                  "default: rewrite/target/api-drift/baseline-v<baseline>")
    ap.add_argument("--out", type=Path, default=WORK / "reports")
    args = ap.parse_args()
    global BASELINE, SERIES
    BASELINE, SERIES = args.baseline, series(args.baseline)
    args.old_src = args.old_src or WORK / f"baseline-v{BASELINE}"
    changes = enrich(args.repo.resolve(), MODULES, args.old_src.resolve())
    args.out.mkdir(parents=True, exist_ok=True)
    (args.out / "revapi-enriched.json").write_text(json.dumps(changes, indent=1))
    (args.out / "meta.json").write_text(json.dumps({"baseline": BASELINE}) + "\n")
    counts, covered = render(changes, args.out / "revapi-enriched.md")
    for b, n in sorted(counts.items()):
        print(f"{n:5d}  {b}  ({covered[b]} with recipe mentions)")


if __name__ == "__main__":
    main()
