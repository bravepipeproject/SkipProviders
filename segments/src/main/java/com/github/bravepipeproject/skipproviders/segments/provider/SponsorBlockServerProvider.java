package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.segments.SponsorBlockProtocolClient;

/**
 * The SponsorBlock server (sponsor.ajay.app) provider, delegating to
 * {@link SponsorBlockProtocolClient} so that class stays a faithful copy
 * of PipePipeExtractor's helper for future syncs.
 */
public final class SponsorBlockServerProvider extends SponsorBlockProtocolProvider {

    public static final String DEFAULT_API_URL = "https://sponsor.ajay.app/api/";
    public static final int DEFAULT_TIMEOUT_SECONDS = 3;

    public SponsorBlockServerProvider() {
        super(SkipProviders.PLATFORM_YOUTUBE, DEFAULT_API_URL,
                DEFAULT_TIMEOUT_SECONDS, true, null);
    }
}
