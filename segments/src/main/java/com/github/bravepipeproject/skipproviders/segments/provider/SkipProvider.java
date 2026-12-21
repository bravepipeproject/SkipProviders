package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;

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
     * Resolves the API base URL this provider will actually use for the
     * given settings: the user-supplied one when set, otherwise
     * {@link #defaultApiUrl()}. Intended for settings screens and
     * diagnostics that display the active endpoint; fetching applies the
     * same rule internally.
     *
     * @return the effective API base URL, or {@code null} when neither
     *         the settings nor the provider supply one
     */
    default String effectiveApiUrl(final SegmentApiSettings settings) {
        if (settings != null && settings.apiUrl != null && !settings.apiUrl.isEmpty()) {
            return settings.apiUrl;
        }
        return defaultApiUrl();
    }

    /**
     * Fetches the segments for one video from this provider.
     *
     * @param serviceId the host extractor's service ID, stamped onto the
     *                  returned segments (this library does not interpret it)
     * @param videoId   the service-native video ID
     * @param settings  API URL (provider default when null/empty), user ID,
     *                  and per-category include flags
     * @param fetcher   transport supplied by the host application
     * @return the segments, or an empty array when none are available, the
     *         provider is unreachable, or the response cannot be parsed
     */
    VideoSegment[] fetch(int serviceId,
                                String videoId,
                                SegmentApiSettings settings,
                                Fetcher fetcher) throws UnsupportedEncodingException;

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
