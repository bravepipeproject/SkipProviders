package com.github.bravepipeproject.skipproviders.segments.internal;

import com.github.bravepipeproject.skipproviders.common.internal.BaseUrls;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * URL encoding and hashing helpers for {@link SponsorBlockProtocolClient}.
 *
 * <p>Copied from PipePipeExtractor's
 * {@code org.schabi.newpipe.extractor.utils.Utils} so the helper's call
 * sites keep upstream's exact form ({@code Utils.encodeUrlUtf8(...)},
 * {@code Utils.toSha256(...)}); only the import differs. Package-private:
 * not part of the public API.</p>
 */
public final class Utils {

    private Utils() {
    }

    public static String BaseUrls.normalizeBaseUrl(final String apiUrl, final String defaultApiUrl) {
        final String base = apiUrl == null || apiUrl.isEmpty() ? defaultApiUrl : apiUrl;
        return base.endsWith("/") ? base : base + "/";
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
