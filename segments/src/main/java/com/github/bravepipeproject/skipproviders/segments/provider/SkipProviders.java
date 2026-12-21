package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;

import java.io.UnsupportedEncodingException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Registry and facade for {@link SkipProvider}s.
 *
 * <p>By default the SponsorBlock server ({@link #PLATFORM_YOUTUBE}),
 * MuxCut ({@link #PLATFORM_RUMBLE}), and Bilibili SponsorBlock/bsbsb.top
 * ({@link #PLATFORM_BILIBILI}, currently unavailable upstream) providers
 * are registered. Host
 * applications fetch through {@link #getSegments(String, int, String,
 * SegmentApiSettings, Fetcher)} and never see transport or format
 * differences between backends; they can register additional or
 * replacement providers with {@link #register(SkipProvider)}.</p>
 *
 * <p>The platform key is a plain string owned by the host application
 * (its extractor's service names), not an extractor service ID — the
 * integer {@code serviceId} is only stamped onto returned segments for
 * the host's own bookkeeping, mirroring PipePipeExtractor.</p>
 */
public final class SkipProviders {

    public static final String PLATFORM_YOUTUBE = "youtube";
    public static final String PLATFORM_RUMBLE = "rumble";
    public static final String PLATFORM_BILIBILI = "bilibili";

    private static final ConcurrentMap<String, SkipProvider> PROVIDERS =
            new ConcurrentHashMap<>();

    static {
        register(new SponsorBlockServerProvider());
        register(new MuxCutProvider());
        register(new BilibiliProvider());
    }

    private SkipProviders() {
    }

    public static void register(final SkipProvider provider) {
        PROVIDERS.put(provider.platform(), provider);
    }

    /**
     * @return the provider registered for the platform, or {@code null}
     */
    public static SkipProvider getProvider(final String platform) {
        return platform == null ? null : PROVIDERS.get(platform);
    }

    /**
     * Fetches segments for one video through the provider registered for
     * the platform.
     *
     * @return the segments, or an empty array when no provider is
     *         registered for the platform (the equivalent of
     *         PipePipeExtractor's missing-capability gate)
     */
    public static VideoSegment[] getSegments(final String platform,
                                                    final int serviceId,
                                                    final String videoId,
                                                    final SegmentApiSettings settings,
                                                    final Fetcher fetcher)
            throws UnsupportedEncodingException {
        final SkipProvider provider = getProvider(platform);
        if (provider == null) {
            return new VideoSegment[0];
        }
        return provider.fetch(serviceId, videoId, settings, fetcher);
    }
}
