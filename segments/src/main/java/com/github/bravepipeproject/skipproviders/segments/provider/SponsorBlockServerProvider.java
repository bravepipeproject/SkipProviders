package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SponsorBlockProtocolClient;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;
import com.github.bravepipeproject.skipproviders.segments.internal.Utils;

import java.io.IOException;
import java.io.UnsupportedEncodingException;

/**
 * The SponsorBlock server (sponsor.ajay.app) provider, delegating to
 * {@link SponsorBlockProtocolClient} so that class stays a faithful copy
 * of PipePipeExtractor's helper for future syncs.
 */
public final class SponsorBlockServerProvider implements SkipProvider {

    public static final String DEFAULT_API_URL = "https://sponsor.ajay.app/api/";

    @Override
    public String platform() {
        return SkipProviders.PLATFORM_YOUTUBE;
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
        return SponsorBlockProtocolClient.getSegments(
                serviceId, videoId, Utils.withDefaultApiUrl(settings, DEFAULT_API_URL), fetcher);
    }

    @Override
    public String submitSegment(final String videoId,
                                final VideoSegment segment,
                                final SegmentApiSettings settings,
                                final Fetcher fetcher) throws IOException {
        final SegmentApiSettings effective =
                Utils.withDefaultApiUrl(settings, DEFAULT_API_URL);
        return SponsorBlockProtocolClient.submitVideoSegment(
                videoId, segment, effective.apiUrl, effective.userId, fetcher);
    }

    @Override
    public String voteSegment(final String uuid,
                              final int vote,
                              final SegmentApiSettings settings,
                              final Fetcher fetcher) throws IOException {
        final SegmentApiSettings effective =
                Utils.withDefaultApiUrl(settings, DEFAULT_API_URL);
        return SponsorBlockProtocolClient.submitVideoSegmentVote(
                uuid, effective.apiUrl, vote, effective.userId, fetcher);
    }
}
