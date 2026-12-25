package dev.myatlas.shared.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Identity and browser-session settings (Phase 9, {@code docs/implementation/phase-9/bff-session.md} §2.2, §2.7).
 *
 * @param subjectClaim the token claim that identifies the owner together with {@code iss}: {@code sub} by default,
 * {@code oid} for Entra, whose {@code sub} differs per application (BFF-1)
 * @param session lifetime of browser sessions; the idle timeout is {@code spring.session.timeout}
 */
@ConfigurationProperties("atlas.security")
public record AtlasSecurityProperties(String subjectClaim, Session session) {

	public AtlasSecurityProperties {
		subjectClaim = (subjectClaim == null || subjectClaim.isBlank()) ? "sub" : subjectClaim.strip();
		session = (session == null) ? new Session(null, null) : session;
	}

	/**
	 * @param absoluteTimeout a session older than this ends regardless of activity (BFF-3)
	 * @param preLoginTimeout idle timeout of a session that only holds a started sign-in (BFF-9)
	 */
	public record Session(Duration absoluteTimeout, Duration preLoginTimeout) {

		public Session {
			absoluteTimeout = (absoluteTimeout == null) ? Duration.ofHours(12) : absoluteTimeout;
			preLoginTimeout = (preLoginTimeout == null) ? Duration.ofMinutes(10) : preLoginTimeout;
		}

	}

}
