#!/bin/bash
# Reports, per sponsorblock file, (a) what changed upstream since the
# import commit, (b) how the current tree differs from upstream,
# and (c) upstream files that were added or removed since the import and
# are not mirrored locally.
# Package lines are normalized away: upstream lives in
# org.schabi.newpipe.extractor.sponsorblock, this library renamed its
# package to com.github.bravepipeproject.skipproviders.segments before publishing.
# Set GITHUB_TOKEN to avoid the unauthenticated GitHub API rate limit.
# Usage: scripts/check-upstream-diff.sh [upstream-ref]   (default: main)
set -euo pipefail

REF="${1:-main}"
REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
UPSTREAM_REPO="InfinityLoop1308/PipePipeExtractor"
PKG="extractor/src/main/java/org/schabi/newpipe/extractor/sponsorblock"
IMPORT_LOCAL="segments/src/main/java/com/github/bravepipeproject/skipproviders/segments"
LOCAL="segments/src/main/java/com/github/bravepipeproject/skipproviders/segments"
BASE="https://raw.githubusercontent.com/${UPSTREAM_REPO}/${REF}/${PKG}"
API_URL="https://api.github.com/repos/${UPSTREAM_REPO}/contents/${PKG}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

normalize() { sed '/^package /d' "$1" > "$2"; }

contains() { case " $1 " in *" $2 "*) return 0 ;; *) return 1 ;; esac; }

local_name() { case "$1" in
  SponsorBlockAction.java) echo "SegmentAction.java" ;;
  SponsorBlockApiSettings.java) echo "SegmentApiSettings.java" ;;
  SponsorBlockCategory.java) echo "SegmentCategory.java" ;;
  SponsorBlockSegment.java) echo "VideoSegment.java" ;;
  SponsorBlockExtractorHelper.java) echo "SponsorBlockProtocolClient.java" ;;
  *) echo "$1" ;;
esac; }
upstream_name() { case "$1" in
  SegmentAction.java) echo "SponsorBlockAction.java" ;;
  SegmentApiSettings.java) echo "SponsorBlockApiSettings.java" ;;
  SegmentCategory.java) echo "SponsorBlockCategory.java" ;;
  VideoSegment.java) echo "SponsorBlockSegment.java" ;;
  SponsorBlockProtocolClient.java) echo "SponsorBlockExtractorHelper.java" ;;
  *) echo "$1" ;;
esac; }

# The import commit: last commit that only added upstream files
# (already in the segments module).
IMPORT_COMMIT="$(git -C "$REPO_ROOT" log --format=%H --diff-filter=A -- \
    "$IMPORT_LOCAL/SegmentCategory.java" | tail -1)"
IMPORT_LOCAL_FILES="$(git -C "$REPO_ROOT" ls-tree -r --name-only \
    "$IMPORT_COMMIT" -- "$IMPORT_LOCAL" 2>/dev/null \
    | sed 's|.*/||' | sort -u)"
IMPORT_SPACE=" $(printf '%s' "$IMPORT_LOCAL_FILES" | tr '\n' ' ') "

# List the upstream package dynamically so newly added/removed upstream
# files are visible, not just the files already imported locally.
CURL_OPTS=(-sfG --data-urlencode "ref=${REF}")
if [ -n "${GITHUB_TOKEN:-}" ]; then
    CURL_OPTS+=(-H "Authorization: Bearer ${GITHUB_TOKEN}")
fi
if ! UPSTREAM_JSON="$(curl "${CURL_OPTS[@]}" "$API_URL")"; then
    echo "ERROR: could not list upstream package ${PKG} at ${REF}" >&2
    echo "       (GitHub API rate limit? set GITHUB_TOKEN)" >&2
    exit 1
fi
UPSTREAM_FILES="$(printf '%s' "$UPSTREAM_JSON" | python3 -c '
import json, sys
items = json.load(sys.stdin)
print("\n".join(sorted(item["name"] for item in items
    if item.get("type") == "file" and item["name"].endswith(".java"))))
')"
UPSTREAM_SPACE=" $(printf '%s' "$UPSTREAM_FILES" | tr '\n' ' ') "

echo "Upstream ref:        $REF"
echo "Verbatim import:     ${IMPORT_COMMIT:0:12}"
echo

while IFS= read -r f; do
    [ -z "$f" ] && continue
    local_f="$(local_name "$f")"
    if ! [ -f "$REPO_ROOT/$LOCAL/$local_f" ]; then
        if contains "$IMPORT_SPACE" "$upstream_f"; then
            echo "== $f: upstream file missing locally (existed at import)"
        else
            echo "== $f: NEW upstream file (not imported locally)"
        fi
        continue
    fi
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
    normalize "$REPO_ROOT/$LOCAL/$local_f" "$TMP/local.norm"
    if diff -q "$TMP/upstream.norm" "$TMP/local.norm" >/dev/null; then
        echo "   upstream vs HEAD:   identical (package line aside)"
    else
        echo "   upstream vs HEAD:   differs (adaptation + any upstream delta):"
        git diff --no-index --stat "$TMP/upstream.norm" "$TMP/local.norm" | sed 's/^/     /' || true
    fi
done <<< "$UPSTREAM_FILES"

echo
echo "== files only present locally"
for path in $(find "$REPO_ROOT/$LOCAL" -name '*.java' | sort); do
    [ -e "$path" ] || continue
    f="$(basename "$path")"
    upstream_f="$(upstream_name "$f")"
    if ! contains "$UPSTREAM_SPACE" "$upstream_f"; then
        if contains "$IMPORT_SPACE" "$upstream_f"; then
            echo "   $f (removed upstream since import)"
        else
            echo "   $f (no upstream counterpart in sponsorblock dir)"
        fi
    fi
done
