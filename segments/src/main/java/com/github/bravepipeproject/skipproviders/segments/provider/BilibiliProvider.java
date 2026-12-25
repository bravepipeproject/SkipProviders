package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;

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
 *       {@link Fetcher} does not override the header overloads (the
 *       default methods on the interface throw) will not work against
 *       bsbsb.top.</li>
 * </ul>
 *
 * <p><b>Availability:</b> as of 2026‑12‑21 bsbsb.top answers segment API
 * requests with a redirect to a “Service unavailable” notice, which is
 * why PipePipeExtractor dropped Bilibili support. The default base URL
 * stays overridable via {@link SegmentApiSettings#apiUrl} so a
 * successor instance can be pointed at without code changes.</p>
 */
public final class BilibiliProvider extends SponsorBlockProtocolProvider {

    public static final String DEFAULT_API_URL = "https://bsbsb.top/api/";
    public static final int DEFAULT_TIMEOUT_SECONDS = 3;
    public static final String ORIGIN_HEADER_VALUE = "SkipProviders";

    private static final Map<String, String> HEADERS =
            Collections.singletonMap("Origin", ORIGIN_HEADER_VALUE);

    public BilibiliProvider() {
        super(SkipProviders.PLATFORM_BILIBILI, DEFAULT_API_URL,
                DEFAULT_TIMEOUT_SECONDS, false, HEADERS);
    }
}
