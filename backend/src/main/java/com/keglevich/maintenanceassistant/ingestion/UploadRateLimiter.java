package com.keglevich.maintenanceassistant.ingestion;

import com.keglevich.maintenanceassistant.ratelimit.PerUserBuckets;
import org.springframework.stereotype.Component;

/**
 * NFR-7, burst case: how often one person may upload.
 *
 * <p>Keyed by {@code preferred_username} rather than by {@code sub}, deliberately and unlike
 * {@link com.keglevich.maintenanceassistant.query.QueryRateLimiter}: the username is the identity
 * that ends up in {@code protocol.uploaded_by}, so the limit is enforced against exactly the name
 * the resulting rows are attributed to. A limit keyed on one identity while the audit trail records
 * another is a limit nobody can reconcile afterwards.
 *
 * <p><b>In memory, and this bucket is not the real ceiling.</b> One application instance runs today,
 * so a distributed limiter would be infrastructure bought for a topology that does not exist — but
 * that means a restart hands everyone a fresh bucket, and two replicas would each grant the full
 * allowance. What actually bounds total damage across restarts and instances is the daily embedding
 * budget in Postgres ({@link EmbeddingBudget}), which is durable and shared. This class bounds the
 * <em>burst</em>; that one bounds the <em>total</em>. If this ever runs as more than one replica,
 * this is the class to move to Redis, and the daily counter already behaves correctly.
 *
 * <p>The buckets themselves, their greedy refill and their eviction are {@link PerUserBuckets}: a
 * Schichtleiter filing a stack of protocols at the end of a shift waits seconds for the next one,
 * not a minute for all of them.
 */
@Component
public class UploadRateLimiter {

    private final IngestionProperties properties;
    private final PerUserBuckets buckets;

    UploadRateLimiter(IngestionProperties properties) {
        this.properties = properties;
        this.buckets = new PerUserBuckets(properties.uploadsPerMinute());
    }

    /**
     * Consumes one token for this user.
     *
     * @throws UploadRateLimitExceededException when the user is over their limit; the message says
     *                                          when to come back, because a limit without a "try
     *                                          again in n seconds" reads as an outage
     */
    public void check(String username) {
        long retryAfterSeconds = buckets.tryConsume(username);
        if (retryAfterSeconds > 0) {
            throw new UploadRateLimitExceededException(retryAfterSeconds,
                    "Too many uploads in a short time (limit %d per minute). Try again in %d seconds."
                            .formatted(properties.uploadsPerMinute(), retryAfterSeconds));
        }
    }

    /** Thrown when a user is over their upload limit. Becomes a 429 with {@code Retry-After}. */
    public static class UploadRateLimitExceededException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private final long retryAfterSeconds;

        UploadRateLimitExceededException(long retryAfterSeconds, String message) {
            super(message);
            this.retryAfterSeconds = retryAfterSeconds;
        }

        public long retryAfterSeconds() {
            return retryAfterSeconds;
        }
    }
}
