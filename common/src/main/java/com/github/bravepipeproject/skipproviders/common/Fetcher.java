package com.github.bravepipeproject.skipproviders.common;

import java.io.IOException;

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
}
