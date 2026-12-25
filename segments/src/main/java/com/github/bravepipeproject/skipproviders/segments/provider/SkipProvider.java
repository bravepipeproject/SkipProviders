package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;
import com.github.bravepipeproject.skipproviders.segments.SegmentFetchResult;
import com.github.bravepipeproject.skipproviders.segments.internal.Utils;

import java.io.IOException;
import java.io.UnsupportedEncodingException;

/**
 * A segment database backend (for example the SponsorBlock server for
 * YouTube, or MuxCut for Rumble) normalized behind one interface.
 *
 * <p>Providers differ in endpoint shape, request privacy (hash-prefixed
 * lookup vs raw video ID), response format, and capabilities, but clients
 * only ever see {@link VideoSegment}s with SponsorBlock category
 * and action enums. Register implementations with {@link SkipProviders}
 * and fetch through its facade.</p>
 */
public interface SkipProvider {

    /**
     * @return the platform key clients use to select this provider
     *         (for example {@code "youtube"} or {@code "rumble"}); see the
     *         {@code PLATFORM_*} constants on {@link SkipProviders}
     */
    String platform();

    /**
     * @return this provider's built-in API base URL, used when the
     *         settings carry none, or {@code null} when the provider has
     *         no default (callers must then supply one)
     */
    default String defaultApiUrl() {
        return null;
    }

    /**
     * Resolves the normalized API base URL this provider will actually
     * use for the given settings: the user-supplied one when set,
     * otherwise {@link #defaultApiUrl()}; trimmed and guaranteed to end
     * with {@code /api/} via
     * {@link Utils#normalizeSegmentApiUrl(String, String)}. Intended for
     * settings screens and diagnostics that display the active endpoint.
     *
     * @return the effective API base URL, or {@code null} when neither
     *         the settings nor the provider supply one
     */
    default String effectiveApiUrl(final SegmentApiSettings settings) {
        return Utils.normalizeSegmentApiUrl(
                settings == null ? null : settings.apiUrl, defaultApiUrl());
    }

    /**
     * Fetches segments and reports the outcome, distinguishing no
     * segments from disabled/unsupported/failed fetches. This is the
     * preferred method for new callers.
     *
     * @param serviceId the host extractor's service ID, stamped onto the
     *                  returned segments (this library does not interpret it)
     * @param videoId   the service-native video ID
     * @param settings  API URL (provider default when null/empty or
     *                  missing the {@code /api} suffix), user ID, and
     *                  per-category include flags
     * @param fetcher   transport supplied by the host application
     */
    SegmentFetchResult fetchResult(int serviceId,
                                   String videoId,
                                   SegmentApiSettings settings,
                                   Fetcher fetcher);

    /**
     * Legacy convenience for {@link #fetchResult}: returns the segments on
     * success and an empty array on any non-success status.
     */
    default VideoSegment[] fetch(final int serviceId,
                                        final String videoId,
                                        final SegmentApiSettings settings,
                                        final Fetcher fetcher)
            throws UnsupportedEncodingException {
        return fetchResult(serviceId, videoId, settings, fetcher).segments;
    }

    /**
     * Submits a new segment. Providers without a submission endpoint keep
     * the default implementation.
     *
     * @return the response body, or {@code null} when the provider refuses
     *         the segment (for example a pending/highlight-only category)
     */
    default String submitSegment(final String videoId,
                                 final VideoSegment segment,
                                 final SegmentApiSettings settings,
                                 final Fetcher fetcher) throws IOException {
        throw new UnsupportedOperationException(
                "Provider " + platform() + " does not support segment submission");
    }

    /**
     * Votes on an existing segment. Providers without a voting endpoint
     * keep the default implementation.
     *
     * @return the response body
     */
    default String voteSegment(final String uuid,
                               final int vote,
                               final SegmentApiSettings settings,
                               final Fetcher fetcher) throws IOException {
        throw new UnsupportedOperationException(
                "Provider " + platform() + " does not support voting");
    }
}
