package dev.myatlas.shared.security;

import java.util.Objects;

import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** The external identity of the request: the token's {@code iss} and {@code sub} (ADR-0005 §5). */
public record AuthenticatedSubject(String issuer, String subject) {

	public AuthenticatedSubject {
		Objects.requireNonNull(issuer, "issuer");
		Objects.requireNonNull(subject, "subject");
	}

	/** The subject of the current request; {@code 401} when the request is not authenticated with a JWT. */
	public static AuthenticatedSubject current() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication instanceof JwtAuthenticationToken token) {
			Jwt jwt = token.getToken();
			String issuer = jwt.getClaimAsString("iss");
			if (issuer != null && jwt.getSubject() != null) {
				return new AuthenticatedSubject(issuer, jwt.getSubject());
			}
		}
		throw new InsufficientAuthenticationException("No authenticated subject");
	}

}
