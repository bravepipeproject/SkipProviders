package com.github.bravepipeproject.skipproviders.segments.provider;

import com.github.bravepipeproject.skipproviders.common.Fetcher;

/**
 * Retry settings for a provider fetch.
 *
 * <p>A policy bounds how many times a request may be attempted and how
 * long to pause between failed attempts. Failures are transport errors
 * ({@link java.io.IOException}) and response parse errors
 * ({@code JsonParserException}); both are treated as transient because
 * cold-starting backends commonly answer with 5xx or an HTML wake page
 * before serving data.</p>
 *
 * <p>{@code maxTotalMillis} is an overall wall-clock budget across
 * attempts and pauses (0 = no budget). It bounds retry waiting only; a
 * single in-flight request's timeout belongs to the host's
 * {@link Fetcher} implementation and cannot be interrupted by this
 * library. When the next pause would exceed the remaining budget, no
 * further attempt is made and the last failure is reported.</p>
 */
public final class RetryPolicy {

    /** Single attempt, no pause: use for providers/requests with no retry. */
    public static final RetryPolicy NONE = new RetryPolicy(1, 0L, 0L);

    /** Maximum number of attempts, including the first one. */
    public final int maxAttempts;

    /** Pause between failed attempts, in milliseconds (0 = no pause). */
    public final long delayMillis;

    /**
     * Overall wall-clock budget for attempts and pauses in milliseconds
     * (0 = unlimited). See the class Javadoc.
     */
    public final long maxTotalMillis;

    public RetryPolicy(final int maxAttempts, final long delayMillis,
                       final long maxTotalMillis) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be >= 1");
        }
        if (delayMillis < 0L) {
            throw new IllegalArgumentException("delayMillis must be >= 0");
        }
        if (maxTotalMillis < 0L) {
            throw new IllegalArgumentException("maxTotalMillis must be >= 0");
        }
        this.maxAttempts = maxAttempts;
        this.delayMillis = delayMillis;
        this.maxTotalMillis = maxTotalMillis;
    }

    /**
     * @return a policy with fixed pause and no overall time budget
     */
    public static RetryPolicy fixedDelay(final int maxAttempts,
                                         final long delayMillis) {
        return new RetryPolicy(maxAttempts, delayMillis, 0L);
    }
}
