package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SponsorBlockProtocolClient;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;
import com.github.bravepipeproject.skipproviders.segments.SegmentFetchResult;
import com.github.bravepipeproject.skipproviders.segments.internal.Utils;

import java.io.IOException;

/**
 * The SponsorBlock server (sponsor.ajay.app) provider, delegating to
 * {@link SponsorBlockProtocolClient} so that class stays a faithful copy
 * of PipePipeExtractor's helper for future syncs.
 */
public final class SponsorBlockServerProvider implements SkipProvider {

    public static final String DEFAULT_API_URL = "https://sponsor.ajay.app/api/";
    public static final int DEFAULT_TIMEOUT_SECONDS = 3;

    @Override
    public String platform() {
        return SkipProviders.PLATFORM_YOUTUBE;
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
        return Utils.fetchViaHelper(serviceId, videoId, settings, fetcher,
                DEFAULT_API_URL, true, null, DEFAULT_TIMEOUT_SECONDS);
    }

    @Override
    public String submitSegment(final String videoId,
                                final VideoSegment segment,
                                final SegmentApiSettings settings,
                                final Fetcher fetcher) throws IOException {
        final SegmentApiSettings effective =
                Utils.withNormalizedApiUrl(settings, DEFAULT_API_URL);
        return SponsorBlockProtocolClient.submitVideoSegment(
                videoId, segment, effective.apiUrl, effective.userId, fetcher,
                true, null, timeoutSeconds());
    }

    @Override
    public String voteSegment(final String uuid,
                              final int vote,
                              final SegmentApiSettings settings,
                              final Fetcher fetcher) throws IOException {
        final SegmentApiSettings effective =
                Utils.withNormalizedApiUrl(settings, DEFAULT_API_URL);
        return SponsorBlockProtocolClient.submitVideoSegmentVote(
                uuid, effective.apiUrl, vote, effective.userId, fetcher,
                null, timeoutSeconds());
    }
}
