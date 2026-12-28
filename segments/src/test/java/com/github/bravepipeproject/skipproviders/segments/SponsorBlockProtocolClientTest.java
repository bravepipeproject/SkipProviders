package com.github.bravepipeproject.skipproviders.segments;

import com.github.bravepipeproject.skipproviders.common.Fetcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

class SponsorBlockProtocolClientTest {

    private static final String VIDEO_ID = "dQw4w9WgXcQ";
    private static final int SERVICE_ID = 0;

    private static final String RESPONSE =
            "[{\"videoID\":\"" + VIDEO_ID + "\",\"segments\":["
                    + "{\"UUID\":\"uuid-sponsor\",\"segment\":[10.0,20.0],"
                    + "\"category\":\"sponsor\",\"actionType\":\"skip\"},"
                    + "{\"UUID\":\"uuid-highlight\",\"segment\":[42.0,42.0],"
                    + "\"category\":\"poi_highlight\",\"actionType\":\"poi\"}"
                    + "]}]";

    private static SegmentApiSettings settings() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.apiUrl = "https://sponsor.ajay.app/api/";
        settings.userId = "test-user-id";
        settings.includeSponsorCategory = true;
        settings.includeHighlightCategory = true;
        return settings;
    }

    private static Fetcher fakeFetcher(final AtomicReference<String> capturedGetUrl) {
        return new Fetcher() {
            @Override
            public String get(final String url) throws IOException {
                capturedGetUrl.set(url);
                return RESPONSE;
            }

            @Override
            public String post(final String url) throws IOException {
                capturedGetUrl.set(url);
                return "{}";
            }
        };
    }

    @Test
    void getSegmentsParsesSkipAndHighlightSegments() throws Exception {
        final VideoSegment[] segments = SponsorBlockProtocolClient.getSegments(
                SERVICE_ID, VIDEO_ID, settings(), fakeFetcher(new AtomicReference<>()));

        assertEquals(2, segments.length);

        assertEquals("uuid-sponsor", segments[0].uuid);
        assertEquals(SegmentCategory.SPONSOR, segments[0].category);
        assertEquals(SegmentAction.SKIP, segments[0].action);
        assertEquals(10_000.0, segments[0].startTime);
        assertEquals(20_000.0, segments[0].endTime);
        assertEquals(SERVICE_ID, segments[0].serviceId);

        // Highlight (poi) segments have start == end in API responses; the
        // segment constructor widens them by one second for seekbar display.
        assertEquals(SegmentCategory.HIGHLIGHT, segments[1].category);
        assertEquals(SegmentAction.POI, segments[1].action);
        assertEquals(42_000.0, segments[1].startTime);
        assertEquals(43_000.0, segments[1].endTime);
    }

    @Test
    void getSegmentsUsesHashedPrefixAndCategoryParams() throws Exception {
        final AtomicReference<String> capturedUrl = new AtomicReference<>();
        SponsorBlockProtocolClient.getSegments(
                SERVICE_ID, VIDEO_ID, settings(), fakeFetcher(capturedUrl));

        final String url = capturedUrl.get();
        // Only the first 4 hex chars of the SHA-256 of the video ID leave the device.
        assertTrue(url.startsWith("https://sponsor.ajay.app/api/skipSegments/"), url);
        assertTrue(url.contains("categories="), url);
        assertTrue(url.contains("sponsor"), url);
        assertTrue(url.contains("poi_highlight"), url);
        assertTrue(url.contains("actionTypes="), url);
        assertTrue(!url.contains(VIDEO_ID), url);
    }

    @Test
    void getSegmentsRequestsAndParsesHookCategory() throws Exception {
        final SegmentApiSettings settings = settings();
        settings.includeHookCategory = true;
        final AtomicReference<String> capturedUrl = new AtomicReference<>();
        final String hookResponse =
                "[{\"videoID\":\"" + VIDEO_ID + "\",\"segments\":["
                        + "{\"UUID\":\"uuid-hook\",\"segment\":[0.0,4.5],"
                        + "\"category\":\"hook\",\"actionType\":\"skip\"}]}]";
        final Fetcher fetcher = new Fetcher() {
            @Override
            public String get(final String url) {
                capturedUrl.set(url);
                return hookResponse;
            }

            @Override
            public String post(final String url) {
                return "{}";
            }
        };

        final VideoSegment[] segments =
                SponsorBlockProtocolClient.getSegments(SERVICE_ID, VIDEO_ID, settings, fetcher);

        assertEquals(1, segments.length);
        assertEquals(SegmentCategory.HOOK, segments[0].category);
        assertEquals(SegmentAction.SKIP, segments[0].action);
        assertEquals(4_500.0, segments[0].endTime);
        assertTrue(capturedUrl.get().contains("hook"), capturedUrl.get());
    }

    @Test
    void getSegmentsReturnsEmptyWhenDisabled() throws Exception {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.apiUrl = "https://sponsor.ajay.app/api/";

        final VideoSegment[] segments = SponsorBlockProtocolClient.getSegments(
                SERVICE_ID, VIDEO_ID, settings, fakeFetcher(new AtomicReference<>()));

        assertEquals(0, segments.length);
    }

    @Test
    void getSegmentsReturnsEmptyOnTransportFailure() throws Exception {
        final Fetcher failing = new Fetcher() {
            @Override
            public String get(final String url) throws IOException {
                throw new IOException("network down");
            }

            @Override
            public String post(final String url) throws IOException {
                throw new IOException("network down");
            }
        };

        final VideoSegment[] segments = SponsorBlockProtocolClient.getSegments(
                SERVICE_ID, VIDEO_ID, settings(), failing);

        assertEquals(0, segments.length);
    }

    @Test
    void malformedEntriesAreSkippedAndSegmentTimesValidated() throws Exception {
        final String malformed =
                "[null,"
                + "{\"videoID\":null,\"segments\":[]},"
                + "{\"videoID\":\"" + VIDEO_ID + "\",\"segments\":[null,"
                + "{\"segment\":[1,2],\"category\":\"sponsor\",\"actionType\":\"skip\"},"
                + "{\"segment\":\"bad\",\"category\":\"sponsor\",\"actionType\":\"skip\"},"
                + "{\"segment\":[3,2],\"UUID\":\"reversed\",\"category\":\"sponsor\",\"actionType\":\"skip\"},"
                + "{\"segment\":[-1,2],\"UUID\":\"negative\",\"category\":\"sponsor\",\"actionType\":\"skip\"},"
                + "{\"segment\":[1,2],\"UUID\":\"unknown\",\"category\":\"nope\",\"actionType\":\"skip\"},"
                + "{\"segment\":[1,2],\"UUID\":\"good\",\"category\":\"sponsor\",\"actionType\":\"skip\"}]}]";
        final Fetcher fetcher = new Fetcher() {
            @Override
            public String get(final String url) {
                return malformed;
            }

            @Override
            public String post(final String url) {
                return "{}";
            }
        };

        final VideoSegment[] segments =
                SponsorBlockProtocolClient.getSegments(SERVICE_ID, VIDEO_ID, settings(), fetcher);

        assertEquals(1, segments.length);
        assertEquals("good", segments[0].uuid);
    }

    @Test
    void submitAndVoteEncodeDynamicQueryValues() throws Exception {
        final List<String> postUrls = new ArrayList<>();
        final Fetcher fetcher = new Fetcher() {
            @Override
            public String get(final String url) {
                return "[]";
            }

            @Override
            public String post(final String url) {
                postUrls.add(url);
                return "{}";
            }
        };
        final VideoSegment segment = new VideoSegment(
                "uuid", 1000, 2000, SegmentCategory.SPONSOR,
                SegmentAction.SKIP, SERVICE_ID);

        SponsorBlockProtocolClient.submitVideoSegment(
                "vid&1", segment, "https://example.invalid/api/", "user&id=x", fetcher);
        SponsorBlockProtocolClient.submitVideoSegmentVote(
                "uuid#2", 1, "https://example.invalid/api/", "user&id=x", fetcher);

        assertEquals(2, postUrls.size());
        assertTrue(postUrls.get(0).contains("videoID=vid%261"), postUrls.get(0));
        assertTrue(postUrls.get(0).contains("userID=user%26id%3Dx"), postUrls.get(0));
        assertTrue(postUrls.get(1).contains("UUID=uuid%232"), postUrls.get(1));
        assertTrue(postUrls.get(1).contains("userID=user%26id%3Dx"), postUrls.get(1));
    }
}
