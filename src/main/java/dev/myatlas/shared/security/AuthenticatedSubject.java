package dev.myatlas.shared.security;

import java.util.Objects;

/**
 * The external identity of the request: the token's {@code iss} and the configured subject claim (ADR-0005 §5,
 * {@link AtlasSecurityProperties#subjectClaim()}). Resolved by {@link CurrentSubject}.
 */
public record AuthenticatedSubject(String issuer, String subject) {

	public AuthenticatedSubject {
		Objects.requireNonNull(issuer, "issuer");
		Objects.requireNonNull(subject, "subject");
	}

}
