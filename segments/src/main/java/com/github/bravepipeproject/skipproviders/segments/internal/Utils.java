package com.github.bravepipeproject.skipproviders.segments.internal;

import com.github.bravepipeproject.skipproviders.common.internal.BaseUrls;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentFetchResult;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SegmentCategory;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Internal helpers shared by the providers and
 * {@link com.github.bravepipeproject.skipproviders.segments.SponsorBlockProtocolClient}.
 *
 * <p>Not public API: this package exists only because Java has no
 * package-private access across subpackages. Members are public
 * solely so the segments helper/provider/cache packages and the
 * ratings module can share them;
 * they may change or disappear without notice in any release.</p>
 *
 * <p>{@link #encodeUrlUtf8(String)} and {@link #toSha256(String)} are
 * copied from PipePipeExtractor's {@code extractor.utils.Utils} so the
 * helper's call sites keep upstream's exact form; only the import differs.
 * The base-URL and category-flag helpers are local additions: they
 * centralise settings handling the provider layer needs, so an upstream
 * field addition to {@link SegmentApiSettings} is mirrored in one
 * list here instead of a copy in every provider.
 */
public final class Utils {

    private Utils() {
    }


    /**
     * Resolves and normalizes a SponsorBlock-protocol API base URL: the
     * same clean-up as {@link #BaseUrls.normalizeBaseUrl(String, String)}, and the
     * path is ensured to end with {@code /api/} (the apiUrl convention
     * every segment provider uses, and what a user typing just the host
     * name meant).
     *
     * @return the normalized base URL, or {@code null} when neither input
     *         has a usable value
     */
    public static String normalizeSegmentApiUrl(final String apiUrl, final String defaultApiUrl) {
        final String base = BaseUrls.normalizeBaseUrl(apiUrl, defaultApiUrl);
        if (base == null) {
            return null;
        }
        final String withoutSlash = base.substring(0, base.length() - 1);
        if (withoutSlash.endsWith("/api")) {
            return base;
        }
        return withoutSlash + "/api/";
    }

    /**
     * @return {@code settings} unchanged when it is null or its
     *         {@code apiUrl} already equals the normalized resolution;
     *         otherwise a copy with {@code apiUrl} set to
     *         {@link #normalizeSegmentApiUrl(String, String)}. All other
     *         fields are copied, so callers keep their own settings
     *         object untouched.
     */
    public static SegmentApiSettings withNormalizedApiUrl(
            final SegmentApiSettings settings, final String defaultApiUrl) {
        if (settings == null) {
            return null;
        }
        final String normalized =
                normalizeSegmentApiUrl(settings.apiUrl, defaultApiUrl);
        if (normalized == null || normalized.equals(settings.apiUrl)) {
            return settings;
        }
        final SegmentApiSettings copy = new SegmentApiSettings();
        copy.apiUrl = normalized;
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

    /**
     * @return whether the category is enabled in the settings (the
     *         client-side equivalent of the category list
     *         {@link com.github.bravepipeproject.skipproviders.segments.SponsorBlockProtocolClient} sends to the SponsorBlock
     *         server, for providers that cannot filter server-side)
     */
    public static boolean isEnabled(final SegmentCategory category,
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

    /**
     * @return whether any selectable category is enabled in the settings
     */
    public static boolean hasEnabledCategory(final SegmentApiSettings settings) {
        if (settings == null) {
            return false;
        }
        for (final SegmentCategory category : SegmentCategory.values()) {
            if (isEnabled(category, settings)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Shared fetch-input validation for providers: returns
     * {@link SegmentFetchResult#disabled()} when the settings are missing
     * or select no category, {@link SegmentFetchResult#failed} when the
     * video ID or fetcher is null, or {@code null} when valid.
     */
    public static SegmentFetchResult validateFetchInputs(final SegmentApiSettings settings,
                                                  final String videoId,
                                                  final Fetcher fetcher) {
        if (settings == null || !hasEnabledCategory(settings)) {
            return SegmentFetchResult.disabled();
        }
        if (videoId == null || fetcher == null) {
            return SegmentFetchResult.failed(new IllegalArgumentException(
                    "videoId and fetcher are required"));
        }
        return null;
    }

    /**
     * @return whether parsed segment bounds are usable: finite, non-negative,
     *         and not inverted (highlight segments legitimately have
     *         start == end in the API).
     */
    public static boolean isValidSegmentRange(final double startTime, final double endTime) {
        return Double.isFinite(startTime) && Double.isFinite(endTime)
                && startTime >= 0 && endTime >= startTime;
    }

    public static String encodeUrlUtf8(final String string) throws UnsupportedEncodingException {
        return URLEncoder.encode(string, StandardCharsets.UTF_8.name());
    }

    public static String toSha256(final String videoId) throws NoSuchAlgorithmException {
        final MessageDigest digest = MessageDigest.getInstance("SHA-256");
        final byte[] bytes = digest.digest(videoId.getBytes(StandardCharsets.UTF_8));
        final StringBuilder sb = new StringBuilder();
        for (final byte b : bytes) {
            final String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                sb.append('0');
            }
            sb.append(hex);
        }
        return sb.toString();
    }
}
