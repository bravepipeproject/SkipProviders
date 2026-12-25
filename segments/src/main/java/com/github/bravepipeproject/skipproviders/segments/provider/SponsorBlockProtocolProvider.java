package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentFetchResult;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SponsorBlockProtocolClient;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;
import com.github.bravepipeproject.skipproviders.segments.internal.Utils;

import java.io.IOException;
import java.util.Map;

/**
 * Shared plumbing for providers speaking the SponsorBlock wire protocol
 * (sponsor.ajay.app and bsbsb.top), delegating to
 * {@link SponsorBlockProtocolClient}.
 */
abstract class SponsorBlockProtocolProvider extends AbstractSkipProvider {

    private final boolean includeUserAgentParam;
    private final Map<String, String> headers;

    SponsorBlockProtocolProvider(final String platform, final String defaultApiUrl,
                                 final int timeoutSeconds,
                                 final boolean includeUserAgentParam,
                                 final Map<String, String> headers) {
        super(platform, defaultApiUrl, timeoutSeconds);
        this.includeUserAgentParam = includeUserAgentParam;
        this.headers = headers;
    }

    @Override
    public final SegmentFetchResult fetchResult(final int serviceId,
                                                final String videoId,
                                                final SegmentApiSettings settings,
                                                final Fetcher fetcher) {
        final SegmentFetchResult invalid = Utils.validateFetchInputs(
                settings, videoId, fetcher);
        if (invalid != null) {
            return invalid;
        }
        final SegmentApiSettings effective =
                Utils.withNormalizedApiUrl(settings, defaultApiUrl());
        if (effective.apiUrl == null) {
            return SegmentFetchResult.disabled();
        }
        try {
            return SegmentFetchResult.success(SponsorBlockProtocolClient
                    .getSegmentsOrThrow(serviceId, videoId, effective, fetcher,
                            includeUserAgentParam, headers, timeoutSeconds()));
        } catch (final Exception e) {
            return SegmentFetchResult.failed(e);
        }
    }

    @Override
    public final String submitSegment(final String videoId,
                                      final VideoSegment segment,
                                      final SegmentApiSettings settings,
                                      final Fetcher fetcher) throws IOException {
        final SegmentApiSettings effective =
                Utils.withNormalizedApiUrl(settings, defaultApiUrl());
        return SponsorBlockProtocolClient.submitVideoSegment(
                videoId, segment, effective.apiUrl, effective.userId, fetcher,
                includeUserAgentParam, headers, timeoutSeconds());
    }

    @Override
    public final String voteSegment(final String uuid,
                                    final int vote,
                                    final SegmentApiSettings settings,
                                    final Fetcher fetcher) throws IOException {
        final SegmentApiSettings effective =
                Utils.withNormalizedApiUrl(settings, defaultApiUrl());
        return SponsorBlockProtocolClient.submitVideoSegmentVote(
                uuid, effective.apiUrl, vote, effective.userId, fetcher,
                headers, timeoutSeconds());
    }
}
