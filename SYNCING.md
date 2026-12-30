# Syncing from PipePipeExtractor

This library is a decoupled copy of PipePipeExtractor's
`org.schabi.newpipe.extractor.sponsorblock` package (itself imported from
Tubular). History is kept in four layers so upstream changes can be
replayed mechanically:

1. Gradle layout commit — no code (all three modules declared upfront).
2. Import commit — PipePipeExtractor files placed directly in the
   `segments` module with only the package line replaced (otherwise
   verbatim; own artifact identity, no duplicate-class clash if
   upstream ever gains its own sponsorblock package).
3. Rename commit — SponsorBlock* model/helper classes renamed to
   generic names (see the mapping table below); upstream syncs replay
   onto the import commit, then rebase rename + adaptation commits.
4. Adaptation commit(s) — decoupling from the extractor, helper only.

All divergence counts below are measured with the package line normalized
away.

## Current divergence (measured at import)

Import base: PipePipeExtractor `main@3f0e7424adb` (2026‑12‑21; the
sponsorblock directory itself last changed in `cf0574bf04`, 2026‑12‑05).
Synced forward to `main@9aec90c5fff` (2026‑12‑22, "feat(sponsorblock):
request and parse Hook/Greetings segments"): `SegmentCategory`,
`SegmentApiSettings`, and the helper's category list now match that
commit, and the local `Utils.isEnabled` gained the `HOOK` case.

Package layout: `common/` holds the `Fetcher` transport contract plus
internal `BaseUrls`; `segments/` holds the upstream seam in its root
package plus `provider/` (whole provider layer incl. registry/facade),
`cache/`, `skip/`, and `internal/` (`Utils`, public only so subpackages
can share it — not public API); `ratings/` holds the simple
ReturnYouTubeDislike client. Tests mirror the same module/package tree.

| File | State | Lines |
|---|---|---|
| `SegmentAction.java` | identical except package/name | 27 |
| `SegmentCategory.java` | identical except package/name (incl. upstream `HOOK`) | 52 |
| `VideoSegment.java` | identical except package/name | 32 |
| `SegmentApiSettings.java` | identical except package/name (incl. `includeHookCategory`) | 16 |
| `SponsorBlockProtocolClient.java` | adapted (package-normalized vs upstream `main`, 205→365 lines); includes the bsbsb.top branches PipePipeExtractor removed in `cf0574bf04` (re-added for `BilibiliProvider`: no-`userAgent` overloads + header params) and a local failure-propagating public `getSegmentsOrThrow` (provider subpackage only) for `SegmentFetchResult` status reporting (with provider timeout hint); local public timeout-aware submit/vote overloads (provider subpackage only); defensive JSON parsing with segment-range validation/unknown-item skipping; submit/vote query values URL-encoded; imports `internal.Utils` | 365 |
| `Utils.java` | new local file in `segments/internal/` (public only for subpackage sharing, not public API): `encodeUrlUtf8`/`toSha256` copied from upstream `Utils`; local `normalizeSegmentApiUrl` (via `common` `BaseUrls.normalizeBaseUrl`), `withNormalizedApiUrl` (one settings field copy for all providers), `isEnabled`/`hasEnabledCategory` (one category-flag switch), `validateFetchInputs` (shared fetch-input validation), `isValidSegmentRange` (finite/non-negative/non-inverted parsed bounds) | 194 |
| `Fetcher.java` | new in `common/` module, no upstream counterpart (default header overloads throw `UnsupportedOperationException`; timeout-hint overloads default to non-timeout methods) | 104 |
| `BaseUrls.java` | new local file in `common/internal/` (not public API): generic base-URL resolution shared by `segments` (`/api/` logic) and `ratings`; validates absolute http/https URLs with host, rejecting userinfo/query/fragment | 68 |
| `BilibiliProvider.java` | new local provider subclass of `SponsorBlockProtocolProvider` (bsbsb.top; backend currently unavailable upstream, base URL overridable; timeout hint 3 s) | 48 |
| `ReturnYouTubeDislikeClient.java` + `ReturnYouTubeDislikeInfo.java` + `ReturnYouTubeDislikeApiSettings.java` | adapted from TubularExtractor's `returnyoutubedislike` package (PipePipeExtractor has no such package — it hardcodes the fetch in its YouTube extractor); fetch-only, no vote registration; `apiUrl` defaults to `https://returnyoutubedislikeapi.com/` when unset; now in `ratings/` module as a simple client (no provider interface/cache); video ID query-encoded; invalid API URL yields no request | 122 / 25 / 13 |
| `SkipProvider.java` | new local provider interface in `provider/` (`fetchResult`, `submitSegment`, `voteSegment`, `platform` identity, default/effective API URL, `timeoutSeconds`) | 111 |
| `SkipProviders.java` | new local registry/facade in `provider/` (routes only by `serviceId`; only YouTube auto-registered; `getSegmentsResult` result API; optional cache orchestration: key = version+platform+serviceId+cleanVideoId+normalizedApiUrl+category mask, single-flight per key, caches SUCCESS only) | 307 |
| `SponsorBlockServerProvider.java` | new local provider subclass of `SponsorBlockProtocolProvider` (timeout hint 3 s) | 19 |
| `AbstractSkipProvider.java` + `SponsorBlockProtocolProvider.java` | new local provider base classes in `provider/`: shared platform/defaultApiUrl/timeoutSeconds metadata, and shared SponsorBlock-wire fetch/submit/vote plumbing for SponsorBlock server + Bilibili (protocol fetch lives here) | 39 / 79 |
| `MuxCutProvider.java` | new local provider for MuxCut's REST API (not SponsorBlock-wire-compatible); submit/vote unsupported pending format confirmation; extends `AbstractSkipProvider`, retries via `RetryPolicy`/`Retry`, timeout hint 30 s; drops segments with invalid times | 299 |
| `SegmentFetchResult.java` | new local result type for `fetchResult`/`getSegmentsResult` (status + segments + error); Serializable for persistent host caches | 70 |
| `SkipDecider.java` + `SkipDecision.java` | new local pure skip decision helper in `skip/` (SKIP-action segment containing progress -> target millis, forward/rewind; POI ignored) | 57 / 33 |
| `SegmentCache.java` + `CachePolicy.java` | new local cache seam + TTL policy in `cache/` (library owns keys, orchestration, single-flight and success-only storage; host owns bounded storage/expiry) | 46 / 45 |
| `RetryPolicy.java` + `Retry.java` | new local retry policy/budget in `provider/` (attempts, pause, total wall-clock budget) and shared retry loop (retries transport and parse failures) | 62 / 86 |

### Renamed upstream files

The rename commit maps upstream filenames to local filenames below
(the diff script carries the same map):

| Upstream file | Local file |
|---|---|
| `SponsorBlockSegment.java` | `VideoSegment.java` |
| `SponsorBlockCategory.java` | `SegmentCategory.java` |
| `SponsorBlockAction.java` | `SegmentAction.java` |
| `SponsorBlockApiSettings.java` | `SegmentApiSettings.java` |
| `SponsorBlockExtractorHelper.java` | `SponsorBlockProtocolClient.java` |

The helper's core logic (category parameter building, JSON parsing loop)
is textually unchanged. All divergence is at the seams:

| PipePipeExtractor (upstream) | This library |
|---|---|
| package `org.schabi.newpipe.extractor.sponsorblock` | package `com.github.bravepipeproject.skipproviders.segments` (renamed pre-publish; normalize the package line when comparing) |
| `getSegments(StreamExtractor, settings)` | provider `fetchResult(serviceId, videoId, settings, fetcher)` / facade `getSegmentsResult(...)` returning `SegmentFetchResult`; local helper `getSegmentsOrThrow` distinguishes success-empty, disabled, unsupported service and failure |
| `SPONSORBLOCK` media-capability check | caller decides; `serviceId` is stamped on segments |
| `getApiUrl(serviceId)` (YouTube-only map) | `settings.apiUrl` normalized via `Utils.normalizeSegmentApiUrl` (trim, trailing slashes, guaranteed `/api/`), falling back to provider `defaultApiUrl()`; `effectiveApiUrl` reports the same normalized URL |
| `NewPipe.getDownloader().get(url).responseBody()` | `fetcher.get(url)` / `fetcher.get(url, timeoutSeconds)` with provider `timeoutSeconds()` hint (also `submit*/vote*` post with hint) |
| `NewPipe.getDownloader().post(url, null, new byte[0])` → `Response` | `fetcher.post(url)` → `String` |
| `Utils.encodeUrlUtf8` / `Utils.toSha256` | this library's own `internal.Utils` (public only for subpackage sharing), identical call sites; local additions `normalizeSegmentApiUrl`, `withNormalizedApiUrl`, `isEnabled`/`hasEnabledCategory`, `validateFetchInputs` have no upstream counterpart; generic `normalizeBaseUrl` lives in `common.internal.BaseUrls` |
| `submit*(StreamInfo, ...)` + `AntiBotException` | `submit*(videoId, ...)` + `Fetcher`, `IOException` only |
| `userAgent=PipePipe/1.1.0` (submit) | `userAgent=SkipProviders/0.0.1` |
| capability gate + `getApiUrl(serviceId)` in helper | moved to providers: `SponsorBlockServerProvider` (youtube, default `sponsor.ajay.app/api/`), `MuxCutProvider` (rumble), `BilibiliProvider` (bilibili, default `bsbsb.top/api/`, no `userAgent` param + `Origin` header — re-added from PipePipeExtractor `cf0574bf04^`); `SkipProviders` routes only by extractor `serviceId` (platform strings are provider metadata/cache-key identity). Only youtube=0 is auto-registered (universal across forks); rumble/bilibili mappings are explicit host wiring via `registerServiceId` because IDs collide across forks (5 = Bilibili in PipePipeExtractor but BitChute in BravePipeExtractor; rumble=6 per BravePipeExtractor); unknown service ID → UNSUPPORTED_SERVICE |
| `Downloader.get(url, headers)` (Bilibili only, upstream) | `Fetcher.get/post(url, headers[, timeoutSeconds])` header defaults throw `UnsupportedOperationException`; hosts override to send headers (fail loudly otherwise) |

## Sync procedure

1. Run `scripts/check-upstream-diff.sh [upstream-ref]` to see, per file,
   what changed upstream since the import commit and how it differs from
   the adapted tree. (Default ref: `main`.)
2. For the four renamed upstream files: copy the new upstream
    version over the renamed local file, replace its package line with
    `com.github.bravepipeproject.skipproviders.segments` and rename class
    references per the mapping table — they never conflict beyond the
    package line and names. (`scripts/check-upstream-diff.sh` already compares
   with the package line normalized away.)
3. For new upstream files in the package: copy, fix the package line,
   then adapt only if they reference extractor classes (apply the
   mapping table above).
4. For `SponsorBlockProtocolClient.java` changes: cherry-pick/rebase
   workflow — apply the upstream change on top of the import
   commit (already in the segments module), then rebase the
   adaptation commits on top and resolve the seam hunks
   listed above; keep the segments module path and namespace. Expect conflicts only where signatures,
   imports, or fetch lines were touched; parsing-logic hunks apply cleanly.
   Keep upstream variable names and statement flow in adapted code
   (e.g. reassigning `videoId` instead of introducing a new local) —
   every renamed local is a needless hunk in future syncs.
5. Re-run `./gradlew test` and extend the fake-`Fetcher` test if parsing
   behavior changed. Update the import-base line at the top of this file
   and the divergent-line counts in the table.
