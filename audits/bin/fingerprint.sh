#!/usr/bin/env bash
# Usage: audits/bin/fingerprint.sh [--docs <docs-checkout>] [--value <text>]... [<pathspec>...]
#
# Prints one SHA-256 over the content of every file the git pathspecs match (relative to the
# repository root; tracked or untracked, minus what git ignores), the docs checkout's commit, and
# each value.
# The Makefile stores a stage's fingerprint after it runs, and skips the stage while the
# fingerprint is unchanged. It hashes content, not timestamps, so a branch switch that touches
# files without changing them doesn't count as a change, and one that does change them always does.
set -euo pipefail

usage() { sed -n 2,9p "$0" >&2; exit 2; }
root=$(cd "$(dirname "$0")/../.." && pwd)

header=()
while [ $# -gt 0 ]; do
    case $1 in
        --docs) [ $# -ge 2 ] || usage; header+=("docs $(git -C "$2" rev-parse HEAD)"); shift 2 ;;
        --value) [ $# -ge 2 ] || usage; header+=("value $2"); shift 2 ;;
        *) break ;;
    esac
done
cd "$root"
# Tracked files deleted from the working tree are listed too; only the ones on disk count.
files= hashes=
if [ $# -gt 0 ]; then
    files=$(git -c core.quotePath=false ls-files -co --exclude-standard -- "$@" | sort -u \
        | while IFS= read -r f; do if [ -f "$f" ]; then echo "$f"; fi; done)
fi
# Hashed apart from the paste below, so a failure stops the script instead of hashing less.
if [ -n "$files" ]; then hashes=$(git hash-object --stdin-paths <<< "$files"); fi

{
    if [ ${#header[@]} -gt 0 ]; then printf '%s\n' "${header[@]}"; fi
    if [ -n "$files" ]; then paste <(echo "$files") <(echo "$hashes"); fi
} | sha256sum | cut -d' ' -f1
