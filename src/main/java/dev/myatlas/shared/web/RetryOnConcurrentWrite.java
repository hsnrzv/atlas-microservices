package dev.myatlas.shared.web;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.resilience.annotation.Retryable;

/**
 * Retries a write that lost a race on a version or row lock (API-CONTRACT §7, BE-4.3). Writes to different nodes
 * of one goal all increment the goal version, so two concurrent, individually valid requests collide when the
 * second commits. The retry runs the whole request again in a new transaction: the {@code If-Match} check sees the
 * current version, so a stale client gets {@code 412} with the current {@code ETag}, and a request whose
 * preconditions still hold succeeds. An {@code Idempotency-Key} claimed by the failed attempt is released and
 * claimed again.
 * <p>
 * Put it on web controllers only, which run outside a transaction ({@code spring.jpa.open-in-view=false}); a retry
 * inside a surrounding transaction would reuse a transaction already marked rollback-only. Each failed attempt
 * means another write committed in between, so {@code maxRetries} concurrent writers to one goal always succeed.
 */
@Target({ ElementType.TYPE, ElementType.METHOD })
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Retryable(includes = ConcurrencyFailureException.class, maxRetries = 4, delay = 20, jitter = 10, multiplier = 2,
		maxDelay = 100)
public @interface RetryOnConcurrentWrite {

}
