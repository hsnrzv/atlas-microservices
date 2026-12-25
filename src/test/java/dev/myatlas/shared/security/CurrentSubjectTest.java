package dev.myatlas.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class CurrentSubjectTest {

	private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

	private final CurrentSubject oid = new CurrentSubject(new AtlasSecurityProperties("oid", null));

	@AfterEach
	void clear() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void readsIssuerAndTheConfiguredClaimFromAJwt() {
		authenticate(new JwtAuthenticationToken(jwt(Map.of("sub", "pairwise-1", "oid", "object-1", "name", "Mara"))));
		assertThat(oid.get()).isEqualTo(new AuthenticatedSubject("https://issuer.test", "object-1"));
		assertThat(oid.displayName()).isEqualTo("Mara");
	}

	@Test
	void readsIssuerAndTheConfiguredClaimFromAnOidcUser() {
		OidcIdToken idToken = new OidcIdToken("id-token", NOW, NOW.plusSeconds(300),
				Map.of("iss", "https://issuer.test", "sub", "pairwise-2", "oid", "object-1", "name", "  Mara  "));
		authenticate(new OAuth2AuthenticationToken(new DefaultOidcUser(List.of(), idToken, "oid"), List.of(), "oidc"));
		assertThat(oid.get()).isEqualTo(new AuthenticatedSubject("https://issuer.test", "object-1"));
		assertThat(oid.displayName()).isEqualTo("Mara");
	}

	@Test
	void defaultsToSub() {
		authenticate(new JwtAuthenticationToken(jwt(Map.of("sub", "pairwise-1", "oid", "object-1"))));
		CurrentSubject sub = new CurrentSubject(new AtlasSecurityProperties(null, null));
		assertThat(sub.get().subject()).isEqualTo("pairwise-1");
		assertThat(sub.displayName()).isNull();
	}

	@Test
	void aMissingClaimIsUnauthenticated() {
		authenticate(new JwtAuthenticationToken(jwt(Map.of("sub", "pairwise-1", "name", " "))));
		assertThatThrownBy(oid::get).isInstanceOf(InsufficientAuthenticationException.class);
		assertThat(oid.displayName()).isNull();
	}

	@Test
	void otherAuthenticationsHaveNoSubject() {
		assertThatThrownBy(oid::get).isInstanceOf(InsufficientAuthenticationException.class);
		authenticate(new TestingAuthenticationToken("user", "password"));
		assertThatThrownBy(oid::get).isInstanceOf(InsufficientAuthenticationException.class);
	}

	@Test
	void longDisplayNamesAreCutAt200CodePoints() {
		String name = "😀".repeat(250);
		authenticate(new JwtAuthenticationToken(jwt(Map.of("oid", "object-1", "name", name))));
		assertThat(oid.displayName()).isEqualTo("😀".repeat(200));
	}

	private static Jwt jwt(Map<String, Object> claims) {
		return Jwt.withTokenValue("token").header("alg", "RS256").issuer("https://issuer.test").claims(c -> c.putAll(claims))
			.issuedAt(NOW).expiresAt(NOW.plusSeconds(300)).build();
	}

	private static void authenticate(Authentication authentication) {
		SecurityContextHolder.getContext().setAuthentication(authentication);
	}

}
