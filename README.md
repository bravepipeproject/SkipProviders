# SkipProviders

Pure-Java remote video metadata fetching: segment data from
SponsorBlock-protocol servers and MuxCut (`segments` module), audience
ratings from the ReturnYouTubeDislike API (`ratings` module), and the
shared transport contract in `common`. Originally split out of BravePipe. No Android, no HTTP-client dependency: the host
application supplies a [`Fetcher`](common/src/main/java/com/github/bravepipeproject/skipproviders/common/Fetcher.java)
implementation (e.g. BravePipe's `DownloaderImpl` via its custom-timeout
interceptor, which also keeps KitKat/OkHttp 3.x working).

## Provenance

Based on `org.schabi.newpipe.extractor.sponsorblock` from
[PipePipeExtractor](https://github.com/InfinityLoop1308/PipePipeExtractor)
(imported there from Tubular/TubularExtractor on 2025‑02‑05, originally
polymorphicshade's NewPipe SponsorBlock fork). Field and variable names
are kept identical to PipePipeExtractor so upstream changes there can be
synced with minimal pain; class names were renamed once (see SYNCING.md)
and the package was renamed to
`com.github.bravepipeproject.skipproviders.segments` before first publish (one line
per file — own artifact identity, and no duplicate-class clash if upstream
ever gains its own sponsorblock package inside the extractor).

Adaptations from PipePipeExtractor (see the Javadoc on
`SponsorBlockProtocolClient` for the full list):

- `StreamExtractor`/`StreamInfo` parameters replaced by plain
  `serviceId`/`videoId` arguments; supported-service checks are the caller's job.
- `NewPipe.getDownloader()` replaced by the `Fetcher` interface.
- Extractor `Utils.encodeUrlUtf8`/`Utils.toSha256` move to the
  library's `internal` package (not public API).
- API base URL taken from `SegmentApiSettings.apiUrl` instead of a
  per-service lookup, so other SponsorBlock-compatible providers can be
  plugged in by the caller.
- Submit/vote return the response body `String`.

`SegmentAction`, `SegmentCategory`, `VideoSegment`, and
`SegmentApiSettings` are renamed copies of the PipePipeExtractor
classes (see SYNCING.md).
See [SYNCING.md](SYNCING.md) for the measured divergence and the
procedure for syncing future upstream changes.

## Coordinates

```groovy
// JitPack
implementation "com.github.bravepipeproject.skip-providers:segments:1.0.0"
// Optional, only if ratings are needed:
implementation "com.github.bravepipeproject.skip-providers:ratings:1.0.0"
```

Local development follows the same pattern as BravePipeExtractor and
HlsDownloader: in the consuming project's `settings.gradle(.kts)` add

```kotlin
includeBuild("../SkipProviders") {
    dependencySubstitution {
        substitute(module("com.github.bravepipeproject.skip-providers:segments"))
            .using(project(":segments"))
    }
}
```

Java 8 target. The only runtime dependency is nanojson (same
`com.github.TeamNewPipe:nanojson` fork/commit BravePipeExtractor uses, so
consumers resolve a single version).

## Package layout

Three Gradle modules under the `SkipProviders` umbrella
(group `com.github.bravepipeproject.skip-providers`):

- `common` — transport contract `Fetcher` plus internal `BaseUrls`
  (base-URL normalization shared by the other modules; not public API).
- `segments` — video segment fetching. The upstream-derived seam
  (renamed model/settings classes and `SponsorBlockProtocolClient`)
  sits in its root package
  (`com.github.bravepipeproject.skipproviders.segments`) together
  with `SegmentFetchResult`; local additions live in `provider`
  (SPI, registry/facade, built-ins, retry), `cache`, `skip`, and
  `internal` (segment-specific helpers, not public API).
- `ratings` — the ReturnYouTubeDislike client (settings/info/client)
  as a simple static client: no provider interface, registry, or cache.

Consumers depend only on the modules they use; `common` arrives
transitively via `api` dependencies.

## Providers

Segment backends differ in wire format (the SponsorBlock server's
hash-prefixed `skipSegments` API vs MuxCut's REST `segment-sets` API for
Rumble), so fetch access goes through the provider layer:

```java
// Primary entry point: route by extractor service ID (e.g.
// StreamInfo.getServiceId() in BravePipe) — clients never differentiate
// between services/backends themselves. Only YouTube (0, universal) is
// auto-registered; hosts wire other services once at startup, e.g.
// SkipProviders.registerServiceId(ServiceList.Rumble.getServiceId(),
//         new MuxCutProvider());
SegmentFetchResult result = SkipProviders.getSegmentsResult(
        serviceId, videoId, settings, fetcher);
// result.status: SUCCESS (segments may be empty), DISABLED,
// UNSUPPORTED_SERVICE, or FAILED (result.error has the cause).
```

Providers normalize their backend's responses (times, categories,
UUIDs, actions, category filtering) into `VideoSegment`s, so
clients only ever deal with one model. Malformed entries (non-objects,
unknown categories/actions, negative/inverted/non-finite times) are
skipped rather than failing the whole fetch, and dynamic query values
are URL-encoded. API URLs are normalized
(trimmed, trailing slashes, guaranteed `/api/` for segment providers)
with the provider's built-in default when the settings carry none;
`SkipProviders.effectiveApiUrl(serviceId, settings)` (and
`ReturnYouTubeDislikeClient.effectiveApiUrl(settings)`) expose the same
resolved URL that requests use. `apiUrl` is trusted host/user
configuration: only absolute `http`/`https` URLs with a host and without
userinfo, query or fragment are accepted; hosts that require HTTPS must
enforce that in their settings UI/transport.

`MuxCutProvider` retries transient transport and parse failures under a
`RetryPolicy` (attempts, pause, total wall-clock budget; default
`MuxCutProvider.DEFAULT_RETRY_POLICY` = 5 attempts, 10 s pauses, 60 s
budget). Providers pass a per-service timeout hint (`timeoutSeconds()`;
3 s SponsorBlock server/Bilibili, 30 s MuxCut) to `Fetcher` timeout
overloads (`get/post(url[, headers], timeoutSeconds)`); the default
overloads delegate to non-timeout methods, so hosts can honor the hint
(e.g. via a custom-timeout interceptor) or fall back to their transport
default.
`SponsorBlockProtocolClient` remains the direct SponsorBlock-protocol
client used by the YouTube provider. See `SYNCING.md` for backend
details and sync procedure.

## Caching (optional)

Install a host-provided `SegmentCache` (bounded, thread-safe, TTL-enforcing)
and the library handles key derivation, cache lookup/store and concurrent
in-flight coalescing:

```java
SkipProviders.setCache(myCache, CachePolicy.DEFAULT); // 6 h positive, 15 min empty
// SkipProviders.clearCache(); install null to disable (default)
```

Keys include a schema version, provider platform, `serviceId`, cleaned
video ID, normalized API URL and the exact enabled-category mask, so
settings changes never serve stale filtered segments. Only `SUCCESS`
results are stored — non-empty ones for `positiveTtlMillis`, empty ones
for `emptyTtlMillis`; `FAILED`, `DISABLED` and `UNSUPPORTED_SERVICE` are
never cached. Cache failures never break fetching. `SegmentCache` stores
`SegmentFetchResult` (serializable) opaquely; expiry and eviction belong
to the host implementation. `SkipProviders.clearCache()` delegates to
the installed cache's `clear()`.

## Skip decisions

```java
SkipDecision decision = SkipDecider.decide(
        segments, progressMillis, isRewind);
if (decision.hasSegment()) {
    seekTo(decision.targetMillis);
    // decision.segment.category for UI/toast
}
```

Forward seeks go to `ceil(endTime)`, rewind seeks to `ceil(startTime) - 1`
(both clamped to 0). Hosts still keep their own last-target guard against
seek loops and decide when to enable skipping.

## ReturnYouTubeDislike

`ReturnYouTubeDislikeClient` (in the `ratings` module) fetches estimated dislike counts from
returnyoutubedislikeapi.com (fetch-only; no vote registration). Like the
segment providers, its API URL defaults to
`https://returnyoutubedislikeapi.com/` when the settings carry none, so
a user-supplied URL in settings always wins.

## Known limitations / deliberate gaps

- **MuxCut**: fetch only; `submitSegment`/`voteSegment` throw
  `UnsupportedOperationException` (no confirmed submit format/voting
  endpoint). Default `bsbsb.top` Bilibili backend is currently unavailable
  upstream; its API URL stays overridable.
- **ReturnYouTubeDislike**: fetch-only (`getInfo`/`getDislikes`, no vote
  registration, no caching); returns `null`/`-1` on failure.
- **Skip decision**: `SkipDecider.decide(segments, progressMillis, isRewind)`
  returns a `SkipDecision` (matching `SKIP` segment + target millis, or
  `NONE`), so hosts do not duplicate skip logic. Only
  `SegmentAction.SKIP` segments are auto-skipped (POI/highlight is
  not); chain grouping of adjacent segments and per-category skip modes
  are still not part of the library. Loop prevention (`lastSkipTarget`)
  remains host state.
- **Retry/timeout**: only `MuxCutProvider` retries (via `RetryPolicy`);
  the budget covers pauses and retry waiting, not cancelling an in-flight
  request. Per-request timeouts belong to the host `Fetcher` (timeout hints:
  SponsorBlock/Bilibili 3 s, MuxCut 30 s). Public direct
  `SponsorBlockProtocolClient` submit/vote methods do not take a timeout
  hint; they use the Fetcher's default.
- **Direct helper API** (`SponsorBlockProtocolClient.getSegments`,
  `submitVideoSegment`, `submitVideoSegmentVote`): the
  adapted upstream-shaped public static API. `getSegments` returns an empty
  array on failure and declares `UnsupportedEncodingException`, with no
  result status/caching; providers use the public provider-facing
  `getSegmentsOrThrow` and timeout-aware overloads. Prefer the `SkipProviders`
  facade for new callers.
- **Cache**: optional and off by default; storage, expiry enforcement,
  thread-safety and bounded eviction are the host's responsibility. Only
  `SUCCESS` results are cached; in-flight coalescing only runs while a cache
  is installed; `clearCache()` does not cancel an in-flight request.
- **Global configuration**: `SkipProviders` registry and cache/policy are
  static process-wide; routing/registration is only by extractor service ID
  via `registerServiceId(serviceId, provider)` (hosts without extractor IDs
  pick a stable unique integer). Platform strings are provider metadata only.

## License

GPLv3 — see [LICENSE](LICENSE).
