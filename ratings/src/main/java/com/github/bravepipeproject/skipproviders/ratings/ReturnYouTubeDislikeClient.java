package com.github.bravepipeproject.skipproviders.ratings;

import com.github.bravepipeproject.skipproviders.common.internal.BaseUrls;

import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;

import com.github.bravepipeproject.skipproviders.common.Fetcher;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Fetch-only client for the ReturnYouTubeDislike API
 * (returnyoutubedislikeapi.com), which estimates YouTube's hidden
 * dislike count from a public vote database.
 *
 * <p>Adapted from TubularExtractor's
 * {@code returnyoutubedislike.ReturnYouTubeDislikeExtractorHelper}
 * (PipePipeExtractor has no equivalent package; it hardcodes this fetch
 * inside its YouTube extractor behind a service flag). Differences:
 * {@code StreamInfo} is replaced by a plain video ID, transport goes
 * through {@link Fetcher}, and the API URL defaults to
 * {@link #DEFAULT_API_URL} when the settings carry none — callers that
 * implement an enable/disable preference simply do not call this client
 * when disabled, as BravePipe does today.</p>
 *
 * <p>Vote <em>registration</em> on the ReturnYouTubeDislike server is
 * intentionally not implemented (it involves a proof-of-work exchange;
 * no NewPipe-family client registers votes, they only display counts).</p>
 */
public final class ReturnYouTubeDislikeClient {

    public static final String DEFAULT_API_URL = "https://returnyoutubedislikeapi.com/";

    private ReturnYouTubeDislikeClient() {
    }

    /**
     * Resolves the API base URL actually used for the given settings:
     * the user-supplied one when set, otherwise {@link #DEFAULT_API_URL}
     * (trailing-slash normalized, as passed to requests). Intended for
     * settings screens and diagnostics.
     */
    public static String effectiveApiUrl(
            final ReturnYouTubeDislikeApiSettings settings) {
        return normalizedBaseUrl(settings);
    }

    /**
     * @return the estimated counts, or {@code null} when the video ID or
     *         fetcher is missing, transport fails, or the response cannot
     *         be parsed
     */
    public static ReturnYouTubeDislikeInfo getInfo(
            final String videoId,
            final ReturnYouTubeDislikeApiSettings settings,
            final Fetcher fetcher) {
        if (videoId == null || fetcher == null) {
            return null;
        }

        final String cleanVideoId = videoId.split("\\?")[0];
        final String baseUrl = normalizedBaseUrl(settings);
        if (baseUrl == null) {
            return null;
        }
        final String encodedVideoId;
        try {
            encodedVideoId = URLEncoder.encode(cleanVideoId, StandardCharsets.UTF_8.name());
        } catch (final UnsupportedEncodingException e) {
            return null;
        }
        final String url = baseUrl + "votes?videoId=" + encodedVideoId;

        final JsonObject response;
        try {
            response = JsonParser.object().from(fetcher.get(url));
        } catch (IOException | JsonParserException e) {
            return null;
        }

        if (response == null) {
            return null;
        }

        final long likes = response.getLong("likes", 0);
        final long dislikes = response.getLong("dislikes", 0);
        final double rating = response.getDouble("rating", 0);
        final long viewCount = response.getLong("viewCount", 0);
        final boolean deleted = response.getBoolean("deleted", false);

        return new ReturnYouTubeDislikeInfo(likes, dislikes, rating, viewCount, deleted);
    }

    public static ReturnYouTubeDislikeInfo getInfo(final String videoId,
                                                   final Fetcher fetcher) {
        return getInfo(videoId, null, fetcher);
    }

    /**
     * Convenience for callers that only display a dislike count.
     *
     * @return the estimated dislike count, or {@code -1} when unavailable
     *         (the fallback convention BravePipe's UI already uses)
     */
    public static long getDislikes(final String videoId,
                                   final ReturnYouTubeDislikeApiSettings settings,
                                   final Fetcher fetcher) {
        final ReturnYouTubeDislikeInfo info = getInfo(videoId, settings, fetcher);
        return info == null ? -1 : info.dislikes;
    }

    private static String normalizedBaseUrl(
            final ReturnYouTubeDislikeApiSettings settings) {
        final String apiUrl = settings == null ? null : settings.apiUrl;
        return BaseUrls.normalizeBaseUrl(apiUrl, DEFAULT_API_URL);
    }
}
