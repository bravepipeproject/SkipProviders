package com.github.bravepipeproject.skipproviders.segments.cache;

/**
 * TTL policy applied by the library when it writes to a host-provided
 * {@link SegmentCache}.
 *
 * <p>Successful non-empty results are cached longer than successful
 * empty results (negative caching): "no segments for this video" can
 * change once a community segment is added, while discovered segments
 * are stable enough to keep for hours. A TTL of {@code 0} disables
 * caching of that class of result. Failed, disabled and unsupported
 * fetches are never cached.</p>
 */
public final class CachePolicy {

    private static final long MILLIS_PER_SECOND = 1_000L;
    private static final long SECONDS_PER_MINUTE = 60L;
    private static final long SECONDS_PER_HOUR = 60L * SECONDS_PER_MINUTE;

    /** Default positive TTL: 6 hours. */
    public static final long DEFAULT_POSITIVE_TTL_MILLIS =
            6L * SECONDS_PER_HOUR * MILLIS_PER_SECOND;

    /** Default empty-result (negative) TTL: 15 minutes. */
    public static final long DEFAULT_EMPTY_TTL_MILLIS =
            15L * SECONDS_PER_MINUTE * MILLIS_PER_SECOND;

    /** Default policy: 6 h for segment-bearing results, 15 min for empty ones. */
    public static final CachePolicy DEFAULT =
            new CachePolicy(DEFAULT_POSITIVE_TTL_MILLIS, DEFAULT_EMPTY_TTL_MILLIS);

    public final long positiveTtlMillis;
    public final long emptyTtlMillis;

    public CachePolicy(final long positiveTtlMillis, final long emptyTtlMillis) {
        if (positiveTtlMillis < 0L) {
            throw new IllegalArgumentException("positiveTtlMillis must be >= 0");
        }
        if (emptyTtlMillis < 0L) {
            throw new IllegalArgumentException("emptyTtlMillis must be >= 0");
        }
        this.positiveTtlMillis = positiveTtlMillis;
        this.emptyTtlMillis = emptyTtlMillis;
    }
}
