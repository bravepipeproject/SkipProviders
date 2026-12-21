package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentAction;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SegmentCategory;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;
import com.github.bravepipeproject.skipproviders.segments.internal.Utils;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * MuxCut (megacut-web.onrender.com) provider for Rumble segments.
 *
 * <p>MuxCut is <em>not</em> wire-compatible with the SponsorBlock server
 * API; this provider translates its REST shape (probed 2026‑12‑21) into
 * {@link VideoSegment}s:</p>
 * <ul>
 *   <li>Lookup is {@code GET segment-sets?platform=rumble&q={videoId}} —
 *       note that an {@code externalId} query parameter is ignored by the
 *       API, and {@code q} is a fuzzy search, so results are filtered to
 *       exact {@code externalId} matches client-side.</li>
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
 */
public final class MuxCutProvider implements SkipProvider {

    public static final String DEFAULT_API_URL = "https://megacut-web.onrender.com/api/";

    private static final String PLATFORM_VALUE = "rumble";

    @Override
    public String platform() {
        return SkipProviders.PLATFORM_RUMBLE;
    }

    @Override
    public String defaultApiUrl() {
        return DEFAULT_API_URL;
    }

    @Override
    public VideoSegment[] fetch(final int serviceId,
                                       final String videoId,
                                       final SegmentApiSettings settings,
                                       final Fetcher fetcher)
            throws UnsupportedEncodingException {
        if (videoId == null || settings == null || fetcher == null) {
            return new VideoSegment[0];
        }

        final String cleanVideoId = videoId.split("\\?")[0];
        final String baseUrl = normalizedBaseUrl(settings.apiUrl);

        final JsonArray sets;
        try {
            final String listUrl = baseUrl + "segment-sets?platform=" + PLATFORM_VALUE
                    + "&q=" + Utils.encodeUrlUtf8(cleanVideoId);
            sets = JsonParser.array().from(fetcher.get(listUrl));
        } catch (IOException | JsonParserException e) {
            return new VideoSegment[0];
        }

        final JsonObject chosen = chooseSet(sets, cleanVideoId);
        if (chosen == null) {
            return new VideoSegment[0];
        }

        JsonArray segmentArray = segmentsOf(chosen);
        if (segmentArray == null) {
            final String setId = chosen.getString("id");
            if (setId == null) {
                return new VideoSegment[0];
            }
            try {
                final String detailUrl = baseUrl + "segment-sets/"
                        + Utils.encodeUrlUtf8(setId);
                final JsonObject detail = JsonParser.object().from(fetcher.get(detailUrl));
                segmentArray = segmentsOf(detail);
            } catch (IOException | JsonParserException e) {
                return new VideoSegment[0];
            }
            if (segmentArray == null) {
                return new VideoSegment[0];
            }
        }

        final String setId = chosen.getString("id");
        final ArrayList<VideoSegment> result = new ArrayList<>();
        for (int i = 0; i < segmentArray.size(); i++) {
            final Object entry = segmentArray.get(i);
            if (!(entry instanceof JsonObject)) {
                continue;
            }
            final JsonObject segmentObject = (JsonObject) entry;
            final SegmentCategory category = categoryOrNull(segmentObject);
            if (category == null || !isEnabled(category, settings)) {
                continue;
            }
            final double startTime = numberOrZero(segmentObject, "start") * 1000;
            final double endTime = numberOrZero(segmentObject, "end") * 1000;
            final SegmentAction action = category == SegmentCategory.HIGHLIGHT
                    ? SegmentAction.POI : SegmentAction.SKIP;
            result.add(new VideoSegment(
                    setId + "-" + i, startTime, endTime, category, action, serviceId));
        }

        return sortedCopy(result).toArray(new VideoSegment[0]);
    }

    private static JsonObject chooseSet(final JsonArray sets, final String videoId) {
        JsonObject best = null;
        long bestVariant = Long.MAX_VALUE;
        for (final Object entry : sets) {
            if (!(entry instanceof JsonObject)) {
                continue;
            }
            final JsonObject candidate = (JsonObject) entry;
            if (!videoId.equals(candidate.getString("externalId"))) {
                continue;
            }
            final String status = candidate.getString("status");
            if (status != null && !"approved".equals(status)) {
                continue;
            }
            final long variant = longOrDefault(candidate, "variant", 1L);
            if (variant < bestVariant) {
                best = candidate;
                bestVariant = variant;
            }
        }
        return best;
    }

    private static JsonArray segmentsOf(final JsonObject object) {
        final Object segments = object.get("segments");
        return segments instanceof JsonArray ? (JsonArray) segments : null;
    }

    private static SegmentCategory categoryOrNull(final JsonObject segmentObject) {
        final String category = segmentObject.getString("category");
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

    static boolean isEnabled(final SegmentCategory category,
                             final SegmentApiSettings settings) {
        switch (category) {
            case SPONSOR:
                return settings.includeSponsorCategory;
            case INTRO:
                return settings.includeIntroCategory;
            case OUTRO:
                return settings.includeOutroCategory;
            case INTERACTION:
                return settings.includeInteractionCategory;
            case HIGHLIGHT:
                return settings.includeHighlightCategory;
            case SELF_PROMO:
                return settings.includeSelfPromoCategory;
            case NON_MUSIC:
                return settings.includeMusicCategory;
            case PREVIEW:
                return settings.includePreviewCategory;
            case FILLER:
                return settings.includeFillerCategory;
            default:
                return false;
        }
    }

    private static String normalizedBaseUrl(final String apiUrl) {
        final String base = apiUrl == null || apiUrl.isEmpty() ? DEFAULT_API_URL : apiUrl;
        return base.endsWith("/") ? base : base + "/";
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
