package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.segments.SegmentAction;
import com.github.bravepipeproject.skipproviders.segments.SegmentCategory;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BilibiliProviderTest {

    private static final String VIDEO_ID = "BV1xx411c7mD";
    private static final int SERVICE_ID = SkipProviders.SERVICE_ID_BILIBILI;

    @BeforeAll
    static void registerHostProvider() {
        // Host wiring, as a Bilibili-capable client would do at startup.
        SkipProviders.registerServiceId(SERVICE_ID, new BilibiliProvider());
    }

    private static final String RESPONSE =
            "[{\"videoID\":\"" + VIDEO_ID + "\",\"segments\":["
            + "{\"UUID\":\"uuid-bili\",\"segment\":[3.0,9.5],"
            + "\"category\":\"sponsor\",\"actionType\":\"skip\"}]}]";

    private static final class RecordingFetcher implements Fetcher {
        final List<String> getUrls = new ArrayList<>();
        final List<String> postUrls = new ArrayList<>();
        final List<Map<String, String>> getHeaders = new ArrayList<>();
        final List<Map<String, String>> postHeaders = new ArrayList<>();

        @Override
        public String get(final String url) {
            getUrls.add(url);
            getHeaders.add(null);
            return RESPONSE;
        }

        @Override
        public String get(final String url, final Map<String, String> headers) {
            getUrls.add(url);
            getHeaders.add(headers);
            return RESPONSE;
        }

        @Override
        public String post(final String url) {
            postUrls.add(url);
            postHeaders.add(null);
            return "{}";
        }

        @Override
        public String post(final String url, final Map<String, String> headers) {
            postUrls.add(url);
            postHeaders.add(headers);
            return "{}";
        }
    }

    private static SegmentApiSettings settings() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.userId = "test-user-id";
        settings.includeSponsorCategory = true;
        return settings;
    }

    @Test
    void fetchUsesBsbsbDefaultsWithoutUserAgentAndWithOriginHeader() throws Exception {
        final RecordingFetcher fetcher = new RecordingFetcher();

        final VideoSegment[] segments = SkipProviders.getSegmentsResult(
                SERVICE_ID, VIDEO_ID, settings(), fetcher).segments;

        assertEquals(1, segments.length);
        assertEquals("uuid-bili", segments[0].uuid);
        assertEquals(SegmentCategory.SPONSOR, segments[0].category);
        assertEquals(3_000.0, segments[0].startTime);
        assertEquals(9_500.0, segments[0].endTime);
        assertEquals(SERVICE_ID, segments[0].serviceId);

        assertEquals(1, fetcher.getUrls.size());
        final String url = fetcher.getUrls.get(0);
        assertTrue(url.startsWith("https://bsbsb.top/api/skipSegments/"), url);
        // bsbsb.top rejects unknown query parameters.
        assertFalse(url.contains("userAgent="), url);
        assertEquals("SkipProviders",
                fetcher.getHeaders.get(0).get("Origin"));
    }

    @Test
    void fetchHonoursCustomApiUrlOverride() throws Exception {
        final RecordingFetcher fetcher = new RecordingFetcher();
        final SegmentApiSettings settings = settings();
        settings.apiUrl = "https://example.invalid/api/";

        SkipProviders.getSegmentsResult(SERVICE_ID, VIDEO_ID, settings, fetcher);

        assertTrue(fetcher.getUrls.get(0).startsWith(
                "https://example.invalid/api/skipSegments/"), fetcher.getUrls.get(0));
    }

    @Test
    void submitOmitsUserAgentAndSendsOriginHeader() throws Exception {
        final RecordingFetcher fetcher = new RecordingFetcher();
        final VideoSegment segment = new VideoSegment(
                "", 1000, 2000, SegmentCategory.SPONSOR,
                SegmentAction.SKIP, SERVICE_ID);

        SkipProviders.getProvider(SERVICE_ID)
                .submitSegment(VIDEO_ID, segment, settings(), fetcher);

        assertEquals(1, fetcher.postUrls.size());
        final String url = fetcher.postUrls.get(0);
        assertTrue(url.startsWith("https://bsbsb.top/api/skipSegments?"), url);
        assertFalse(url.contains("userAgent="), url);
        assertEquals("SkipProviders",
                fetcher.postHeaders.get(0).get("Origin"));
    }

    @Test
    void voteSendsOriginHeader() throws Exception {
        final RecordingFetcher fetcher = new RecordingFetcher();

        SkipProviders.getProvider(SERVICE_ID)
                .voteSegment("uuid-bili", 1, settings(), fetcher);

        assertEquals(1, fetcher.postUrls.size());
        assertTrue(fetcher.postUrls.get(0).startsWith(
                "https://bsbsb.top/api/voteOnSponsorTime?"), fetcher.postUrls.get(0));
        assertEquals("SkipProviders",
                fetcher.postHeaders.get(0).get("Origin"));
    }
}
