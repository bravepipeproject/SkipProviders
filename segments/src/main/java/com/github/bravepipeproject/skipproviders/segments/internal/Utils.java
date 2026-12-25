package com.github.bravepipeproject.skipproviders.segments.internal;

import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Package-private helpers shared by the providers and
 * {@link SponsorBlockProtocolClient}.
 *
 * <p>{@link #encodeUrlUtf8(String)} and {@link #toSha256(String)} are
 * copied from PipePipeExtractor's {@code extractor.utils.Utils} so the
 * helper's call sites keep upstream's exact form; only the import differs.
 * The base-URL/default and category-flag helpers are local additions: they
 * centralise settings handling the provider layer needs, so an upstream
 * field addition to {@link SegmentApiSettings} is mirrored in one
 * list here instead of a copy in every provider. Not part of the public
 * API.</p>
 */
public final class Utils {

    private Utils() {
    }

    /**
     * @return {@code settings} unchanged when it already carries a
     *         non-empty {@code apiUrl} (or is null); otherwise a copy with
     *         {@code apiUrl} set to {@code defaultApiUrl}. All other
     *         fields are copied, so callers keep their own settings
     *         object untouched.
     */
    public static SegmentApiSettings withDefaultApiUrl(
            final SegmentApiSettings settings, final String defaultApiUrl) {
        if (settings == null
                || settings.apiUrl != null && !settings.apiUrl.isEmpty()) {
            return settings;
        }
        final SegmentApiSettings copy = new SegmentApiSettings();
        copy.apiUrl = defaultApiUrl;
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
