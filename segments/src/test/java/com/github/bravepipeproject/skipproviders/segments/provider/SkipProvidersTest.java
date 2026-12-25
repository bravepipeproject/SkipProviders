package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentAction;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SegmentCategory;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;
import com.github.bravepipeproject.skipproviders.segments.SegmentFetchResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SkipProvidersTest {

    private static final String VIDEO_ID = "vTest123";
    private static final int SERVICE_ID = 7;

    @BeforeAll
    static void registerHostProviders() {
        // Host wiring, as BravePipe/PipePipe would do at startup: only
        // YouTube (0) is auto-registered by the library.
        SkipProviders.registerServiceId(
                SkipProviders.SERVICE_ID_RUMBLE, new MuxCutProvider());
        SkipProviders.registerServiceId(
                SkipProviders.SERVICE_ID_BILIBILI, new BilibiliProvider());
    }

    private static final String LIST_JSON =
            "["
            // fuzzy q match for another video: must be filtered out
            + "{\"id\":\"set-fuzzy\",\"externalId\":\"other-video\","
            + "\"platform\":\"rumble\",\"status\":\"approved\",\"variant\":1},"
            // exact match but not approved: must be filtered out
            + "{\"id\":\"set-pending\",\"externalId\":\"" + VIDEO_ID + "\","
            + "\"platform\":\"rumble\",\"status\":\"pending\",\"variant\":1},"
            // exact match, approved, but variant 2 loses to variant 1
            + "{\"id\":\"set-v2\",\"externalId\":\"" + VIDEO_ID + "\","
            + "\"platform\":\"rumble\",\"status\":\"approved\",\"variant\":2},"
            + "{\"id\":\"set-chosen\",\"externalId\":\"" + VIDEO_ID + "\","
            + "\"platform\":\"rumble\",\"status\":\"approved\",\"variant\":1}"
            + "]";

    private static final String DETAIL_JSON =
            "{\"id\":\"set-chosen\",\"externalId\":\"" + VIDEO_ID + "\","
            + "\"platform\":\"rumble\",\"status\":\"approved\",\"variant\":1,"
            + "\"segments\":["
            + "{\"start\":53.436,\"end\":61.822,\"category\":\"intro\"},"
            + "{\"start\":100.0,\"end\":200.0,\"category\":\"sponsor\"},"
            + "{\"start\":300.0,\"end\":400.0,\"category\":\"hook\"},"
            + "{\"start\":500.0,\"end\":500.0,\"category\":\"poi_highlight\"}"
            + "]}";

    private static final String SPONSORBLOCK_JSON =
            "[{\"videoID\":\"" + VIDEO_ID + "\",\"segments\":["
            + "{\"UUID\":\"uuid-1\",\"segment\":[1.0,2.0],"
            + "\"category\":\"sponsor\",\"actionType\":\"skip\"}]}]";

    private static class RecordingFetcher implements Fetcher {
        final List<String> getUrls = new ArrayList<>();
        final List<String> postUrls = new ArrayList<>();

        @Override
        public String get(final String url) throws IOException {
            getUrls.add(url);
            if (url.contains("segment-sets/set-chosen")) {
                return DETAIL_JSON;
            }
            if (url.contains("segment-sets")) {
                return LIST_JSON;
            }
            if (url.contains("skipSegments/")) {
                return SPONSORBLOCK_JSON;
            }
            throw new IOException("unexpected url: " + url);
        }

        @Override
        public String post(final String url) {
            postUrls.add(url);
            return "{}";
        }
    }

    private static SegmentApiSettings muxCutSettings() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.includeIntroCategory = true;
        settings.includeHighlightCategory = true;
        // includeSponsorCategory intentionally left false
        return settings;
    }

    @Test
    void muxCutFetchFiltersAndMapsSegments() throws Exception {
        final RecordingFetcher fetcher = new RecordingFetcher();

        final VideoSegment[] segments = SkipProviders.getSegmentsResult(
                SkipProviders.SERVICE_ID_RUMBLE, VIDEO_ID,
                muxCutSettings(), fetcher).segments;

        // intro kept, sponsor filtered by settings, unknown "hook" skipped,
        // highlight kept as POI and widened by the segment constructor.
        assertEquals(2, segments.length);

        assertEquals("set-chosen-0", segments[0].uuid);
        assertEquals(SegmentCategory.INTRO, segments[0].category);
        assertEquals(SegmentAction.SKIP, segments[0].action);
        assertEquals(53_436.0, segments[0].startTime);
        assertEquals(61_822.0, segments[0].endTime);
        assertEquals(SkipProviders.SERVICE_ID_RUMBLE, segments[0].serviceId);

        assertEquals("set-chosen-3", segments[1].uuid);
        assertEquals(SegmentCategory.HIGHLIGHT, segments[1].category);
        assertEquals(SegmentAction.POI, segments[1].action);
        assertEquals(500_000.0, segments[1].startTime);
        assertEquals(501_000.0, segments[1].endTime);

        // Default MuxCut base URL, fuzzy q lookup, then detail fetch of the
        // lowest-variant approved exact match.
        assertEquals(2, fetcher.getUrls.size());
        assertTrue(fetcher.getUrls.get(0).startsWith(
                "https://megacut-web.onrender.com/api/segment-sets?platform=rumble&q="),
                fetcher.getUrls.get(0));
        assertTrue(fetcher.getUrls.get(1).endsWith("/segment-sets/set-chosen"),
                fetcher.getUrls.get(1));
    }

    @Test
    void muxCutFetchUsesInlineSegmentsWithoutDetailRequest() throws Exception {
        final RecordingFetcher fetcher = new RecordingFetcher() {
            @Override
            public String get(final String url) throws IOException {
                getUrls.add(url);
                return "[{\"id\":\"set-inline\",\"externalId\":\"" + VIDEO_ID + "\","
                        + "\"platform\":\"rumble\",\"status\":\"approved\",\"variant\":1,"
                        + "\"segments\":[{\"start\":1.0,\"end\":2.0,"
                        + "\"category\":\"outro\"}]}]";
            }
        };
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.includeOutroCategory = true;

        final VideoSegment[] segments = SkipProviders.getSegmentsResult(
                SkipProviders.SERVICE_ID_RUMBLE, VIDEO_ID, settings, fetcher).segments;

        assertEquals(1, segments.length);
        assertEquals(SegmentCategory.OUTRO, segments[0].category);
        assertEquals(1, fetcher.getUrls.size());
    }

    @Test
    void muxCutProviderDoesNotSupportSubmitOrVoteYet() {
        final SegmentApiSettings settings = muxCutSettings();
        final RecordingFetcher fetcher = new RecordingFetcher();
        final VideoSegment segment = new VideoSegment(
                "set-chosen-0", 0, 1000, SegmentCategory.INTRO,
                SegmentAction.SKIP, SERVICE_ID);

        assertThrows(UnsupportedOperationException.class, () ->
                SkipProviders.getProvider(SkipProviders.SERVICE_ID_RUMBLE)
                        .submitSegment(VIDEO_ID, segment, settings, fetcher));
        assertThrows(UnsupportedOperationException.class, () ->
                SkipProviders.getProvider(SkipProviders.SERVICE_ID_RUMBLE)
                        .voteSegment("set-chosen-0", 1, settings, fetcher));
    }

    @Test
    void youtubeFetchRoutesToSponsorBlockWithDefaultApiUrl() throws Exception {
        final RecordingFetcher fetcher = new RecordingFetcher();
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.includeSponsorCategory = true;
        // apiUrl left null: the provider must fall back to its default.

        final VideoSegment[] segments = SkipProviders.getSegmentsResult(
                SkipProviders.SERVICE_ID_YOUTUBE, VIDEO_ID, settings, fetcher).segments;

        assertEquals(1, segments.length);
        assertEquals(SegmentCategory.SPONSOR, segments[0].category);
        assertTrue(fetcher.getUrls.get(0).startsWith(
                "https://sponsor.ajay.app/api/skipSegments/"), fetcher.getUrls.get(0));
    }

    @Test
    void effectiveApiUrlFallsBackToProviderDefaults() {
        assertEquals(SponsorBlockServerProvider.DEFAULT_API_URL,
                SkipProviders.effectiveApiUrl(
                        SkipProviders.PLATFORM_YOUTUBE, null));
        assertEquals(MuxCutProvider.DEFAULT_API_URL,
                SkipProviders.effectiveApiUrl(
                        SkipProviders.PLATFORM_RUMBLE, new SegmentApiSettings()));
        assertEquals(BilibiliProvider.DEFAULT_API_URL,
                SkipProviders.effectiveApiUrl(
                        SkipProviders.PLATFORM_BILIBILI, null));
    }

    @Test
    void effectiveApiUrlPrefersUserSuppliedUrl() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.apiUrl = "https://example.invalid/api/";

        assertEquals("https://example.invalid/api/",
                SkipProviders.effectiveApiUrl(
                        SkipProviders.PLATFORM_YOUTUBE, settings));
        // Unknown platform: no provider default, settings value passes through.
        assertEquals("https://example.invalid/api/",
                SkipProviders.effectiveApiUrl("peertube", settings));
        assertEquals(null, SkipProviders.effectiveApiUrl("peertube", null));
    }

    @Test
    void effectiveApiUrlByServiceId() {
        assertEquals(SponsorBlockServerProvider.DEFAULT_API_URL,
                SkipProviders.effectiveApiUrl(SkipProviders.SERVICE_ID_YOUTUBE, null));
        assertEquals(MuxCutProvider.DEFAULT_API_URL,
                SkipProviders.effectiveApiUrl(
                        SkipProviders.SERVICE_ID_RUMBLE, new SegmentApiSettings()));
        // Unknown service ID: settings value passes through, else null.
        assertEquals(null, SkipProviders.effectiveApiUrl(999, null));
    }

    @Test
    void getSegmentsResultReportsUnsupportedServiceWithoutFetching() {
        final RecordingFetcher fetcher = new RecordingFetcher();

        final SegmentFetchResult byId = SkipProviders.getSegmentsResult(
                999, VIDEO_ID, muxCutSettings(), fetcher);
        assertEquals(SegmentFetchResult.Status.UNSUPPORTED_SERVICE, byId.status);
        assertEquals(0, byId.segments.length);

        final SegmentFetchResult byPlatform = SkipProviders.getSegmentsResult(
                "peertube", SERVICE_ID, VIDEO_ID, muxCutSettings(), fetcher);
        assertEquals(SegmentFetchResult.Status.UNSUPPORTED_SERVICE, byPlatform.status);
        assertTrue(fetcher.getUrls.isEmpty());
    }

    @Test
    void getSegmentsResultReportsDisabledWhenNoCategoryEnabled() {
        final RecordingFetcher fetcher = new RecordingFetcher();

        final SegmentFetchResult result = SkipProviders.getSegmentsResult(
                SkipProviders.SERVICE_ID_YOUTUBE, VIDEO_ID,
                new SegmentApiSettings(), fetcher);

        assertEquals(SegmentFetchResult.Status.DISABLED, result.status);
        assertFalse(result.isSuccess());
        assertTrue(fetcher.getUrls.isEmpty());
    }

    @Test
    void getSegmentsResultReportsTransportFailure() {
        final RecordingFetcher fetcher = new RecordingFetcher() {
            @Override
            public String get(final String url) throws IOException {
                getUrls.add(url);
                throw new IOException("network down");
            }
        };
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.includeSponsorCategory = true;

        final SegmentFetchResult result = SkipProviders.getSegmentsResult(
                SkipProviders.SERVICE_ID_YOUTUBE, VIDEO_ID, settings, fetcher);

        assertEquals(SegmentFetchResult.Status.FAILED, result.status);
        assertTrue(result.error instanceof IOException);
        assertFalse(result.hasSegments());
        assertEquals(0, result.segments.length);
    }

    @Test
    void getSegmentsResultReportsMalformedResponseAsFailure() {
        final RecordingFetcher fetcher = new RecordingFetcher() {
            @Override
            public String get(final String url) {
                getUrls.add(url);
                return "not json";
            }
        };
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.includeSponsorCategory = true;

        final SegmentFetchResult result = SkipProviders.getSegmentsResult(
                SkipProviders.SERVICE_ID_YOUTUBE, VIDEO_ID, settings, fetcher);

        assertEquals(SegmentFetchResult.Status.FAILED, result.status);
        assertTrue(result.error instanceof com.grack.nanojson.JsonParserException);
    }

    @Test
    void customApiUrlIsNormalizedForFetchAndEffectiveUrl() throws Exception {
        final RecordingFetcher fetcher = new RecordingFetcher();
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.apiUrl = "  https://example.invalid  ";
        settings.includeSponsorCategory = true;

        assertEquals("https://example.invalid/api/",
                SkipProviders.effectiveApiUrl(
                        SkipProviders.PLATFORM_YOUTUBE, settings));

        SkipProviders.getSegmentsResult(
                SkipProviders.SERVICE_ID_YOUTUBE, VIDEO_ID, settings, fetcher);

        assertTrue(fetcher.getUrls.get(0).startsWith(
                "https://example.invalid/api/skipSegments/"), fetcher.getUrls.get(0));
        // Caller's settings object is not mutated.
        assertEquals("  https://example.invalid  ", settings.apiUrl);
    }

    @Test
    void unknownServiceIdReportsUnsupportedWithoutFetching() {
        final RecordingFetcher fetcher = new RecordingFetcher();

        final SegmentFetchResult result = SkipProviders.getSegmentsResult(
                999, VIDEO_ID, muxCutSettings(), fetcher);

        assertEquals(SegmentFetchResult.Status.UNSUPPORTED_SERVICE, result.status);
        assertEquals(0, result.segments.length);
        assertTrue(fetcher.getUrls.isEmpty());
    }

    @Test
    void unknownPlatformReportsUnsupportedWithoutFetching() {
        final RecordingFetcher fetcher = new RecordingFetcher();

        final SegmentFetchResult result = SkipProviders.getSegmentsResult(
                "peertube", SERVICE_ID, VIDEO_ID, muxCutSettings(), fetcher);

        assertEquals(SegmentFetchResult.Status.UNSUPPORTED_SERVICE, result.status);
        assertEquals(0, result.segments.length);
        assertTrue(fetcher.getUrls.isEmpty());
    }
}
