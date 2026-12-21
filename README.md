# SkipProviders

Pure-Java SponsorBlock API client library — the "Lib1" core split out of
BravePipe: segment model, typed categories/actions, API settings, and the
fetch/submit/vote client. No Android, no HTTP-client dependency: the host
application supplies a [`Fetcher`](common/src/main/java/com/github/bravepipeproject/skipproviders/common/Fetcher.java)
implementation (e.g. BravePipe's `DownloaderImpl` via its custom-timeout
interceptor, which also keeps KitKat/OkHttp 3.x working).

## Provenance

Based on `org.schabi.newpipe.extractor.sponsorblock` from
[PipePipeExtractor](https://github.com/InfinityLoop1308/PipePipeExtractor)
(imported there from Tubular/TubularExtractor on 2025‑02‑05, originally
polymorphicshade's NewPipe SponsorBlock fork). The package and class/field
names are kept identical to PipePipeExtractor so upstream changes there can
be cherry-picked with minimal pain.

Adaptations from PipePipeExtractor (see the Javadoc on
`SponsorBlockProtocolClient` for the full list):

- `StreamExtractor`/`StreamInfo` parameters replaced by plain
  `serviceId`/`videoId` arguments; supported-service checks are the caller's job.
- `NewPipe.getDownloader()` replaced by the `Fetcher` interface.
- Extractor `Utils.encodeUrlUtf8`/`Utils.toSha256` inlined.
- API base URL taken from `SegmentApiSettings.apiUrl` instead of a
  per-service lookup, so other SponsorBlock-compatible providers can be
  plugged in by the caller.
- Submit/vote return the response body `String`.

`SegmentAction`, `SegmentCategory`, `VideoSegment`, and
`SegmentApiSettings` are renamed copies of the PipePipeExtractor
classes (see SYNCING.md).

## Coordinates

```groovy
// JitPack
implementation "com.github.bravepipeproject.skip-providers:segments:1.0.0"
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

## License

GPLv3 — see [LICENSE](LICENSE).
