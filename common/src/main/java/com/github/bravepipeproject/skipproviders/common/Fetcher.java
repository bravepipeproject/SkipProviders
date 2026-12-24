package com.github.bravepipeproject.skipproviders.common;

import java.io.IOException;
import java.util.Map;

/**
 * Transport abstraction for {@link SponsorBlockProtocolClient}.
 *
 * <p>The host application implements this with whatever HTTP stack it already
 * has (for example BravePipe's {@code DownloaderImpl} via
 * {@code BraveTimeoutInterceptor}, which also provides the short custom
 * timeout for SponsorBlock requests, including on KitKat / OkHttp 3.x).
 * Keeping transport out of this library is what allows it to stay a pure
 * Java library with no Android or HTTP-client dependencies.</p>
 */
public interface Fetcher {

    /**
     * @param url the full request URL
     * @return the response body
     * @throws IOException on any transport failure
     */
    String get(String url) throws IOException;

    /**
     * Posts an empty body to the given URL. SponsorBlock's submit/vote
     * endpoints take all parameters as query arguments.
     *
     * @param url the full request URL
     * @return the response body
     * @throws IOException on any transport failure
     */
    String post(String url) throws IOException;

    /**
     * GET with additional headers, for providers that require them (for
     * example bsbsb.top requires an {@code Origin} header). The default
     * implementation throws {@link UnsupportedOperationException}: silently
     * dropping headers would make header-requiring providers fail with
     * confusing server errors. Hosts serving such providers must override
     * this method to actually send them. {@code headers} may be null, in
     * which case implementations should behave like {@link #get(String)}.
     *
     * @param url     the full request URL
     * @param headers additional request headers, or {@code null}
     * @return the response body
     * @throws IOException on any transport failure
     */
    default String get(final String url, final Map<String, String> headers)
            throws IOException {
        throw new UnsupportedOperationException(
                "Fetcher does not support custom headers; override get(String, Map)");
    }

    /**
     * POST with additional headers; see {@link #get(String, Map)}.
     *
     * @param url     the full request URL
     * @param headers additional request headers, or {@code null}
     * @return the response body
     * @throws IOException on any transport failure
     */
    default String post(final String url, final Map<String, String> headers)
            throws IOException {
        throw new UnsupportedOperationException(
                "Fetcher does not support custom headers; override post(String, Map)");
    }
}
