package dev.myatlas.shared.security;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates requests without an {@code Authorization} header as the local identity, whose subject is written to
 * {@code sub} and the configured subject claim. A request may name another
 * local subject in {@value #USER_HEADER}, so automated tests (the frontend's Playwright suite) get one fresh owner,
 * with its own demo data, per test. The header is read only while the local identity is enabled, which is never on a
 * deployed stage ({@link DevIdentityGuard}).
 */
class DevIdentityFilter extends OncePerRequestFilter {

	static final String USER_HEADER = "X-Atlas-Dev-User";

	private static final Pattern SUBJECT = Pattern.compile("[A-Za-z0-9._:-]{1,64}");

	private final DevIdentityProperties properties;

	private final String subjectClaim;

	private final Clock clock;

	DevIdentityFilter(DevIdentityProperties properties, String subjectClaim, Clock clock) {
		this.properties = properties;
		this.subjectClaim = subjectClaim;
		this.clock = clock;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (request.getHeader(HttpHeaders.AUTHORIZATION) == null) {
			String subject = request.getHeader(USER_HEADER);
			if (subject == null) {
				subject = properties.subject();
			}
			else if (!SUBJECT.matcher(subject).matches()) {
				response.sendError(HttpServletResponse.SC_BAD_REQUEST, USER_HEADER + " must match " + SUBJECT);
				return;
			}
			Instant now = clock.instant();
			Jwt jwt = Jwt.withTokenValue("local")
				.header("alg", "none")
				.issuer(properties.issuer())
				.subject(subject)
				.claim(subjectClaim, subject)
				.issuedAt(now)
				.expiresAt(now.plusSeconds(3600))
				.build();
			SecurityContext context = SecurityContextHolder.createEmptyContext();
			context.setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
			SecurityContextHolder.setContext(context);
		}
		chain.doFilter(request, response);
	}

}
