package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentAction;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SegmentCategory;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;
import com.github.bravepipeproject.skipproviders.segments.SegmentFetchResult;
import com.github.bravepipeproject.skipproviders.segments.internal.Utils;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * MuxCut (megacut-web.onrender.com) provider for Rumble segments.
 *
 * <p>MuxCut is <em>not</em> wire-compatible with the SponsorBlock server
 * API; this provider translates its REST shape (probed 2026‑12‑21) into
 * {@link VideoSegment}s:</p>
 * <ul>
 *   <li>Lookup is {@code GET segment-sets?platform=rumble&q={videoId}} —
 *       note that an {@code externalId} query parameter is ignored by the
 *       API, and {@code q} is a fuzzy search, so results are filtered
 *       client-side: an exact {@code externalId} match wins, falling back
 *       to a {@code sourceUrl} slug / {@code embedUrl} match. The fallback
 *       matters because hosts do not all identify a Rumble video the same
 *       way: MegaCut stores the embed id as {@code externalId}
 *       ({@code v7i3y10}), while a host may pass the watch-page slug id
 *       parsed from the URL ({@code v7kaayi}).</li>
 *   <li>Only {@code status == "approved"} sets are used (the list endpoint
 *       currently appears to return approved sets only even without a
 *       status parameter, but filtering defensively costs nothing).</li>
 *   <li>When several approved sets match one video, the lowest
 *       {@code variant} wins (all sampled live sets are variant 1; merging
 *       variants could double-skip the same ranges).</li>
 *   <li>List items carry no {@code segments} array, so the chosen set is
 *       fetched in full via {@code GET segment-sets/{id}}.</li>
 *   <li>Segment times are seconds (converted to milliseconds), categories
 *       are free-form strings in SponsorBlock vocabulary, there are no
 *       per-segment UUIDs (synthesized as {@code setId-index}) and no
 *       action types (everything is {@code SKIP}, except
 *       {@code poi_highlight} which maps to {@code POI}). Unknown
 *       categories are skipped instead of failing the whole fetch.</li>
 *   <li>MuxCut has no category filter parameter, so the settings include
 *       flags are applied client-side after mapping.</li>
 * </ul>
 *
 * <p>Submission and voting are not implemented: the submit endpoint shape
 * ({@code POST segment-sets}) has not been confirmed with the MuxCut
 * maintainer yet, and no voting endpoint is known.</p>
 *
 * <p>Requests are retried under a {@link RetryPolicy} (default
 * {@link #DEFAULT_RETRY_POLICY}: 5 attempts, 10 s pauses, 60 s total
 * budget) covering both transport and parse failures: the hosted instance
 * runs on a free tier that sleeps when idle, so cold-start requests
 * commonly fail transiently (502/503 or an HTML wake page) before
 * succeeding. Per-request timeouts belong to the host's {@link Fetcher}.</p>
 */
public final class MuxCutProvider implements SkipProvider {

    public static final String DEFAULT_API_URL = "https://megacut-web.onrender.com/api/";

    public static final RetryPolicy DEFAULT_RETRY_POLICY =
            new RetryPolicy(5, 10_000L, 60_000L);
    public static final int DEFAULT_TIMEOUT_SECONDS = 30;

    private static final String PLATFORM_VALUE = "rumble";

    private static final String PATH_SEGMENT_SETS = "segment-sets";
    private static final String QUERY_PLATFORM = "platform";
    private static final String QUERY_SEARCH = "q";

    private static final String KEY_ID = "id";
    private static final String KEY_EXTERNAL_ID = "externalId";
    private static final String KEY_SOURCE_URL = "sourceUrl";
    private static final String KEY_EMBED_URL = "embedUrl";
    private static final String KEY_STATUS = "status";
    private static final String KEY_VARIANT = "variant";
    private static final String KEY_SEGMENTS = "segments";
    private static final String KEY_CATEGORY = "category";
    private static final String KEY_START = "start";
    private static final String KEY_END = "end";

    private static final String STATUS_APPROVED = "approved";

    private static final long DEFAULT_VARIANT = 1L;
    private static final double MILLIS_PER_SECOND = 1000.0;

    private final RetryPolicy retryPolicy;
    private final Retry.Sleeper sleeper;
    private final Retry.Clock clock;

    public MuxCutProvider() {
        this(DEFAULT_RETRY_POLICY, Thread::sleep, System::nanoTime);
    }

    public MuxCutProvider(final RetryPolicy retryPolicy) {
        this(retryPolicy, Thread::sleep, System::nanoTime);
    }

    MuxCutProvider(final Retry.Sleeper sleeper) {
        this(DEFAULT_RETRY_POLICY, sleeper, System::nanoTime);
    }

    MuxCutProvider(final RetryPolicy retryPolicy,
                   final Retry.Sleeper sleeper,
                   final Retry.Clock clock) {
        this.retryPolicy = Objects.requireNonNull(retryPolicy);
        this.sleeper = Objects.requireNonNull(sleeper);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public String platform() {
        return SkipProviders.PLATFORM_RUMBLE;
    }

    @Override
    public String defaultApiUrl() {
        return DEFAULT_API_URL;
    }

    @Override
    public int timeoutSeconds() {
        return DEFAULT_TIMEOUT_SECONDS;
    }

    @Override
    public SegmentFetchResult fetchResult(final int serviceId,
                                          final String videoId,
                                          final SegmentApiSettings settings,
                                          final Fetcher fetcher) {
        if (settings == null || !Utils.hasEnabledCategory(settings)) {
            return SegmentFetchResult.disabled();
        }
        if (videoId == null || fetcher == null) {
            return SegmentFetchResult.failed(new IllegalArgumentException(
                    "videoId and fetcher are required"));
        }

        final String cleanVideoId = videoId.split("\\?")[0];
        final String baseUrl =
                Utils.normalizeSegmentApiUrl(settings.apiUrl, DEFAULT_API_URL);
        if (baseUrl == null) {
            return SegmentFetchResult.disabled();
        }

        final int timeout = timeoutSeconds();
        final JsonArray sets;
        try {
            final String listUrl = baseUrl + PATH_SEGMENT_SETS + "?" + QUERY_PLATFORM + "="
                    + PLATFORM_VALUE + "&" + QUERY_SEARCH + "="
                    + Utils.encodeUrlUtf8(cleanVideoId);
            sets = Retry.run(retryPolicy, sleeper, clock,
                    () -> JsonParser.array().from(fetcher.get(listUrl, timeout)));
        } catch (final IOException | JsonParserException e) {
            return SegmentFetchResult.failed(e);
        }

        final JsonObject chosen = chooseSet(sets, cleanVideoId);
        if (chosen == null) {
            return SegmentFetchResult.success(new VideoSegment[0]);
        }

        JsonArray segmentArray = segmentsOf(chosen);
        if (segmentArray == null) {
            final String setId = chosen.getString(KEY_ID);
            if (setId == null) {
                return SegmentFetchResult.failed(new IllegalStateException(
                        "MuxCut set has no id"));
            }
            try {
                final String detailUrl = baseUrl + PATH_SEGMENT_SETS + "/"
                        + Utils.encodeUrlUtf8(setId);
                final JsonObject detail = Retry.run(retryPolicy, sleeper, clock,
                        () -> JsonParser.object().from(fetcher.get(detailUrl, timeout)));
                segmentArray = segmentsOf(detail);
            } catch (final IOException | JsonParserException e) {
                return SegmentFetchResult.failed(e);
            }
            if (segmentArray == null) {
                return SegmentFetchResult.failed(new IllegalStateException(
                        "MuxCut set has no segments array"));
            }
        }

        final String setId = chosen.getString(KEY_ID);
        final ArrayList<VideoSegment> result = new ArrayList<>();
        for (int i = 0; i < segmentArray.size(); i++) {
            final Object entry = segmentArray.get(i);
            if (!(entry instanceof JsonObject)) {
                continue;
            }
            final JsonObject segmentObject = (JsonObject) entry;
            final SegmentCategory category = categoryOrNull(segmentObject);
            if (category == null || !Utils.isEnabled(category, settings)) {
                continue;
            }
            final double startTime = numberOrZero(segmentObject, KEY_START) * MILLIS_PER_SECOND;
            final double endTime = numberOrZero(segmentObject, KEY_END) * MILLIS_PER_SECOND;
            final SegmentAction action = category == SegmentCategory.HIGHLIGHT
                    ? SegmentAction.POI : SegmentAction.SKIP;
            result.add(new VideoSegment(
                    setId + "-" + i, startTime, endTime, category, action, serviceId));
        }

        return SegmentFetchResult.success(
                sortedCopy(result).toArray(new VideoSegment[0]));
    }

    private static JsonObject chooseSet(final JsonArray sets, final String videoId) {
        JsonObject best = null;
        long bestVariant = Long.MAX_VALUE;
        int bestRank = Integer.MAX_VALUE;
        for (final Object entry : sets) {
            if (!(entry instanceof JsonObject)) {
                continue;
            }
            final JsonObject candidate = (JsonObject) entry;
            final int rank;
            if (videoId.equals(candidate.getString(KEY_EXTERNAL_ID))) {
                rank = 0;
            } else if (matchesBySourceUrl(candidate, videoId)) {
                rank = 1;
            } else {
                continue;
            }
            final String status = candidate.getString(KEY_STATUS);
            if (status != null && !STATUS_APPROVED.equals(status)) {
                continue;
            }
            final long variant = longOrDefault(candidate, KEY_VARIANT, DEFAULT_VARIANT);
            if (rank < bestRank || (rank == bestRank && variant < bestVariant)) {
                best = candidate;
                bestRank = rank;
                bestVariant = variant;
            }
        }
        return best;
    }

    /**
     * A set also matches when the host identified the video by its
     * watch-page slug id rather than MegaCut's embed-id {@code externalId}:
     * the slug is the first path segment of {@code sourceUrl}
     * ({@code https://rumble.com/{slugId}-{title}.html}), and the embed id
     * appears in {@code embedUrl} ({@code https://rumble.com/embed/{id}/}).
     */
    private static boolean matchesBySourceUrl(final JsonObject candidate,
                                              final String videoId) {
        final String sourceUrl = candidate.getString(KEY_SOURCE_URL);
        if (sourceUrl != null) {
            final String fileName = sourceUrl.substring(sourceUrl.lastIndexOf('/') + 1);
            if (fileName.equals(videoId)
                    || fileName.startsWith(videoId + "-")
                    || fileName.startsWith(videoId + ".")) {
                return true;
            }
        }
        final String embedUrl = candidate.getString(KEY_EMBED_URL);
        return embedUrl != null && embedUrl.contains("/embed/" + videoId + "/");
    }

    private static JsonArray segmentsOf(final JsonObject object) {
        final Object segments = object.get(KEY_SEGMENTS);
        return segments instanceof JsonArray ? (JsonArray) segments : null;
    }

    private static SegmentCategory categoryOrNull(final JsonObject segmentObject) {
        final String category = segmentObject.getString(KEY_CATEGORY);
        if (category == null) {
            return null;
        }
        try {
            return SegmentCategory.fromApiName(category);
        } catch (IllegalArgumentException e) {
            // MuxCut categories are free-form strings; unknown values from a
            // newer deployment must not fail fetching for known categories.
            return null;
        }
    }

    private static double numberOrZero(final JsonObject object, final String key) {
        final Object value = object.get(key);
        return value instanceof Number ? ((Number) value).doubleValue() : 0;
    }

    private static long longOrDefault(final JsonObject object, final String key,
                                      final long defaultValue) {
        final Object value = object.get(key);
        return value instanceof Number ? ((Number) value).longValue() : defaultValue;
    }

    private static final Comparator<VideoSegment> BY_START_TIME =
            Comparator.comparingDouble(segment -> segment.startTime);

    static List<VideoSegment> sortedCopy(
            final List<VideoSegment> segments) {
        final ArrayList<VideoSegment> copy = new ArrayList<>(segments);
        copy.sort(BY_START_TIME);
        return copy;
    }
}
