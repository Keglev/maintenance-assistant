package com.keglevich.maintenanceassistant.ratelimit;

import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;

import java.time.Duration;
import java.util.concurrent.ConcurrentMap;

/**
 * One token bucket per caller, refilled greedily over a minute: the shared core of the upload and
 * query rate limits (NFR-7).
 *
 * <p>The callers keep what differs between them: which identity they key on, the limit they read
 * from their own properties, and the exception and message their controller turns into a 429.
 *
 * <p>In memory, for one application instance. A restart hands everyone a fresh bucket; the durable
 * ceilings are the daily budgets in Postgres. If the application ever runs as more than one replica,
 * this is the class to move to a shared store.
 *
 * <p>The bucket map is a Caffeine cache rather than a plain map so idle callers are evicted: an
 * unbounded map keyed by an identity anyone with a token can supply is a slow leak.
 */
public final class PerUserBuckets {

    private final int perMinute;
    private final ConcurrentMap<String, Bucket> buckets;

    /**
     * @param perMinute tokens per caller per minute; also the burst a fresh caller may spend at once
     */
    public PerUserBuckets(int perMinute) {
        this.perMinute = perMinute;
        this.buckets = Caffeine.newBuilder()
                // Comfortably longer than the refill window, so an active caller keeps their bucket
                // and an inactive one is forgotten rather than accumulating.
                .expireAfterAccess(Duration.ofMinutes(10))
                .maximumSize(10_000)
                .<String, Bucket>build()
                .asMap();
    }

    /**
     * Consumes one token for this caller.
     *
     * @return 0 when the token was granted; otherwise the whole seconds until the next token, at
     *         least 1, for a {@code Retry-After} header and a "try again in n seconds" message
     */
    public long tryConsume(String caller) {
        Bucket bucket = buckets.computeIfAbsent(caller, key -> newBucket());
        var probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            return 0;
        }
        return Math.max(1, probe.getNanosToWaitForRefill() / 1_000_000_000L);
    }

    /**
     * A greedy refill rather than one whole bucket per minute: tokens come back steadily, so a
     * caller who has just run out waits seconds for the next request instead of up to a minute for
     * all of them. Same ceiling, far better behaviour for a person.
     */
    private Bucket newBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(perMinute)
                        .refillGreedy(perMinute, Duration.ofMinutes(1))
                        .build())
                .build();
    }
}
