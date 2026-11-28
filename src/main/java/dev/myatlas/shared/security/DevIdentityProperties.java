package dev.myatlas.shared.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * A fixed local identity for development without an identity provider (ADR-0005 §6, PLAN-BACKEND B-2). Requests
 * without an {@code Authorization} header are authenticated as {@code issuer}/{@code subject}. Only allowed in the
 * {@code local} profile and tests; the application refuses to start with {@code dev}, {@code staging} or
 * {@code prod}.
 *
 * @param enabled whether the identity is active
 * @param issuer the {@code iss} of the local identity
 * @param subject the {@code sub} of the local identity
 */
@ConfigurationProperties("atlas.security.dev-identity")
public record DevIdentityProperties(boolean enabled, String issuer, String subject) {

	public DevIdentityProperties {
		issuer = (issuer == null || issuer.isBlank()) ? "urn:atlas:local" : issuer;
		subject = (subject == null || subject.isBlank()) ? "local-user" : subject;
	}

}
