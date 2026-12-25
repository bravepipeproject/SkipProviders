package com.github.bravepipeproject.skipproviders.segments.provider;

import com.grack.nanojson.JsonParserException;

import java.io.IOException;
import java.io.InterruptedIOException;

/**
 * Executes one provider request under a {@link RetryPolicy}. Shared by
 * providers so retry/timeout behaviour is defined once; the
 * {@link Sleeper} and {@link Clock} seams exist so tests can drive it
 * without real delays.
 */
final class Retry {

    interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    interface Clock {
        long nanoTime();
    }

    interface Call<T> {
        T call() throws IOException, JsonParserException;
    }

    private Retry() {
    }

    /**
     * Runs {@code call} up to {@code policy.maxAttempts} times, retrying
     * {@link IOException} and {@link JsonParserException} with
     * {@code policy.delayMillis} pauses until success, attempts are
     * exhausted, the overall budget is used up, or the thread is
     * interrupted. The final failure is rethrown.
     */
    static <T> T run(final RetryPolicy policy,
                     final Sleeper sleeper,
                     final Clock clock,
                     final Call<T> call)
            throws IOException, JsonParserException {
        final long startNanos = clock.nanoTime();
        IOException lastIoFailure = null;
        JsonParserException lastParseFailure = null;
        for (int attempt = 1; attempt <= policy.maxAttempts; attempt++) {
            try {
                return call.call();
            } catch (final IOException e) {
                lastIoFailure = e;
                lastParseFailure = null;
            } catch (final JsonParserException e) {
                lastIoFailure = null;
                lastParseFailure = e;
            }
            if (attempt >= policy.maxAttempts) {
                break;
            }
            final long delay = policy.delayMillis;
            if (policy.maxTotalMillis > 0) {
                final long elapsedMillis = (clock.nanoTime() - startNanos) / 1_000_000L;
                final long remainingMillis = policy.maxTotalMillis - elapsedMillis;
                if (remainingMillis <= 0 || delay > remainingMillis) {
                    // Waiting the pause would exceed the budget, so do
                    // not retry beyond this point.
                    break;
                }
            }
            if (delay > 0) {
                try {
                    sleeper.sleep(delay);
                } catch (final InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    final InterruptedIOException failure =
                            new InterruptedIOException("Interrupted while retrying");
                    failure.initCause(interrupted);
                    throw failure;
                }
            }
        }
        if (lastParseFailure != null) {
            throw lastParseFailure;
        }
        throw lastIoFailure;
    }
}
