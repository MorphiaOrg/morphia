#!/usr/bin/env bash
# Usage: audits/bin/bump-pr.sh <discovery-dir> <out-file>
#
# Opens or updates the weekly docs bump PR from the bundle discover.sh wrote into <discovery-dir>
# (bump.patch, bump-body.md, bump.json): one commit on audits/docs-bump moving the operator docs pin
# to the docs head with the inventory and scenarios extracted there. Run from a checkout of the
# default branch whose origin is the repository. It runs no build and nothing from the patch,
# which it treats as data limited to the pin, the inventory and scenario.json files.
#
# The branch is the bot's while its tip is a bot commit: a Docs-Bump-Tree trailer equal to the
# commit's own tree. Once someone pushes to it (or amends it), it's left alone and the PR gets one
# comment per docs head instead. Every push and delete is leased on the tip seen, so a push made
# meanwhile wins.
#
# Writes published=true to <out-file> once the PR's description holds this run's body, so Publish
# can leave out what the PR carries; it's false otherwise. Env: GH_TOKEN (empty: publish nothing),
# GITHUB_REPOSITORY (OWNER/REPO), DEFAULT_BRANCH.
set -euo pipefail

[ $# -eq 2 ] || { sed -n 2,18p "$0" >&2; exit 2; }
dir=$1
out=$2
mkdir -p "$(dirname "$out")"
echo published=false > "$out"
branch=audits/docs-bump
repo=${GITHUB_REPOSITORY:?}
default=${DEFAULT_BRANCH:?}

notice() {
    echo "$1" >&2
    if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then echo "- $1" >> "$GITHUB_STEP_SUMMARY"; fi
}
die() { echo "$1" >&2; exit 1; }

# 1. Preflight.
if [ -z "${GH_TOKEN:-}" ]; then
    notice "No write token, so the docs bump PR wasn't published."
    exit 0
fi
[ -f "$dir/bump.json" ] || die "$dir/bump.json is missing: discovery didn't finish"
field() { jq -er --arg k "$1" '.[$k] | tostring' "$dir/bump.json"; }
docs=$(field docs)
previous=$(field previous)
base=$(field base)
empty=$(field empty)
milestone=$(field milestone)
for sha in "$docs" "$previous" "$base"; do
    [[ $sha =~ ^[0-9a-f]{40}$ ]] || die "bump.json holds a malformed commit: $sha"
done
[[ $milestone =~ ^[0-9]+[.][0-9]+[.][0-9]+$ ]] || die "bump.json holds a malformed milestone: $milestone"
[[ $empty == true || $empty == false ]] || die "bump.json holds a malformed empty flag: $empty"
patch=$dir/bump.patch
body=$dir/bump-body.md
[ -f "$body" ] || die "$body is missing"
if [ "$empty" = false ]; then
    # Every path the patch names, a rename's both sides included, must be one the bump may touch.
    git apply --numstat -z "$patch" | python3 -I -c '
import re, sys
data = sys.stdin.buffer.read().decode().split("\0")
paths, i = [], 0
while i < len(data) and data[i]:
    fields = data[i].split("\t")
    if fields[2]:
        paths.append(fields[2]); i += 1
    else:
        paths += [data[i + 1], data[i + 2]]; i += 3
allowed = re.compile(r"audits/config/manual-baseline-sources\.json|audits/catalog/documented-examples\.json"
                     r"|core/src/test/resources/dev/morphia/test/.+/scenario\.json")
bad = [p for p in paths if not allowed.fullmatch(p)]
if not paths or bad:
    sys.exit("the bump patch touches paths it may not: " + ", ".join(bad or ["(none)"]))
'
    # New files are plain files; nothing changes a mode or copies.
    if git apply --summary "$patch" | grep -Ev '^ (create|delete) mode 100644 |^ rename ' | grep -q .; then
        die "the bump patch changes a file mode or copies a file"
    fi
fi

# 2. The patch is against the default branch as discovery saw it; anything newer may have changed
# what extraction read, so this run waits for the next.
git fetch -q origin "$default"
if [ "$(git rev-parse "origin/$default")" != "$base" ]; then
    notice "$default moved since discovery ran, so the docs bump waits for the next run."
    exit 0
fi

# 3. The branch, if it exists.
tip=
set +e
git ls-remote --exit-code origin "refs/heads/$branch" > /dev/null
found=$?
set -e
if [ $found -eq 0 ]; then
    git fetch -q origin "+refs/heads/$branch:refs/remotes/origin/$branch"
    tip=$(git rev-parse "origin/$branch")
elif [ $found -ne 2 ]; then
    die "couldn't look up $branch"
fi

# 4. Its open PR.
pr=$(gh pr list --repo "$repo" --head "$branch" --state open --json number | jq -r '.[0].number // empty')

# 5. Whose branch it is.
bots() {
    local tree
    tree=$(git log -1 --format='%(trailers:key=Docs-Bump-Tree,valueonly)' "$1" | sed '/^$/d')
    [ -n "$tree" ] && [ "$tree" = "$(git rev-parse "$1^{tree}")" ]
}
lease() { echo "--force-with-lease=refs/heads/$branch:$1"; }
if [ -n "$tip" ] && ! bots "$tip"; then
    if [ -n "$pr" ]; then
        # Someone's work is on it: leave it, and say once per docs head that it wasn't regenerated.
        last=$(git log --format='%(trailers:key=Docs-Bump,valueonly)' "origin/$default..$tip" | sed '/^$/d' | head -1)
        if [ "$last" != "$docs" ]; then
            me=$(gh api user --jq .login)
            marker="<!-- docs-bump:$docs -->"
            said=$(gh api "repos/$repo/issues/$pr/comments" --paginate \
                | jq -r --arg me "$me" --arg m "$marker" '.[] | select(.user.login == $me) | .body | select(contains($m))')
            if [ -z "$said" ]; then
                gh pr comment "$pr" --repo "$repo" --body "The docs head is now mongodb/docs \`${docs:0:10}\`. This branch wasn't regenerated because it carries commits that aren't the bot's: merge it, or close it and delete the branch, and the next run opens a fresh bump. $marker"
            fi
        fi
        notice "$branch carries someone's commits, so it wasn't regenerated."
        exit 0
    fi
    if git merge-base --is-ancestor "$tip" "origin/$default"; then
        # Merged, or never ahead of the default branch: nothing on it is lost by starting over.
        git push -q "$(lease "$tip")" origin ":refs/heads/$branch"
        tip=
    else
        notice "$branch carries unmerged commits and has no open PR; it's left for a person."
        exit 1
    fi
fi

if [ "$empty" = true ]; then
    # Nothing to bump. The branch goes first, so a push made meanwhile keeps its PR open.
    if [ -n "$tip" ]; then git push -q "$(lease "$tip")" origin ":refs/heads/$branch"; fi
    if [ -n "$pr" ]; then
        gh pr close "$pr" --repo "$repo" --comment "The docs pin is already at the docs head; nothing to bump."
    fi
    exit 0
fi

# 6. The milestone the PR joins, created if this release has none yet.
number=$(gh api "repos/$repo/milestones?state=all&per_page=100" --paginate \
    | jq -r --arg t "$milestone" '.[] | select(.title == $t) | .number' | head -1)
if [ -z "$number" ]; then gh api -X POST "repos/$repo/milestones" -f "title=$milestone" > /dev/null; fi

# 7. One commit on the default branch, recording the docs head and its own tree.
git checkout -q --detach "$base"
git apply --index --binary "$patch"
tree=$(git write-tree)
git -c user.name=morphia-audits -c user.email=morphia-audits@users.noreply.github.com \
    commit -q -m "Bump the operator docs pin to ${docs:0:10}

Moves the operator docs pin from mongodb/docs $previous
to $docs, with the inventory and scenarios extracted there.

Docs-Bump: $docs
Docs-Bump-Tree: $tree"
git push -q "$(lease "$tip")" origin "HEAD:refs/heads/$branch"

# 8-10. The PR. Published once its description holds this run's body.
title="Bump the operator docs pin to mongodb/docs ${docs:0:10}"
if [ -z "$pr" ]; then
    gh pr create --repo "$repo" --base "$default" --head "$branch" --title "$title" \
        --body-file "$body" --milestone "$milestone" > /dev/null
    echo published=true > "$out"
else
    gh pr edit "$pr" --repo "$repo" --body-file "$body" > /dev/null
    echo published=true > "$out"
    gh pr edit "$pr" --repo "$repo" --title "$title" --milestone "$milestone" > /dev/null
fi
