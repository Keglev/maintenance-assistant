package com.keglevich.maintenanceassistant.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The shared bucket core of the upload and query limits. The limiters' own tests cover the message
 * and the 429 each caller builds from the returned wait.
 */
class PerUserBucketsTest {

    @Test
    @DisplayName("a fresh caller may spend the whole minute's allowance at once")
    void grantsTheFullBurst() {
        PerUserBuckets buckets = new PerUserBuckets(3);

        assertThat(buckets.tryConsume("a")).isZero();
        assertThat(buckets.tryConsume("a")).isZero();
        assertThat(buckets.tryConsume("a")).isZero();
    }

    @Test
    @DisplayName("past the allowance the answer is a wait of at least one second")
    void refusesWithAWait() {
        PerUserBuckets buckets = new PerUserBuckets(2);
        buckets.tryConsume("a");
        buckets.tryConsume("a");

        // Greedy refill over a minute: two tokens per minute bring the next one back in about 30 s.
        assertThat(buckets.tryConsume("a")).isBetween(1L, 30L);
    }

    @Test
    @DisplayName("each caller has a bucket of their own")
    void keepsCallersApart() {
        PerUserBuckets buckets = new PerUserBuckets(1);
        buckets.tryConsume("a");

        assertThat(buckets.tryConsume("a")).isPositive();
        assertThat(buckets.tryConsume("b")).isZero();
    }
}
