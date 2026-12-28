package com.github.bravepipeproject.skipproviders.segments;

import com.github.bravepipeproject.skipproviders.common.Fetcher;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;

import com.github.bravepipeproject.skipproviders.segments.internal.Utils;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Map;

/**
 * SponsorBlock API client.
 *
 * <p>Adapted from PipePipeExtractor's
 * {@code com.github.bravepipeproject.skipproviders.segments.SponsorBlockProtocolClient}
 * (itself imported from Tubular/TubularExtractor), with the extractor
 * couplings removed:</p>
 * <ul>
 *   <li>{@code StreamExtractor}/{@code StreamInfo} parameters are replaced by
 *       plain {@code serviceId} and {@code videoId} arguments; deciding
 *       whether a service supports SponsorBlock is the caller's job.</li>
 *   <li>{@code NewPipe.getDownloader()} is replaced by a {@link Fetcher}
 *       supplied by the host application.</li>
 *   <li>{@code Utils.encodeUrlUtf8}/{@code Utils.toSha256} live in this
 *       library's own internal {@link Utils} class, so call sites
 *       keep upstream's exact form.</li>
 *   <li>The {@code userAgent} query parameter and extra request headers
 *       are parameters (with upstream-shaped defaults) because bsbsb.top
 *       rejects unknown query parameters and requires an {@code Origin}
 *       header; see the {@code BilibiliProvider} provider.</li>
 *   <li>The API base URL comes from {@link SegmentApiSettings#apiUrl}
 *       instead of a per-service lookup, so additional providers (for
 *       example a SponsorBlock-compatible database for another service) can
 *       be plugged in by the caller.</li>
 *   <li>A failure-propagating {@code getSegmentsOrThrow} variant was added
 *       locally so providers can expose transport/parse failures through
 *       {@link SegmentFetchResult}; it is public only for the provider
 *       subpackage. The public {@code getSegments} keeps upstream's
 *       empty-array-on-failure behavior.</li>
 *   <li>Submit/vote return the response body {@code String} instead of the
 *       extractor {@code Response} type.</li>
 * </ul>
 *
 * <p>Field and variable names are deliberately kept identical to
 * PipePipeExtractor/TubularExtractor; class names were renamed once
 * (see SYNCING.md) so that upstream changes there can be
 * synced into this library with minimal pain. The package was renamed to
 * {@code com.github.bravepipeproject.skipproviders.segments} before first publish so
 * this artifact has its own identity and cannot clash with extractor
 * classes if upstream ever gains its own sponsorblock package; see
 * SYNCING.md in the repository root.</p>
 */
public final class SponsorBlockProtocolClient {

    private SponsorBlockProtocolClient() {
    }

    public static VideoSegment[] getSegments(final int serviceId,
                                                    String videoId,
                                                    final SegmentApiSettings apiSettings,
                                                    final Fetcher fetcher)
            throws UnsupportedEncodingException {
        return getSegments(serviceId, videoId, apiSettings, fetcher, true, null);
    }

    /**
     * @param includeUserAgentParam whether to append the {@code userAgent}
     *        query parameter sponsor.ajay.app expects; bsbsb.top rejects
     *        unknown query parameters, so the Bilibili provider passes false
     * @param headers additional request headers (for example bsbsb.top's
     *        required {@code Origin} header), or {@code null}
     */
    public static VideoSegment[] getSegments(final int serviceId,
                                                    String videoId,
                                                    final SegmentApiSettings apiSettings,
                                                    final Fetcher fetcher,
                                                    final boolean includeUserAgentParam,
                                                    final Map<String, String> headers)
            throws UnsupportedEncodingException {
        try {
            return getSegmentsOrThrow(serviceId, videoId, apiSettings, fetcher,
                    includeUserAgentParam, headers, 0);
        } catch (final IOException | JsonParserException e) {
            return new VideoSegment[0];
        }
    }

    /**
     * Failure-propagating variant of {@link #getSegments(int, String,
     * SegmentApiSettings, Fetcher, boolean, Map)}, added locally (not
     * upstream) so providers can report transport and parse failures in a
     * {@link SegmentFetchResult}. Public only for the provider subpackage;
     * prefer the provider facade. Configuration guards (null videoId or
     * fetcher, missing API URL, no enabled categories) still return an
     * empty array rather than throwing.
     */
    public static VideoSegment[] getSegmentsOrThrow(final int serviceId,
                                                    String videoId,
                                                    final SegmentApiSettings apiSettings,
                                                    final Fetcher fetcher,
                                                    final boolean includeUserAgentParam,
                                                    final Map<String, String> headers,
                                                    final int timeoutSeconds)
            throws IOException, JsonParserException {
        if (videoId == null || apiSettings == null || fetcher == null
                || apiSettings.apiUrl == null || apiSettings.apiUrl.isEmpty()) {
            return new VideoSegment[0];
        }

        videoId = videoId.split("\\?")[0];

        final ArrayList<String> categoryParamList = new ArrayList<>();

        if (apiSettings.includeSponsorCategory) {
            categoryParamList.add(SegmentCategory.SPONSOR.getApiName());
        }
        if (apiSettings.includeIntroCategory) {
            categoryParamList.add(SegmentCategory.INTRO.getApiName());
        }
        if (apiSettings.includeOutroCategory) {
            categoryParamList.add(SegmentCategory.OUTRO.getApiName());
        }
        if (apiSettings.includeInteractionCategory) {
            categoryParamList.add(SegmentCategory.INTERACTION.getApiName());
        }
        if (apiSettings.includeHighlightCategory) {
            categoryParamList.add(SegmentCategory.HIGHLIGHT.getApiName());
        }
        if (apiSettings.includeSelfPromoCategory) {
            categoryParamList.add(SegmentCategory.SELF_PROMO.getApiName());
        }
        if (apiSettings.includeMusicCategory) {
            categoryParamList.add(SegmentCategory.NON_MUSIC.getApiName());
        }
        if (apiSettings.includePreviewCategory) {
            categoryParamList.add(SegmentCategory.PREVIEW.getApiName());
        }
        if (apiSettings.includeFillerCategory) {
            categoryParamList.add(SegmentCategory.FILLER.getApiName());
        }
        if (apiSettings.includeHookCategory) {
            categoryParamList.add(SegmentCategory.HOOK.getApiName());
        }

        if (categoryParamList.isEmpty()) {
            return new VideoSegment[0];
        }

        final String categoryParams = Utils.encodeUrlUtf8(
                "[\"" + String.join("\",\"", categoryParamList) + "\"]");

        final String actionParams = Utils.encodeUrlUtf8("[\"skip\",\"poi\"]");

        final String videoIdHash;
        try {
            videoIdHash = Utils.toSha256(videoId);
        } catch (NoSuchAlgorithmException e) {
            return new VideoSegment[0];
        }

        final String apiUrl = apiSettings.apiUrl;
        final String url = apiUrl + "skipSegments/" + videoIdHash.substring(0, 4)
                + "?categories=" + categoryParams
                + "&actionTypes=" + actionParams
                + (includeUserAgentParam ? "&userAgent=Mozilla/5.0" : "");

        final String responseBody;
        if (headers == null) {
            responseBody = timeoutSeconds > 0
                    ? fetcher.get(url, timeoutSeconds) : fetcher.get(url);
        } else {
            responseBody = timeoutSeconds > 0
                    ? fetcher.get(url, headers, timeoutSeconds) : fetcher.get(url, headers);
        }
        final JsonArray responseArray = JsonParser.array().from(responseBody);
        final ArrayList<VideoSegment> result = new ArrayList<>();
        if (responseArray == null) {
            return result.toArray(new VideoSegment[0]);
        }

        for (final Object obj1 : responseArray) {
            if (!(obj1 instanceof JsonObject)) {
                continue;
            }
            final JsonObject jObj1 = (JsonObject) obj1;
            final Object responseVideoId = jObj1.get("videoID");
            if (!(responseVideoId instanceof String) || !videoId.equals(responseVideoId)) {
                continue;
            }
            final Object segments = jObj1.get("segments");
            if (!(segments instanceof JsonArray)) {
                continue;
            }
            final JsonArray segmentArray = (JsonArray) segments;

            for (final Object obj2 : segmentArray) {
                if (!(obj2 instanceof JsonObject)) {
                    continue;
                }
                final JsonObject jObj2 = (JsonObject) obj2;
                final Object segmentInfoObj = jObj2.get("segment");
                if (!(segmentInfoObj instanceof JsonArray)) {
                    continue;
                }
                final JsonArray segmentInfo = (JsonArray) segmentInfoObj;
                if (segmentInfo.size() < 2
                        || !(segmentInfo.get(0) instanceof Number)
                        || !(segmentInfo.get(1) instanceof Number)) {
                    continue;
                }
                final Object categoryObj = jObj2.get("category");
                final Object actionObj = jObj2.get("actionType");
                if (!(categoryObj instanceof String) || !(actionObj instanceof String)) {
                    continue;
                }
                final SegmentCategory category;
                final SegmentAction action;
                try {
                    category = SegmentCategory.fromApiName((String) categoryObj);
                    action = SegmentAction.fromApiName((String) actionObj);
                } catch (final IllegalArgumentException e) {
                    continue;
                }
                final Object uuidObj = jObj2.get("UUID");
                final String uuid = uuidObj instanceof String ? (String) uuidObj : null;
                final double startTime = ((Number) segmentInfo.get(0)).doubleValue() * 1000;
                final double endTime = ((Number) segmentInfo.get(1)).doubleValue() * 1000;
                if (!Utils.isValidSegmentRange(startTime, endTime)) {
                    continue;
                }
                result.add(new VideoSegment(uuid, startTime, endTime,
                        category, action, serviceId));
            }
        }

        return result.toArray(new VideoSegment[0]);
    }

    public static String submitVideoSegment(
            String videoId,
            final VideoSegment segment,
            final String apiUrl,
            final String userId,
            final Fetcher fetcher)
            throws IOException {
        return submitVideoSegment(
                videoId, segment, apiUrl, userId, fetcher, true, null);
    }

    public static String submitVideoSegment(
            String videoId,
            final VideoSegment segment,
            final String apiUrl,
            final String userId,
            final Fetcher fetcher,
            final boolean includeUserAgentParam,
            final Map<String, String> headers)
            throws IOException {
        return submitVideoSegment(videoId, segment, apiUrl, userId, fetcher,
                includeUserAgentParam, headers, 0);
    }

    /**
     * Timeout-aware submit variant used by protocol providers. Public only
     * for the provider subpackage; prefer {@code SkipProvider.submitSegment}.
     */
    public static String submitVideoSegment(
            String videoId,
            final VideoSegment segment,
            final String apiUrl,
            final String userId,
            final Fetcher fetcher,
            final boolean includeUserAgentParam,
            final Map<String, String> headers,
            final int timeoutSeconds)
            throws IOException {
        if (segment.category == SegmentCategory.PENDING) {
            return null;
        }

        videoId = videoId.split("\\?")[0];

        final String actionType = segment.category == SegmentCategory.HIGHLIGHT
                ? "poi"
                : "skip";

        final double startInSeconds = segment.startTime / 1000.0;
        final double endInSeconds = segment.category == SegmentCategory.HIGHLIGHT
                ? startInSeconds
                : segment.endTime / 1000.0;

        final String encodedVideoId = Utils.encodeUrlUtf8(videoId);
        final String encodedUserId = Utils.encodeUrlUtf8(userId == null ? "" : userId);
        final String url = apiUrl + "skipSegments?"
                + "videoID=" + encodedVideoId
                + "&startTime=" + startInSeconds
                + "&endTime=" + endInSeconds
                + "&category=" + segment.category.getApiName()
                + "&userID=" + encodedUserId
                + (includeUserAgentParam ? "&userAgent=SkipProviders/0.0.1" : "")
                + "&actionType=" + actionType;
        return post(fetcher, url, headers, timeoutSeconds);
    }

    public static String submitVideoSegmentVote(final String uuid,
                                                       final String apiUrl,
                                                       final int vote,
                                                       final String userId,
                                                       final Fetcher fetcher)
            throws IOException {
        return submitVideoSegmentVote(uuid, apiUrl, vote, userId, fetcher, null);
    }

    public static String submitVideoSegmentVote(final String uuid,
                                                       final String apiUrl,
                                                       final int vote,
                                                       final String userId,
                                                       final Fetcher fetcher,
                                                       final Map<String, String> headers)
            throws IOException {
        return submitVideoSegmentVote(uuid, apiUrl, vote, userId, fetcher,
                headers, 0);
    }

    /**
     * Timeout-aware vote variant used by protocol providers. Public only
     * for the provider subpackage; prefer {@code SkipProvider.voteSegment}.
     */
    public static String submitVideoSegmentVote(final String uuid,
                                                final String apiUrl,
                                                final int vote,
                                                final String userId,
                                                final Fetcher fetcher,
                                                final Map<String, String> headers,
                                                final int timeoutSeconds)
            throws IOException {
        final String encodedUuid = Utils.encodeUrlUtf8(uuid == null ? "" : uuid);
        final String encodedUserId = Utils.encodeUrlUtf8(userId == null ? "" : userId);
        final String url = apiUrl + "voteOnSponsorTime?"
                + "UUID=" + encodedUuid
                + "&userID=" + encodedUserId
                + "&type=" + vote;

        return post(fetcher, url, headers, timeoutSeconds);
    }

    private static String post(final Fetcher fetcher,
                               final String url,
                               final Map<String, String> headers,
                               final int timeoutSeconds) throws IOException {
        if (headers == null) {
            return timeoutSeconds > 0
                    ? fetcher.post(url, timeoutSeconds) : fetcher.post(url);
        }
        return timeoutSeconds > 0
                ? fetcher.post(url, headers, timeoutSeconds)
                : fetcher.post(url, headers);
    }
}
