package com.github.bravepipeproject.skipproviders.ratings;

import com.github.bravepipeproject.skipproviders.common.Fetcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ReturnYouTubeDislikeClientTest {

    private static final String VIDEO_ID = "dQw4w9WgXcQ";

    // Shape of a real returnyoutubedislikeapi.com/votes response (2026-12-21).
    private static final String RESPONSE =
            "{\"id\":\"" + VIDEO_ID + "\",\"dateCreated\":\"2022-04-09T22:01:38.222268Z\","
            + "\"likes\":19594515,\"rawDislikes\":6774,\"rawLikes\":131743,"
            + "\"dislikes\":524304,\"rating\":4.89575849357758,"
            + "\"viewCount\":1848335585,\"deleted\":false}";

    private static final class RecordingFetcher implements Fetcher {
        final List<String> getUrls = new ArrayList<>();
        boolean fail;

        @Override
        public String get(final String url) throws IOException {
            getUrls.add(url);
            if (fail) {
                throw new IOException("network down");
            }
            return RESPONSE;
        }

        @Override
        public String post(final String url) {
            return "{}";
        }
    }

    @Test
    void getInfoParsesCountsWithDefaultApiUrl() {
        final RecordingFetcher fetcher = new RecordingFetcher();

        final ReturnYouTubeDislikeInfo info =
                ReturnYouTubeDislikeClient.getInfo(VIDEO_ID, fetcher);

        assertEquals(19594515L, info.likes);
        assertEquals(524304L, info.dislikes);
        assertEquals(4.89575849357758, info.rating);
        assertEquals(1848335585L, info.viewCount);
        assertEquals(false, info.deleted);
        // No settings supplied: the library default URL must be used.
        assertEquals("https://returnyoutubedislikeapi.com/votes?videoId=" + VIDEO_ID,
                fetcher.getUrls.get(0));
    }

    @Test
    void getInfoHonoursCustomApiUrl() {
        final RecordingFetcher fetcher = new RecordingFetcher();
        final ReturnYouTubeDislikeApiSettings settings =
                new ReturnYouTubeDislikeApiSettings();
        settings.apiUrl = "https://example.invalid/api";

        ReturnYouTubeDislikeClient.getInfo(VIDEO_ID, settings, fetcher);

        assertTrue(fetcher.getUrls.get(0).startsWith(
                "https://example.invalid/api/votes?videoId="), fetcher.getUrls.get(0));
    }

    @Test
    void effectiveApiUrlDefaultsAndNormalizes() {
        assertEquals(ReturnYouTubeDislikeClient.DEFAULT_API_URL,
                ReturnYouTubeDislikeClient.effectiveApiUrl(null));

        final ReturnYouTubeDislikeApiSettings settings =
                new ReturnYouTubeDislikeApiSettings();
        settings.apiUrl = "https://example.invalid/api";
        assertEquals("https://example.invalid/api/",
                ReturnYouTubeDislikeClient.effectiveApiUrl(settings));
    }

    @Test
    void getDislikesReturnsMinusOneOnFailure() {
        final RecordingFetcher fetcher = new RecordingFetcher();
        fetcher.fail = true;

        assertNull(ReturnYouTubeDislikeClient.getInfo(VIDEO_ID, fetcher));
        assertEquals(-1L,
                ReturnYouTubeDislikeClient.getDislikes(VIDEO_ID, null, fetcher));
    }

    @Test
    void getInfoEncodesVideoIdInQuery() {
        final RecordingFetcher fetcher = new RecordingFetcher();

        ReturnYouTubeDislikeClient.getInfo("abc&x=y#z", fetcher);

        assertEquals(
                "https://returnyoutubedislikeapi.com/votes?videoId=abc%26x%3Dy%23z",
                fetcher.getUrls.get(0));
    }

    @Test
    void getInfoRejectsInvalidApiUrlWithoutFetching() {
        final RecordingFetcher fetcher = new RecordingFetcher();
        final ReturnYouTubeDislikeApiSettings settings =
                new ReturnYouTubeDislikeApiSettings();
        settings.apiUrl = "https://example.invalid/api?query=1";

        assertNull(ReturnYouTubeDislikeClient.getInfo(VIDEO_ID, settings, fetcher));
        assertTrue(fetcher.getUrls.isEmpty());
    }
}
