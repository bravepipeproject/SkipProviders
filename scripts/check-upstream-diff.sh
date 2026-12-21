#!/bin/bash
# Reports, per sponsorblock file, (a) what changed upstream since the
# import commit and (b) how the current tree differs from upstream.
# Package lines are normalized away: upstream lives in
# org.schabi.newpipe.extractor.sponsorblock, this library renamed its
# package to com.github.bravepipeproject.skipproviders.segments before publishing.
# Usage: scripts/check-upstream-diff.sh [upstream-ref]   (default: main)
set -euo pipefail

REF="${1:-main}"
REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PKG="extractor/src/main/java/org/schabi/newpipe/extractor/sponsorblock"
IMPORT_LOCAL="segments/src/main/java/com/github/bravepipeproject/skipproviders/segments"
LOCAL="segments/src/main/java/com/github/bravepipeproject/skipproviders/segments"
BASE="https://raw.githubusercontent.com/InfinityLoop1308/PipePipeExtractor/${REF}/${PKG}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

normalize() { sed '/^package /d' "$1" > "$2"; }

# The import commit: last commit that only added upstream files
# (already in the segments module).
IMPORT_COMMIT="$(git -C "$REPO_ROOT" log --format=%H --diff-filter=A -- \
    "$IMPORT_LOCAL/SegmentCategory.java" | tail -1)"
echo "Upstream ref:        $REF"
echo "Verbatim import:     ${IMPORT_COMMIT:0:12}"
echo

for f in SegmentAction.java SegmentCategory.java \
         VideoSegment.java SegmentApiSettings.java \
         SponsorBlockProtocolClient.java; do
    if ! curl -sf "$BASE/$f" -o "$TMP/upstream.java"; then
        echo "== $f: NOT FOUND upstream at $REF (deleted or renamed?)"
        continue
    fi
    normalize "$TMP/upstream.java" "$TMP/upstream.norm"
    echo "== $f"
    if git -C "$REPO_ROOT" show "${IMPORT_COMMIT}:${IMPORT_LOCAL}/${f}" > "$TMP/import.java" 2>/dev/null; then
        normalize "$TMP/import.java" "$TMP/import.norm"
        if diff -q "$TMP/import.norm" "$TMP/upstream.norm" >/dev/null; then
            echo "   upstream vs import: unchanged"
        else
            echo "   upstream vs import: CHANGED since import:"
            git diff --no-index --stat "$TMP/import.norm" "$TMP/upstream.norm" | sed 's/^/     /' || true
        fi
    fi
    normalize "$REPO_ROOT/$LOCAL/$f" "$TMP/local.norm"
    if diff -q "$TMP/upstream.norm" "$TMP/local.norm" >/dev/null; then
        echo "   upstream vs HEAD:   identical (package line aside)"
    else
        echo "   upstream vs HEAD:   differs (adaptation + any upstream delta):"
        git diff --no-index --stat "$TMP/upstream.norm" "$TMP/local.norm" | sed 's/^/     /' || true
    fi
done

echo
echo "== files only present locally"
for f in "$REPO_ROOT/$LOCAL"/*.java; do
    name="$(basename "$f")"
    curl -sfI "$BASE/$name" >/dev/null 2>&1 || echo "   $name (no upstream counterpart in sponsorblock dir)"
done
