package dev.myatlas.shared.security;

import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.ClaimAccessor;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Reads the identity of the current request from a JWT (bearer token or the development identity) or from the OIDC
 * user of a browser session: {@code iss} plus the configured subject claim, and the {@code name} claim for display
 * (bff-session.md §2.2, §3.2).
 */
@Component
public class CurrentSubject {

	static final int MAX_DISPLAY_NAME = 200;

	private final String subjectClaim;

	CurrentSubject(AtlasSecurityProperties properties) {
		this.subjectClaim = properties.subjectClaim();
	}

	/** The subject of the current request; {@code 401} when the request has no issuer or subject claim. */
	public AuthenticatedSubject get() {
		ClaimAccessor claims = claims();
		if (claims != null) {
			String issuer = claims.getClaimAsString("iss");
			String subject = claims.getClaimAsString(subjectClaim);
			if (StringUtils.hasText(issuer) && StringUtils.hasText(subject)) {
				return new AuthenticatedSubject(issuer, subject);
			}
		}
		throw new InsufficientAuthenticationException("No authenticated subject");
	}

	/** The {@code name} claim, trimmed to at most 200 characters; {@code null} when absent or blank. */
	public @Nullable String displayName() {
		ClaimAccessor claims = claims();
		String name = (claims != null) ? claims.getClaimAsString("name") : null;
		if (name == null || name.isBlank()) {
			return null;
		}
		name = name.strip();
		if (name.codePointCount(0, name.length()) > MAX_DISPLAY_NAME) {
			name = name.substring(0, name.offsetByCodePoints(0, MAX_DISPLAY_NAME)).strip();
		}
		return name;
	}

	private static @Nullable ClaimAccessor claims() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication instanceof JwtAuthenticationToken token) {
			return token.getToken();
		}
		if (authentication instanceof OAuth2AuthenticationToken token && token.getPrincipal() instanceof OidcUser user) {
			return user;
		}
		return null;
	}

}
