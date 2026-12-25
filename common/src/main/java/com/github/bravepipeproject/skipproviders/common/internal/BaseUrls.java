package com.github.bravepipeproject.skipproviders.common.internal;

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
     * Resolves and normalizes a plain base URL (used by the
     * ReturnYouTubeDislike client, whose API has no {@code /api} suffix):
     * trims whitespace, falls back to {@code defaultApiUrl} when the
     * supplied value is absent/blank, strips trailing slashes and appends
     * exactly one {@code /}.
     *
     * @return the normalized base URL, or {@code null} when neither input
     *         has a usable value
     */
    public static String normalizeBaseUrl(final String apiUrl, final String defaultApiUrl) {
        final String supplied = apiUrl == null ? "" : apiUrl.trim();
        final String base = supplied.isEmpty() ? defaultApiUrl : supplied;
        return stripTrailingSlashes(base);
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
