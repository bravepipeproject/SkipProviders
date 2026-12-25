package com.github.bravepipeproject.skipproviders.segments.cache;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SegmentFetchResult;
import com.github.bravepipeproject.skipproviders.segments.provider.SkipProviders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SegmentCacheTest {

    private static final int YOUTUBE_SERVICE_ID = SkipProviders.SERVICE_ID_YOUTUBE;

    @AfterEach
    void disableCache() {
        SkipProviders.setCache(null);
    }

    private static final class Entry {
        final SegmentFetchResult result;
        final long ttlMillis;

        Entry(final SegmentFetchResult result, final long ttlMillis) {
            this.result = result;
            this.ttlMillis = ttlMillis;
        }
    }

    private static final class InMemoryCache implements SegmentCache {
        final Map<String, Entry> entries = new HashMap<>();
        final List<String> getKeys = new ArrayList<>();
        final List<String> putKeys = new ArrayList<>();

        @Override
        public synchronized SegmentFetchResult get(final String key) {
            getKeys.add(key);
            final Entry entry = entries.get(key);
            return entry == null ? null : entry.result;
        }

        @Override
        public synchronized void put(final String key, final SegmentFetchResult result,
                                     final long ttlMillis) {
            putKeys.add(key);
            entries.put(key, new Entry(result, ttlMillis));
        }

        @Override
        public synchronized void clear() {
            entries.clear();
        }
    }

    private static final class ResponseFetcher implements Fetcher {
        final String response;
        int gets;

        ResponseFetcher(final String response) {
            this.response = response;
        }

        @Override
        public String get(final String url) {
            gets++;
            return response;
        }

        @Override
        public String post(final String url) {
            return "{}";
        }
    }

    private static final class FailingFetcher implements Fetcher {
        int gets;

        @Override
        public String get(final String url) throws IOException {
            gets++;
            throw new IOException("network down");
        }

        @Override
        public String post(final String url) throws IOException {
            throw new IOException("network down");
        }
    }

    private static final class ThrowingCache implements SegmentCache {
        @Override
        public SegmentFetchResult get(final String key) {
            throw new IllegalStateException("cache unavailable");
        }

        @Override
        public void put(final String key, final SegmentFetchResult result,
                        final long ttlMillis) {
            throw new IllegalStateException("cache unavailable");
        }

        @Override
        public void clear() {
            throw new IllegalStateException("cache unavailable");
        }
    }

    private static SegmentApiSettings settings() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.includeSponsorCategory = true;
        return settings;
    }

    private static String responseFor(final String videoId) {
        return "[{\"videoID\":\"" + videoId + "\",\"segments\":["
                + "{\"UUID\":\"uuid-1\",\"segment\":[1.0,2.0],"
                + "\"category\":\"sponsor\",\"actionType\":\"skip\"}]}]";
    }

    @Test
    void nonEmptySuccessIsCachedAndReused() {
        final InMemoryCache cache = new InMemoryCache();
        SkipProviders.setCache(cache);
        final ResponseFetcher first = new ResponseFetcher(responseFor("vid1"));

        final SegmentFetchResult result = SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid1", settings(), first);

        assertTrue(result.isSuccess());
        assertEquals(1, result.segments.length);
        assertEquals(1, first.gets);
        assertEquals(1, cache.putKeys.size());
        assertEquals(CachePolicy.DEFAULT_POSITIVE_TTL_MILLIS,
                cache.entries.get(cache.putKeys.get(0)).ttlMillis);

        final FailingFetcher second = new FailingFetcher();
        final SegmentFetchResult cached = SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid1", settings(), second);

        assertTrue(cached.isSuccess());
        assertEquals(1, cached.segments.length);
        assertEquals(0, second.gets);
        assertEquals(1, cache.putKeys.size());
    }

    @Test
    void emptySuccessIsCachedWithShorterEmptyTtl() {
        final InMemoryCache cache = new InMemoryCache();
        SkipProviders.setCache(cache);
        final ResponseFetcher fetcher = new ResponseFetcher("[]");

        final SegmentFetchResult result = SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid2", settings(), fetcher);

        assertEquals(SegmentFetchResult.Status.SUCCESS, result.status);
        assertEquals(0, result.segments.length);
        assertEquals(1, cache.putKeys.size());
        assertEquals(CachePolicy.DEFAULT_EMPTY_TTL_MILLIS,
                cache.entries.get(cache.putKeys.get(0)).ttlMillis);

        final FailingFetcher second = new FailingFetcher();
        final SegmentFetchResult cached = SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid2", settings(), second);
        assertEquals(SegmentFetchResult.Status.SUCCESS, cached.status);
        assertEquals(0, cached.segments.length);
        assertEquals(0, second.gets);
    }

    @Test
    void failureIsNotCachedSoNextFetchRetries() {
        final InMemoryCache cache = new InMemoryCache();
        SkipProviders.setCache(cache);
        final FailingFetcher failing = new FailingFetcher();

        final SegmentFetchResult failed = SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid3", settings(), failing);
        assertEquals(SegmentFetchResult.Status.FAILED, failed.status);
        assertNotNull(failed.error);
        assertEquals(0, cache.putKeys.size());

        final ResponseFetcher working = new ResponseFetcher(responseFor("vid3"));
        final SegmentFetchResult success = SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid3", settings(), working);
        assertEquals(SegmentFetchResult.Status.SUCCESS, success.status);
        assertEquals(1, working.gets);
        assertEquals(1, cache.putKeys.size());
    }

    @Test
    void disabledAndUnsupportedResultsAreNotCached() {
        final InMemoryCache cache = new InMemoryCache();
        SkipProviders.setCache(cache);
        final ResponseFetcher fetcher = new ResponseFetcher(responseFor("vid4"));

        final SegmentFetchResult disabled = SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid4", new SegmentApiSettings(), fetcher);
        assertEquals(SegmentFetchResult.Status.DISABLED, disabled.status);

        final SegmentFetchResult unsupported = SkipProviders.getSegmentsResult(
                999, "vid4", settings(), fetcher);
        assertEquals(SegmentFetchResult.Status.UNSUPPORTED_SERVICE, unsupported.status);

        assertTrue(cache.putKeys.isEmpty());
        assertTrue(cache.getKeys.isEmpty());
        assertEquals(0, fetcher.gets);
    }

    @Test
    void cacheKeyChangesWithCategoriesApiUrlAndVideoId() {
        final InMemoryCache cache = new InMemoryCache();
        SkipProviders.setCache(cache);

        SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid5", settings(),
                new ResponseFetcher(responseFor("vid5")));
        final String baseKey = cache.putKeys.get(0);

        final SegmentApiSettings otherCategories = new SegmentApiSettings();
        otherCategories.includeIntroCategory = true;
        SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid5", otherCategories,
                new ResponseFetcher("[]"));
        assertFalse(baseKey.equals(cache.putKeys.get(1)));

        final SegmentApiSettings otherUrl = settings();
        otherUrl.apiUrl = "https://example.invalid/api/";
        SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid5", otherUrl,
                new ResponseFetcher("[]"));
        assertFalse(baseKey.equals(cache.putKeys.get(2)));

        SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid6", settings(),
                new ResponseFetcher("[]"));
        assertFalse(baseKey.equals(cache.putKeys.get(3)));
        assertEquals(4, cache.putKeys.size());

        // Query string is stripped before keying; the original entry is hit.
        final ResponseFetcher queryFetcher = new ResponseFetcher(responseFor("vid5"));
        final SegmentFetchResult queryResult = SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid5?t=1", settings(), queryFetcher);
        assertTrue(queryResult.isSuccess());
        assertEquals(0, queryFetcher.gets);
        assertEquals(baseKey, cache.getKeys.get(cache.getKeys.size() - 1));
        assertEquals(4, cache.putKeys.size());
    }

    @Test
    void customPolicyControlsTtlsAndZeroTtlSkipsStore() {
        final InMemoryCache cache = new InMemoryCache();
        SkipProviders.setCache(cache, new CachePolicy(1234L, 567L));

        SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid7", settings(),
                new ResponseFetcher(responseFor("vid7")));
        assertEquals(1234L, cache.entries.get(cache.putKeys.get(0)).ttlMillis);

        SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid8", settings(),
                new ResponseFetcher("[]"));
        assertEquals(567L, cache.entries.get(cache.putKeys.get(1)).ttlMillis);

        final InMemoryCache noStore = new InMemoryCache();
        SkipProviders.setCache(noStore, new CachePolicy(0L, 0L));
        final ResponseFetcher fetcher = new ResponseFetcher(responseFor("vid9"));
        SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid9", settings(), fetcher);
        SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid9", settings(), fetcher);
        assertEquals(0, noStore.putKeys.size());
        assertEquals(2, fetcher.gets);
    }

    @Test
    void cacheFailuresDoNotBreakFetching() {
        SkipProviders.setCache(new ThrowingCache());

        final SegmentFetchResult result = SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid10", settings(),
                new ResponseFetcher(responseFor("vid10")));

        assertTrue(result.isSuccess());
        assertEquals(1, result.segments.length);
        // clearCache swallows cache exceptions as well.
        SkipProviders.clearCache();
    }

    @Test
    void clearCacheForcesNextFetch() {
        final InMemoryCache cache = new InMemoryCache();
        SkipProviders.setCache(cache);
        final ResponseFetcher fetcher = new ResponseFetcher(responseFor("vid11"));

        SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid11", settings(), fetcher);
        assertEquals(1, cache.entries.size());

        SkipProviders.clearCache();
        assertTrue(cache.entries.isEmpty());

        SkipProviders.getSegmentsResult(
                YOUTUBE_SERVICE_ID, "vid11", settings(), fetcher);
        assertEquals(2, fetcher.gets);
        assertEquals(2, cache.putKeys.size());
    }

    @Test
    void concurrentRequestsForSameKeyShareOneFetch() throws Exception {
        final InMemoryCache cache = new InMemoryCache();
        SkipProviders.setCache(cache);
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final BlockingFetcher fetcher = new BlockingFetcher(entered, release,
                responseFor("vid12"));
        final ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            final Future<SegmentFetchResult> first = executor.submit(() ->
                    SkipProviders.getSegmentsResult(
                            YOUTUBE_SERVICE_ID, "vid12", settings(), fetcher));
            assertTrue(entered.await(5, TimeUnit.SECONDS));

            final Future<SegmentFetchResult> second = executor.submit(() ->
                    SkipProviders.getSegmentsResult(
                            YOUTUBE_SERVICE_ID, "vid12", settings(), fetcher));
            // Let the second caller reach the cache/coalescer and block.
            Thread.sleep(100L);
            assertEquals(1, fetcher.gets);

            release.countDown();
            final SegmentFetchResult firstResult = first.get(5, TimeUnit.SECONDS);
            final SegmentFetchResult secondResult = second.get(5, TimeUnit.SECONDS);

            assertTrue(firstResult.isSuccess());
            assertTrue(secondResult.isSuccess());
            assertEquals(1, firstResult.segments.length);
            assertEquals(1, secondResult.segments.length);
            assertEquals(1, fetcher.gets);
            assertEquals(1, cache.putKeys.size());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void interruptedWaiterFailsWithoutBlockingForever() throws Exception {
        final InMemoryCache cache = new InMemoryCache();
        SkipProviders.setCache(cache);
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final BlockingFetcher fetcher = new BlockingFetcher(entered, release,
                responseFor("vid13"));
        final ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            final Future<SegmentFetchResult> leader = executor.submit(() ->
                    SkipProviders.getSegmentsResult(
                            YOUTUBE_SERVICE_ID, "vid13", settings(), fetcher));
            assertTrue(entered.await(5, TimeUnit.SECONDS));

            final Future<SegmentFetchResult> waiter = executor.submit(() ->
                    SkipProviders.getSegmentsResult(
                            YOUTUBE_SERVICE_ID, "vid13", settings(), fetcher));
            Thread.sleep(100L);
            waiter.cancel(true);
            try {
                waiter.get(1, TimeUnit.SECONDS);
            } catch (final java.util.concurrent.CancellationException expected) {
                // expected when the waiter is interrupted while coalesced
            }
            release.countDown();
            assertTrue(leader.get(5, TimeUnit.SECONDS).isSuccess());
        } finally {
            executor.shutdownNow();
        }
    }

    private static final class BlockingFetcher implements Fetcher {
        private final CountDownLatch entered;
        private final CountDownLatch release;
        private final String response;
        volatile int gets;

        BlockingFetcher(final CountDownLatch entered, final CountDownLatch release,
                        final String response) {
            this.entered = entered;
            this.release = release;
            this.response = response;
        }

        @Override
        public String get(final String url) throws IOException {
            gets++;
            entered.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted", e);
            }
            return response;
        }

        @Override
        public String post(final String url) {
            return "{}";
        }
    }
}
