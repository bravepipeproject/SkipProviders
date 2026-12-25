package com.github.bravepipeproject.skipproviders.segments;

import com.github.bravepipeproject.skipproviders.segments.provider.BilibiliProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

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
    void providerRequiringHeadersReportsFailureWhenFetcherCannotSendThem() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.includeSponsorCategory = true;

        final SegmentFetchResult result = new BilibiliProvider().fetchResult(
                5, "BV1xx411c7mD", settings, plainFetcher());

        assertEquals(SegmentFetchResult.Status.FAILED, result.status);
        assertTrue(result.error instanceof UnsupportedOperationException);
    }
}
