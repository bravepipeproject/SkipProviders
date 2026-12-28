package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.segments.SegmentAction;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentFetchResult;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SegmentCategory;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;

import org.junit.jupiter.api.Test;

class MuxCutProviderTest {

    private static final int SERVICE_ID = 6;
    private static final String VIDEO_ID = "VIDEO1";

    private static final String LIST_RESPONSE =
            "["
            + "{\"id\":\"set-pending\",\"externalId\":\"" + VIDEO_ID
            + "\",\"status\":\"pending\",\"variant\":1},"
            + "{\"id\":\"set-v2\",\"externalId\":\"" + VIDEO_ID
            + "\",\"status\":\"approved\",\"variant\":2},"
            + "{\"id\":\"set-v1\",\"externalId\":\"" + VIDEO_ID
            + "\",\"status\":\"approved\",\"variant\":1},"
            + "{\"id\":\"set-other\",\"externalId\":\"OTHER\""
            + ",\"status\":\"approved\",\"variant\":1}"
            + "]";

    private static final String DETAIL_RESPONSE =
            "{\"id\":\"set-v1\",\"segments\":["
            + "{\"start\":1.5,\"end\":4.0,\"category\":\"sponsor\"},"
            + "{\"start\":10,\"end\":12,\"category\":\"poi_highlight\"},"
            + "{\"start\":20,\"end\":22,\"category\":\"unknown_category\"},"
            + "{\"start\":30,\"end\":32,\"category\":\"intro\"}"
            + "]}";

    private static final class FakeFetcher implements Fetcher {
        final List<String> urls = new ArrayList<>();
        private final Queue<Object> outcomes = new ArrayDeque<>();

        FakeFetcher(final Object... outcomes) {
            this.outcomes.addAll(Arrays.asList(outcomes));
        }

        static FakeFetcher failingTimes(final int times) {
            final FakeFetcher fetcher = new FakeFetcher();
            for (int i = 0; i < times; i++) {
                fetcher.outcomes.add(new IOException("down"));
            }
            return fetcher;
        }

        @Override
        public String get(final String url) throws IOException {
            urls.add(url);
            final Object outcome = outcomes.poll();
            if (outcome instanceof IOException) {
                throw (IOException) outcome;
            }
            return (String) outcome;
        }

        @Override
        public String post(final String url) {
            return "{}";
        }
    }

    private static final class RecordingSleeper implements Retry.Sleeper {
        final List<Long> delays = new ArrayList<>();
        final long[] nowNanos = new long[1];

        @Override
        public void sleep(final long millis) {
            delays.add(millis);
            nowNanos[0] += millis * 1_000_000L;
        }

        Retry.Clock clock() {
            return () -> nowNanos[0];
        }
    }

    private static SegmentApiSettings settings() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.includeSponsorCategory = true;
        settings.includeHighlightCategory = true;
        return settings;
    }

    @Test
    void fetchChoosesLowestApprovedVariantAndMapsSegments() throws Exception {
        final FakeFetcher fetcher = new FakeFetcher(LIST_RESPONSE, DETAIL_RESPONSE);
        final RecordingSleeper sleeper = new RecordingSleeper();
        final MuxCutProvider provider = new MuxCutProvider(sleeper);

        final VideoSegment[] segments = provider.fetchResult(
                SERVICE_ID, VIDEO_ID, settings(), fetcher).segments;

        assertEquals(2, segments.length);
        assertEquals("set-v1-0", segments[0].uuid);
        assertEquals(SegmentCategory.SPONSOR, segments[0].category);
        assertEquals(SegmentAction.SKIP, segments[0].action);
        assertEquals(1500.0, segments[0].startTime);
        assertEquals(4000.0, segments[0].endTime);
        assertEquals(SERVICE_ID, segments[0].serviceId);
        assertEquals("set-v1-1", segments[1].uuid);
        assertEquals(SegmentCategory.HIGHLIGHT, segments[1].category);
        assertEquals(SegmentAction.POI, segments[1].action);
        assertEquals(10000.0, segments[1].startTime);
        // VideoSegment widens highlights to a 1s window.
        assertEquals(11000.0, segments[1].endTime);

        assertEquals(2, fetcher.urls.size());
        assertTrue(fetcher.urls.get(0).startsWith(
                MuxCutProvider.DEFAULT_API_URL + "segment-sets?platform=rumble&q="),
                fetcher.urls.get(0));
        assertEquals(MuxCutProvider.DEFAULT_API_URL + "segment-sets/set-v1",
                fetcher.urls.get(1));
        assertTrue(sleeper.delays.isEmpty());
    }

    // MegaCut stores the Rumble embed id as externalId, but hosts may pass
    // the watch-page slug id (e.g. from the URL path). The set must still
    // be found via its sourceUrl slug.
    private static final String SLUG_LIST_RESPONSE =
            "["
            + "{\"id\":\"set-slug\",\"externalId\":\"v7i3y10\""
            + ",\"status\":\"approved\",\"variant\":1"
            + ",\"sourceUrl\":\"https://rumble.com/v7kaayi-the-audience.html\""
            + ",\"embedUrl\":\"https://rumble.com/embed/v7i3y10/\"}"
            + ",{\"id\":\"set-other\",\"externalId\":\"OTHER\""
            + ",\"status\":\"approved\",\"variant\":1}"
            + "]";

    private static final String SLUG_DETAIL_RESPONSE =
            "{\"id\":\"set-slug\",\"segments\":["
            + "{\"start\":240.7,\"end\":335.3,\"category\":\"sponsor\"}"
            + "]}";

    @Test
    void fetchIncludesHookOnlyWhenHookCategoryEnabled() throws Exception {
        final String listResponse =
                "[{\"id\":\"set-hook\",\"externalId\":\"" + VIDEO_ID + "\","
                        + "\"status\":\"approved\",\"variant\":1}]";
        final String detailResponse =
                "{\"id\":\"set-hook\",\"segments\":["
                        + "{\"start\":0.0,\"end\":4.5,\"category\":\"hook\"}]}";

        final SegmentApiSettings withHook = settings();
        withHook.includeHookCategory = true;
        final VideoSegment[] included = new MuxCutProvider(new RecordingSleeper())
                .fetchResult(SERVICE_ID, VIDEO_ID, withHook,
                        new FakeFetcher(listResponse, detailResponse)).segments;
        assertEquals(1, included.length);
        assertEquals(SegmentCategory.HOOK, included[0].category);
        assertEquals(SegmentAction.SKIP, included[0].action);
        assertEquals(4_500.0, included[0].endTime);

        final VideoSegment[] excluded = new MuxCutProvider(new RecordingSleeper())
                .fetchResult(SERVICE_ID, VIDEO_ID, settings(),
                        new FakeFetcher(listResponse, detailResponse)).segments;
        assertEquals(0, excluded.length);
    }

    @Test
    void fetchMatchesBySourceUrlSlugWhenExternalIdDiffers() throws Exception {
        final FakeFetcher fetcher = new FakeFetcher(
                SLUG_LIST_RESPONSE, SLUG_DETAIL_RESPONSE);
        final MuxCutProvider provider = new MuxCutProvider(new RecordingSleeper());

        final VideoSegment[] segments = provider.fetchResult(
                SERVICE_ID, "v7kaayi", settings(), fetcher).segments;

        assertEquals(1, segments.length);
        assertEquals("set-slug-0", segments[0].uuid);
        assertEquals(SegmentCategory.SPONSOR, segments[0].category);
        assertEquals(MuxCutProvider.DEFAULT_API_URL + "segment-sets/set-slug",
                fetcher.urls.get(1));
    }

    @Test
    void fetchPrefersExactExternalIdOverSlugMatch() throws Exception {
        final String listResponse =
                "["
                + "{\"id\":\"set-slug\",\"externalId\":\"EMBED1\""
                + ",\"status\":\"approved\",\"variant\":1"
                + ",\"sourceUrl\":\"https://rumble.com/" + VIDEO_ID + "-title.html\"},"
                + "{\"id\":\"set-exact\",\"externalId\":\"" + VIDEO_ID + "\""
                + ",\"status\":\"approved\",\"variant\":2}"
                + "]";
        final String detailResponse =
                "{\"id\":\"set-exact\",\"segments\":["
                + "{\"start\":1,\"end\":2,\"category\":\"sponsor\"}]}";
        final FakeFetcher fetcher = new FakeFetcher(listResponse, detailResponse);
        final MuxCutProvider provider = new MuxCutProvider(new RecordingSleeper());

        final VideoSegment[] segments = provider.fetchResult(
                SERVICE_ID, VIDEO_ID, settings(), fetcher).segments;

        assertEquals(1, segments.length);
        assertEquals("set-exact-0", segments[0].uuid);
        assertEquals(MuxCutProvider.DEFAULT_API_URL + "segment-sets/set-exact",
                fetcher.urls.get(1));
    }

    @Test
    void fetchRetriesTransientFailures() throws Exception {
        final FakeFetcher fetcher = new FakeFetcher(
                new IOException("cold start"), new IOException("cold start"),
                LIST_RESPONSE, DETAIL_RESPONSE);
        final RecordingSleeper sleeper = new RecordingSleeper();
        final MuxCutProvider provider = new MuxCutProvider(sleeper);

        final VideoSegment[] segments = provider.fetchResult(
                SERVICE_ID, VIDEO_ID, settings(), fetcher).segments;

        assertEquals(2, segments.length);
        assertEquals(4, fetcher.urls.size());
        assertEquals(Arrays.asList(10000L, 10000L), sleeper.delays);
    }

    @Test
    void fetchReturnsEmptyAfterRetriesExhausted() throws Exception {
        final FakeFetcher fetcher = FakeFetcher.failingTimes(5);
        final RecordingSleeper sleeper = new RecordingSleeper();
        final MuxCutProvider provider = new MuxCutProvider(sleeper);

        final VideoSegment[] segments = provider.fetchResult(
                SERVICE_ID, VIDEO_ID, settings(), fetcher).segments;

        assertEquals(0, segments.length);
        assertEquals(5, fetcher.urls.size());
        assertEquals(Arrays.asList(10000L, 10000L, 10000L, 10000L), sleeper.delays);
    }

    @Test
    void fetchResultReportsDisabledWhenNoCategoryEnabledOrNullSettings() {
        final FakeFetcher fetcher = new FakeFetcher(LIST_RESPONSE);
        final MuxCutProvider provider = new MuxCutProvider(new RecordingSleeper());

        final SegmentFetchResult nullSettings =
                provider.fetchResult(SERVICE_ID, VIDEO_ID, null, fetcher);
        assertEquals(SegmentFetchResult.Status.DISABLED, nullSettings.status);
        assertTrue(nullSettings.segments.length == 0);
        assertNull(nullSettings.error);

        final SegmentFetchResult noCategories = provider.fetchResult(
                SERVICE_ID, VIDEO_ID, new SegmentApiSettings(), fetcher);
        assertEquals(SegmentFetchResult.Status.DISABLED, noCategories.status);
        assertTrue(fetcher.urls.isEmpty());
    }

    @Test
    void fetchResultReportsFailedWithCauseAfterRetriesExhausted() {
        final FakeFetcher fetcher = FakeFetcher.failingTimes(5);
        final MuxCutProvider provider = new MuxCutProvider(new RecordingSleeper());

        final SegmentFetchResult result =
                provider.fetchResult(SERVICE_ID, VIDEO_ID, settings(), fetcher);

        assertEquals(SegmentFetchResult.Status.FAILED, result.status);
        assertFalse(result.isSuccess());
        assertFalse(result.hasSegments());
        assertEquals(0, result.segments.length);
        assertTrue(result.error instanceof IOException);
        assertEquals(5, fetcher.urls.size());
    }

    @Test
    void fetchResultRetriesParseFailuresLikeTransportErrors() throws Exception {
        final FakeFetcher fetcher = new FakeFetcher(
                "this is not json", LIST_RESPONSE, DETAIL_RESPONSE);
        final RecordingSleeper sleeper = new RecordingSleeper();
        final MuxCutProvider provider = new MuxCutProvider(sleeper);

        final SegmentFetchResult result =
                provider.fetchResult(SERVICE_ID, VIDEO_ID, settings(), fetcher);

        assertEquals(SegmentFetchResult.Status.SUCCESS, result.status);
        assertTrue(result.isSuccess());
        assertEquals(2, result.segments.length);
        assertEquals(3, fetcher.urls.size());
        assertEquals(Arrays.asList(10000L), sleeper.delays);
    }

    @Test
    void fetchResultStopsRetryingAtTotalBudget() {
        final FakeFetcher fetcher = FakeFetcher.failingTimes(5);
        final RecordingSleeper sleeper = new RecordingSleeper();
        final RetryPolicy budget = new RetryPolicy(5, 10_000L, 25_000L);
        final MuxCutProvider provider =
                new MuxCutProvider(budget, sleeper, sleeper.clock());

        final SegmentFetchResult result =
                provider.fetchResult(SERVICE_ID, VIDEO_ID, settings(), fetcher);

        assertEquals(SegmentFetchResult.Status.FAILED, result.status);
        assertTrue(result.error instanceof IOException);
        assertEquals(3, fetcher.urls.size());
        assertEquals(Arrays.asList(10000L, 10000L), sleeper.delays);
    }

    @Test
    void fetchResultIsSuccessWithEmptySegmentsWhenNoSetMatches() {
        final FakeFetcher fetcher = new FakeFetcher(
                "[{\"id\":\"set-other\",\"externalId\":\"OTHER\","
                        + "\"status\":\"approved\",\"variant\":1}]");
        final MuxCutProvider provider = new MuxCutProvider(new RecordingSleeper());

        final SegmentFetchResult result =
                provider.fetchResult(SERVICE_ID, VIDEO_ID, settings(), fetcher);

        assertEquals(SegmentFetchResult.Status.SUCCESS, result.status);
        assertEquals(0, result.segments.length);
        assertNull(result.error);
    }

    @Test
    void fetchResultReportsMalformedDetailAsFailure() {
        final FakeFetcher fetcher = new FakeFetcher(
                "[{\"id\":\"set-malformed\",\"externalId\":\"" + VIDEO_ID + "\","
                        + "\"status\":\"approved\",\"variant\":1}]",
                "{\"id\":\"set-malformed\"}");
        final MuxCutProvider provider = new MuxCutProvider(new RecordingSleeper());

        final SegmentFetchResult result =
                provider.fetchResult(SERVICE_ID, VIDEO_ID, settings(), fetcher);

        assertEquals(SegmentFetchResult.Status.FAILED, result.status);
        assertTrue(result.error instanceof IllegalStateException);
    }

    @Test
    void fetchDropsSegmentsWithInvalidTimes() throws Exception {
        final String list = "[{\"id\":\"set-bad\",\"externalId\":\"" + VIDEO_ID
                + "\",\"status\":\"approved\",\"variant\":1}]";
        final String detail = "{\"id\":\"set-bad\",\"segments\":["
                + "{\"start\":3,\"end\":2,\"category\":\"sponsor\"},"
                + "{\"start\":-1,\"end\":2,\"category\":\"sponsor\"},"
                + "{\"start\":1,\"end\":2,\"category\":\"sponsor\"}]}";
        final MuxCutProvider provider = new MuxCutProvider(new RecordingSleeper());

        final VideoSegment[] segments = provider.fetchResult(
                SERVICE_ID, VIDEO_ID, settings(), new FakeFetcher(list, detail)).segments;

        assertEquals(1, segments.length);
        assertEquals(1000.0, segments[0].startTime);
        assertEquals(2000.0, segments[0].endTime);
    }
}
