package com.github.bravepipeproject.skipproviders.common.internal;

import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SegmentCategory;

/**
 * Base-URL resolution shared by the segments and ratings modules.
 *
 * <p>Not public API: this package exists only so the modules can
 * share it on Java 8; members may change without notice.</p>
 */
public final class BaseUrls {

    private BaseUrls() {
    }

    /**
     * @return whether the category is enabled in the settings (the
     *         client-side equivalent of the category list
     *         {@link SponsorBlockProtocolClient} sends to the SponsorBlock
     *         server, for providers that cannot filter server-side)
     */
    static boolean isEnabled(final SegmentCategory category,
                             final SegmentApiSettings settings) {
        if (category == null || settings == null) {
            return false;
        }
        switch (category) {
            case SPONSOR:
                return settings.includeSponsorCategory;
            case INTRO:
                return settings.includeIntroCategory;
            case OUTRO:
                return settings.includeOutroCategory;
            case INTERACTION:
                return settings.includeInteractionCategory;
            case HIGHLIGHT:
                return settings.includeHighlightCategory;
            case SELF_PROMO:
                return settings.includeSelfPromoCategory;
            case NON_MUSIC:
                return settings.includeMusicCategory;
            case PREVIEW:
                return settings.includePreviewCategory;
            case FILLER:
                return settings.includeFillerCategory;
            case HOOK:
                return settings.includeHookCategory;
            default:
                return false;
        }
    }

    public static String normalizeBaseUrl(final String apiUrl, final String defaultApiUrl) {
        final String base = apiUrl == null || apiUrl.isEmpty() ? defaultApiUrl : apiUrl;
        return base.endsWith("/") ? base : base + "/";
    }

    private static String stripTrailingSlashes(final String value) {
        if (value == null) {
            return null;
        }
        String base = value.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base.isEmpty() ? null : base + "/";
    }
}
