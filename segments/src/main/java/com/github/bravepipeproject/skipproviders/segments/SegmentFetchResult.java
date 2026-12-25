package com.github.bravepipeproject.skipproviders.segments;

import java.io.Serializable;

/**
 * Outcome of a segment fetch: either an answer from the provider (which
 * may legitimately contain zero segments) or a reason why it was not
 * answered.
 *
 * <p>Unlike the legacy array-returning
 * {@link SkipProviders#getSegments(int, String, SegmentApiSettings, Fetcher)},
 * this distinguishes "no segments for this video" ({@link Status#SUCCESS}
 * with an empty array) from "disabled by settings", "no provider for the
 * service", and "fetch failed" (with {@link #error} as the cause).</p>
 */
public final class SegmentFetchResult implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Status {
        /** The provider answered; {@link #segments} may be empty. */
        SUCCESS,
        /** Fetch skipped: settings null, no category enabled, or no API URL. */
        DISABLED,
        /** No provider is registered for the service/platform. */
        UNSUPPORTED_SERVICE,
        /** Attempted and failed (transport, parse, malformed response, interrupt). */
        FAILED
    }

    private static final VideoSegment[] EMPTY = new VideoSegment[0];

    public final Status status;
    /** The fetched segments; never null, empty unless {@link #status} is SUCCESS. */
    public final VideoSegment[] segments;
    /** Failure cause for {@link Status#FAILED}; null otherwise. */
    public final Throwable error;

    private SegmentFetchResult(final Status status,
                               final VideoSegment[] segments,
                               final Throwable error) {
        this.status = status;
        this.segments = segments;
        this.error = error;
    }

    public static SegmentFetchResult success(final VideoSegment[] segments) {
        return new SegmentFetchResult(Status.SUCCESS,
                segments == null ? EMPTY : segments, null);
    }

    public static SegmentFetchResult disabled() {
        return new SegmentFetchResult(Status.DISABLED, EMPTY, null);
    }

    public static SegmentFetchResult unsupportedService() {
        return new SegmentFetchResult(Status.UNSUPPORTED_SERVICE, EMPTY, null);
    }

    public static SegmentFetchResult failed(final Throwable error) {
        return new SegmentFetchResult(Status.FAILED, EMPTY, error);
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }

    public boolean hasSegments() {
        return segments.length > 0;
    }
}
