package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SponsorBlockProtocolClient;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;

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
                serviceId, videoId, withDefaultApiUrl(settings), fetcher);
    }

    @Override
    public String submitSegment(final String videoId,
                                final VideoSegment segment,
                                final SegmentApiSettings settings,
                                final Fetcher fetcher) throws IOException {
        final SegmentApiSettings effective = withDefaultApiUrl(settings);
        return SponsorBlockProtocolClient.submitVideoSegment(
                videoId, segment, effective.apiUrl, effective.userId, fetcher);
    }

    @Override
    public String voteSegment(final String uuid,
                              final int vote,
                              final SegmentApiSettings settings,
                              final Fetcher fetcher) throws IOException {
        final SegmentApiSettings effective = withDefaultApiUrl(settings);
        return SponsorBlockProtocolClient.submitVideoSegmentVote(
                uuid, effective.apiUrl, vote, effective.userId, fetcher);
    }

    private static SegmentApiSettings withDefaultApiUrl(
            final SegmentApiSettings settings) {
        if (settings == null
                || settings.apiUrl != null && !settings.apiUrl.isEmpty()) {
            return settings;
        }
        final SegmentApiSettings copy = new SegmentApiSettings();
        copy.apiUrl = DEFAULT_API_URL;
        copy.userId = settings.userId;
        copy.includeSponsorCategory = settings.includeSponsorCategory;
        copy.includeIntroCategory = settings.includeIntroCategory;
        copy.includeOutroCategory = settings.includeOutroCategory;
        copy.includeInteractionCategory = settings.includeInteractionCategory;
        copy.includeHighlightCategory = settings.includeHighlightCategory;
        copy.includeSelfPromoCategory = settings.includeSelfPromoCategory;
        copy.includeMusicCategory = settings.includeMusicCategory;
        copy.includePreviewCategory = settings.includePreviewCategory;
        copy.includeFillerCategory = settings.includeFillerCategory;
        copy.includeHookCategory = settings.includeHookCategory;
        return copy;
    }
}
