package dev.myatlas.shared.security;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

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

/** Authenticates requests without an {@code Authorization} header as the local identity. */
class DevIdentityFilter extends OncePerRequestFilter {

	private final DevIdentityProperties properties;

	private final Clock clock;

	DevIdentityFilter(DevIdentityProperties properties, Clock clock) {
		this.properties = properties;
		this.clock = clock;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (request.getHeader(HttpHeaders.AUTHORIZATION) == null) {
			Instant now = clock.instant();
			Jwt jwt = Jwt.withTokenValue("local")
				.header("alg", "none")
				.issuer(properties.issuer())
				.subject(properties.subject())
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
