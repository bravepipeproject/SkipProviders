package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SponsorBlockProtocolClient;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.util.Collections;
import java.util.Map;

/**
 * Bilibili SponsorBlock provider (bsbsb.top).
 *
 * <p>bsbsb.top speaks the SponsorBlock wire protocol (hash-prefixed
 * {@code skipSegments} lookup, same JSON response), which is how
 * PipePipeExtractor supported Bilibili until 2026‑12‑05, but with two
 * differences from sponsor.ajay.app, both reintroduced here from
 * PipePipeExtractor at {@code cf0574bf04^}:</p>
 * <ul>
 *   <li>It rejects unknown query parameters, so the
 *       {@code userAgent} parameter sponsor.ajay.app expects must be
 *       omitted (fetch and submit).</li>
 *   <li>It requires an {@code Origin} header (PipePipe sent
 *       {@code Origin: PipePipe}; this provider sends
 *       {@code Origin: SkipProviders}). Hosts whose
 *       {@link Fetcher} ignores headers (the default methods on the
 *       interface) will not work against bsbsb.top.</li>
 * </ul>
 *
 * <p><b>Availability:</b> as of 2026‑12‑21 bsbsb.top answers segment API
 * requests with a redirect to a “Service unavailable” notice, which is
 * why PipePipeExtractor dropped Bilibili support. The default base URL
 * stays overridable via {@link SegmentApiSettings#apiUrl} so a
 * successor instance can be pointed at without code changes.</p>
 */
public final class BilibiliProvider implements SkipProvider {

    public static final String DEFAULT_API_URL = "https://bsbsb.top/api/";
    public static final String ORIGIN_HEADER_VALUE = "SkipProviders";

    private static final Map<String, String> HEADERS =
            Collections.singletonMap("Origin", ORIGIN_HEADER_VALUE);

    @Override
    public String platform() {
        return SkipProviders.PLATFORM_BILIBILI;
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
                serviceId, videoId, withDefaultApiUrl(settings), fetcher, false, HEADERS);
    }

    @Override
    public String submitSegment(final String videoId,
                                final VideoSegment segment,
                                final SegmentApiSettings settings,
                                final Fetcher fetcher) throws IOException {
        final SegmentApiSettings effective = withDefaultApiUrl(settings);
        return SponsorBlockProtocolClient.submitVideoSegment(
                videoId, segment, effective.apiUrl, effective.userId, fetcher, false, HEADERS);
    }

    @Override
    public String voteSegment(final String uuid,
                              final int vote,
                              final SegmentApiSettings settings,
                              final Fetcher fetcher) throws IOException {
        final SegmentApiSettings effective = withDefaultApiUrl(settings);
        return SponsorBlockProtocolClient.submitVideoSegmentVote(
                uuid, effective.apiUrl, vote, effective.userId, fetcher, HEADERS);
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
