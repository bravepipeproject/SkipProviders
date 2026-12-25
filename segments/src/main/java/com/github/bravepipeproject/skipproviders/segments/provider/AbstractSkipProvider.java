package com.github.bravepipeproject.skipproviders.segments.provider;

import java.util.Objects;

/**
 * Shared metadata implementation for providers: platform identity,
 * default API URL and per-request timeout hint.
 */
abstract class AbstractSkipProvider implements SkipProvider {

    private final String platform;
    private final String defaultApiUrl;
    private final int timeoutSeconds;

    AbstractSkipProvider(final String platform, final String defaultApiUrl,
                            final int timeoutSeconds) {
        this.platform = Objects.requireNonNull(platform);
        this.defaultApiUrl = Objects.requireNonNull(defaultApiUrl);
        if (timeoutSeconds <= 0) {
            throw new IllegalArgumentException("timeoutSeconds must be > 0");
        }
        this.timeoutSeconds = timeoutSeconds;
    }

    @Override
    public final String platform() {
        return platform;
    }

    @Override
    public final String defaultApiUrl() {
        return defaultApiUrl;
    }

    @Override
    public final int timeoutSeconds() {
        return timeoutSeconds;
    }
}
