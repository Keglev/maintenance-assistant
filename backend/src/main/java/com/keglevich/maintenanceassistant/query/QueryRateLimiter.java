package com.keglevich.maintenanceassistant.query;

import com.keglevich.maintenanceassistant.ratelimit.PerUserBuckets;
import org.springframework.stereotype.Component;

/**
 * NFR-7, per user: how often one person may ask.
 *
 * <p>Keyed by the token's {@code sub} claim rather than by username or by IP. {@code sub} is the
 * stable Keycloak user id — a username can be changed in the admin console and an IP is shared by
 * everyone behind the plant's NAT, which would make one impatient operator throttle the whole shift.
 *
 * <p>In-memory, and honestly so: this is one application instance, so a distributed limiter would be
 * infrastructure bought for a topology that does not exist. What that costs is that a restart hands
 * everyone a fresh bucket, which is acceptable because this guard bounds the <em>rate</em> of spend
 * and the guard that bounds the <em>total</em> is {@link ChatBudget}, in Postgres, precisely because
 * that one must survive a restart. If the application is ever run as more than one replica, this
 * class is the thing to move to Redis, and the daily counter already behaves correctly.
 *
 * <p>The buckets themselves, their refill and their eviction are {@link PerUserBuckets}.
 */
@Component
class QueryRateLimiter {

    private final QueryProperties properties;
    private final PerUserBuckets buckets;

    QueryRateLimiter(QueryProperties properties) {
        this.properties = properties;
        this.buckets = new PerUserBuckets(properties.rateLimitPerMinute());
    }

    /**
     * Consumes one token for this user.
     *
     * @throws RateLimitExceededException when the user is over their limit; the message says when to
     *                                    come back, because a limit without a "try again in n
     *                                    seconds" reads as an outage
     */
    void check(String subject) {
        long retryAfterSeconds = buckets.tryConsume(subject);
        if (retryAfterSeconds > 0) {
            throw new RateLimitExceededException(retryAfterSeconds,
                    "Too many questions in a short time (limit %d per minute). Try again in %d seconds."
                            .formatted(properties.rateLimitPerMinute(), retryAfterSeconds));
        }
    }

    /** Thrown when a user is over their limit. Becomes a 429. */
    static class RateLimitExceededException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private final long retryAfterSeconds;

        RateLimitExceededException(long retryAfterSeconds, String message) {
            super(message);
            this.retryAfterSeconds = retryAfterSeconds;
        }

        long retryAfterSeconds() {
            return retryAfterSeconds;
        }
    }
}
