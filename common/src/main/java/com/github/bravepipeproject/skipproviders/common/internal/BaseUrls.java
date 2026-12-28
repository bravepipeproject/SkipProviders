package com.github.bravepipeproject.skipproviders.common.internal;

import java.net.URI;
import java.net.URISyntaxException;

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
     * <p>{@code apiUrl} is trusted configuration supplied by the host/user;
     * only absolute {@code http}/{@code https} URLs with a host and without
     * userinfo, query or fragment are accepted, so a malformed value can
     * never turn into a request to an unintended path. Hosts that require
     * HTTPS must enforce that in their settings UI/transport.</p>
     *
     * @return the normalized base URL, or {@code null} when neither input
     *         has a usable value or the chosen value is not a valid base URL
     */
    public static String normalizeBaseUrl(final String apiUrl, final String defaultApiUrl) {
        final String supplied = apiUrl == null ? "" : apiUrl.trim();
        final String base = supplied.isEmpty() ? defaultApiUrl : supplied;
        final String normalized = stripTrailingSlashes(base);
        return isValidBaseUrl(normalized) ? normalized : null;
    }

    private static boolean isValidBaseUrl(final String value) {
        if (value == null) {
            return false;
        }
        try {
            final URI uri = new URI(value);
            final String scheme = uri.getScheme();
            return scheme != null
                    && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    && uri.getHost() != null && !uri.getHost().isEmpty()
                    && uri.getRawUserInfo() == null
                    && uri.getRawQuery() == null
                    && uri.getRawFragment() == null;
        } catch (final URISyntaxException e) {
            return false;
        }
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
