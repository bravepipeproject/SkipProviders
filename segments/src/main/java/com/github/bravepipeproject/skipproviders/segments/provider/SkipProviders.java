package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;
import com.github.bravepipeproject.skipproviders.segments.SegmentFetchResult;

import java.io.UnsupportedEncodingException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Registry and facade for {@link SkipProvider}s.
 *
 * <p><b>Primary consumption is by extractor service ID:</b> hosts pass the
 * integer service ID they already have (for example
 * {@code StreamInfo.getServiceId()} in BravePipe) to
 * {@link #getSegments(int, String, SegmentApiSettings, Fetcher)} and
 * never need to know which backend serves which service, let alone its
 * platform key, endpoint shape, or response format. Unknown service IDs
 * return an empty array — the equivalent of PipePipeExtractor's
 * missing-capability gate.</p>
 *
 * <p>Only the SponsorBlock server provider is registered by default, for
 * {@link #SERVICE_ID_YOUTUBE} — YouTube is service 0 in every
 * NewPipeExtractor fork, so that mapping is universal. All other
 * mappings are <em>host wiring</em>: service IDs are assigned by the
 * host's extractor fork and collide across forks (for example 5 is
 * Bilibili in PipePipeExtractor but BitChute in BravePipeExtractor), so
 * this library must not guess them. Hosts register their MuxCut/Bilibili
 * (or custom) providers once at startup with
 * {@link #registerServiceId(int, SkipProvider)} using their fork's
 * own IDs — for example BravePipe registers MuxCut under
 * {@code ServiceList.Rumble.getServiceId()}. The {@code SERVICE_ID_*}
 * constants merely document the assignments used by the forks those
 * services came from. Hosts without extractor service IDs can still use
 * the platform-key overloads.</p>
 */
public final class SkipProviders {

    public static final String PLATFORM_YOUTUBE = "youtube";
    public static final String PLATFORM_RUMBLE = "rumble";
    public static final String PLATFORM_BILIBILI = "bilibili";

    /** NewPipeExtractor/BravePipeExtractor/PipePipeExtractor all assign YouTube id 0. */
    public static final int SERVICE_ID_YOUTUBE = 0;
    /**
     * BravePipeExtractor assigns Rumble id 6. Reference value only —
     * hosts register MuxCut under their own fork's Rumble ID.
     */
    public static final int SERVICE_ID_RUMBLE = 6;
    /**
     * PipePipeExtractor assigns Bilibili id 5 — which is BitChute in
     * BravePipeExtractor, hence registration is explicit host wiring,
     * never a library default. Reference value only.
     */
    public static final int SERVICE_ID_BILIBILI = 5;

    private static final ConcurrentMap<String, SkipProvider> PROVIDERS =
            new ConcurrentHashMap<>();
    private static final ConcurrentMap<Integer, SkipProvider> PROVIDERS_BY_SERVICE_ID =
            new ConcurrentHashMap<>();

    static {
        // Only YouTube (0 in every fork) is safe to auto-register. Rumble
        // and Bilibili mappings are host wiring — see class Javadoc.
        registerServiceId(SERVICE_ID_YOUTUBE, new SponsorBlockServerProvider());
    }

    private SkipProviders() {
    }

    public static void register(final SkipProvider provider) {
        PROVIDERS.put(provider.platform(), provider);
    }

    /**
     * Registers (or replaces) the provider serving one extractor service
     * ID, and also makes it discoverable by its platform key. This is
     * the host-wiring step for every service except YouTube (the only
     * auto-registered mapping): hosts call it once at startup with their
     * fork's own service IDs.
     */
    public static void registerServiceId(final int serviceId,
                                         final SkipProvider provider) {
        PROVIDERS_BY_SERVICE_ID.put(serviceId, provider);
        register(provider);
    }

    /**
     * @return the provider registered for the platform, or {@code null}
     */
    public static SkipProvider getProvider(final String platform) {
        return platform == null ? null : PROVIDERS.get(platform);
    }

    /**
     * @return the provider registered for the extractor service ID, or
     *         {@code null}
     */
    public static SkipProvider getProvider(final int serviceId) {
        return PROVIDERS_BY_SERVICE_ID.get(serviceId);
    }

    /**
     * Resolves the API base URL the provider for the given extractor
     * service ID will actually use for the given settings
     * (user-supplied value when set, otherwise the provider's default).
     * For display in settings screens and diagnostics.
     *
     * @return the effective API base URL, the settings' own URL when no
     *         provider serves the service ID, or {@code null} when
     *         neither source supplies one
     */
    public static String effectiveApiUrl(final int serviceId,
                                         final SegmentApiSettings settings) {
        final SkipProvider provider = getProvider(serviceId);
        if (provider != null) {
            return provider.effectiveApiUrl(settings);
        }
        return settings == null ? null : settings.apiUrl;
    }

    /**
     * Platform-key variant of {@link #effectiveApiUrl(int,
     * SegmentApiSettings)} for hosts without extractor service IDs.
     */
    public static String effectiveApiUrl(final String platform,
                                         final SegmentApiSettings settings) {
        final SkipProvider provider = getProvider(platform);
        if (provider != null) {
            return provider.effectiveApiUrl(settings);
        }
        return settings == null ? null : settings.apiUrl;
    }

    /**
     * Fetches segments for one video, routed by extractor service ID,
     * reporting the outcome in a {@link SegmentFetchResult}: success
     * (possibly with zero segments), disabled settings, unsupported
     * service, or failure with a cause. This is the preferred entry point
     * for new callers; the array-returning overload below remains for
     * compatibility.
     */
    public static SegmentFetchResult getSegmentsResult(
            final int serviceId,
            final String videoId,
            final SegmentApiSettings settings,
            final Fetcher fetcher) {
        final SkipProvider provider = getProvider(serviceId);
        if (provider == null) {
            return SegmentFetchResult.unsupportedService();
        }
        return provider.fetchResult(serviceId, videoId, settings, fetcher);
    }

    /**
     * Platform-key variant of {@link #getSegmentsResult(int, String,
     * SegmentApiSettings, Fetcher)} for hosts without extractor
     * service IDs. The given {@code serviceId} is only stamped onto the
     * returned segments.
     */
    public static SegmentFetchResult getSegmentsResult(
            final String platform,
            final int serviceId,
            final String videoId,
            final SegmentApiSettings settings,
            final Fetcher fetcher) {
        final SkipProvider provider = getProvider(platform);
        if (provider == null) {
            return SegmentFetchResult.unsupportedService();
        }
        return provider.fetchResult(serviceId, videoId, settings, fetcher);
    }

    /**
     * Fetches segments for one video, routed by extractor service ID.
     * This is the intended entry point for extractor-based clients
     * (for example BravePipe passing {@code StreamInfo.getServiceId()}):
     * they never differentiate between services/backends. Prefer
     * {@link #getSegmentsResult(int, String, SegmentApiSettings,
     * Fetcher)} when the caller needs to distinguish failures from "no
     * segments".
     *
     * @return the segments, or an empty array on any non-success status
     */
    public static VideoSegment[] getSegments(final int serviceId,
                                                    final String videoId,
                                                    final SegmentApiSettings settings,
                                                    final Fetcher fetcher)
            throws UnsupportedEncodingException {
        return getSegmentsResult(serviceId, videoId, settings, fetcher).segments;
    }

    /**
     * Platform-key variant of {@link #getSegments(int, String,
     * SegmentApiSettings, Fetcher)} for hosts without extractor
     * service IDs.
     *
     * @return the segments, or an empty array on any non-success status
     */
    public static VideoSegment[] getSegments(final String platform,
                                                    final int serviceId,
                                                    final String videoId,
                                                    final SegmentApiSettings settings,
                                                    final Fetcher fetcher)
            throws UnsupportedEncodingException {
        return getSegmentsResult(platform, serviceId, videoId, settings, fetcher).segments;
    }
}
