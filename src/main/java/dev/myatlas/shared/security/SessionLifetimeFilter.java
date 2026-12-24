package dev.myatlas.shared.security;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Ends a browser session that is older than the absolute lifetime, however active it is (bff-session.md §2.7,
 * BFF-3). Runs before the security context is loaded, so the request continues unauthenticated ({@code 401} on the
 * API) and Spring Session deletes the row and expires the cookie. The idle timeout is Spring Session's own.
 */
final class SessionLifetimeFilter extends OncePerRequestFilter {

	private final Duration absoluteTimeout;

	private final Clock clock;

	SessionLifetimeFilter(Duration absoluteTimeout, Clock clock) {
		this.absoluteTimeout = absoluteTimeout;
		this.clock = clock;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		HttpSession session = request.getSession(false);
		if (session != null
				&& Instant.ofEpochMilli(session.getCreationTime()).plus(absoluteTimeout).isBefore(clock.instant())) {
			session.invalidate();
			SecurityEvents.sessionExpired();
		}
		chain.doFilter(request, response);
	}

}
