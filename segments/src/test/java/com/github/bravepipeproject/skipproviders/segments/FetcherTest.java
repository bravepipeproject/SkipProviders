package com.github.bravepipeproject.skipproviders.segments;

import com.github.bravepipeproject.skipproviders.common.Fetcher;

import com.github.bravepipeproject.skipproviders.segments.provider.BilibiliProvider;
import com.github.bravepipeproject.skipproviders.segments.provider.MuxCutProvider;
import com.github.bravepipeproject.skipproviders.segments.provider.SkipProviders;
import com.github.bravepipeproject.skipproviders.segments.provider.SponsorBlockServerProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class FetcherTest {

    private static Fetcher plainFetcher() {
        return new Fetcher() {
            @Override
            public String get(final String url) {
                return "[]";
            }

            @Override
            public String post(final String url) {
                return "{}";
            }
        };
    }

    @Test
    void plainGetAndPostStillWork() throws Exception {
        final Fetcher fetcher = plainFetcher();
        assertEquals("[]", fetcher.get("https://example.invalid/"));
        assertEquals("{}", fetcher.post("https://example.invalid/"));
    }

    @Test
    void defaultHeaderOverloadsThrowInsteadOfSilentlyDroppingHeaders() {
        final Fetcher fetcher = plainFetcher();
        assertThrows(UnsupportedOperationException.class,
                () -> fetcher.get("https://example.invalid/", null));
        assertThrows(UnsupportedOperationException.class,
                () -> fetcher.get("https://example.invalid/", Collections.emptyMap()));
        assertThrows(UnsupportedOperationException.class,
                () -> fetcher.post("https://example.invalid/", null));
        assertThrows(UnsupportedOperationException.class,
                () -> fetcher.post("https://example.invalid/", Collections.emptyMap()));
    }

    @Test
    void providerTimeoutHintReachesFetcher() {
        final AtomicInteger timeout = new AtomicInteger(-1);
        final Fetcher timeoutFetcher = new Fetcher() {
            @Override
            public String get(final String url) {
                return "[]";
            }

            @Override
            public String get(final String url, final int timeoutSeconds) {
                timeout.set(timeoutSeconds);
                return "[]";
            }

            @Override
            public String post(final String url) {
                return "{}";
            }
        };
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.includeSponsorCategory = true;

        final SegmentFetchResult youtube = SkipProviders.getSegmentsResult(
                SkipProviders.SERVICE_ID_YOUTUBE, "vid", settings, timeoutFetcher);
        assertEquals(SegmentFetchResult.Status.SUCCESS, youtube.status);
        assertEquals(SponsorBlockServerProvider.DEFAULT_TIMEOUT_SECONDS, timeout.get());

        timeout.set(-1);
        final SegmentFetchResult rumble = new MuxCutProvider().fetchResult(
                6, "vid", settings, timeoutFetcher);
        assertEquals(SegmentFetchResult.Status.SUCCESS, rumble.status);
        assertEquals(MuxCutProvider.DEFAULT_TIMEOUT_SECONDS, timeout.get());
    }

    @Test
    void providerSubmitAndVotePassTimeoutHint() throws Exception {
        final AtomicInteger timeout = new AtomicInteger(-1);
        final Fetcher fetcher = new Fetcher() {
            @Override
            public String get(final String url) {
                return "[]";
            }

            @Override
            public String post(final String url) {
                return "{}";
            }

            @Override
            public String post(final String url, final int timeoutSeconds) {
                timeout.set(timeoutSeconds);
                return "{}";
            }
        };
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.userId = "user-1";
        final VideoSegment segment = new VideoSegment(
                "uuid", 1000, 2000, SegmentCategory.SPONSOR,
                SegmentAction.SKIP, SkipProviders.SERVICE_ID_YOUTUBE);
        final SponsorBlockServerProvider provider = new SponsorBlockServerProvider();

        provider.submitSegment("vid", segment, settings, fetcher);
        assertEquals(SponsorBlockServerProvider.DEFAULT_TIMEOUT_SECONDS, timeout.get());
        timeout.set(-1);
        provider.voteSegment("uuid", 1, settings, fetcher);
        assertEquals(SponsorBlockServerProvider.DEFAULT_TIMEOUT_SECONDS, timeout.get());
    }

    @Test
    void providerRequiringHeadersReportsFailureWhenFetcherCannotSendThem() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.includeSponsorCategory = true;

        final SegmentFetchResult result = new BilibiliProvider().fetchResult(
                5, "BV1xx411c7mD", settings, plainFetcher());

        assertEquals(SegmentFetchResult.Status.FAILED, result.status);
        assertTrue(result.error instanceof UnsupportedOperationException);
    }
}
