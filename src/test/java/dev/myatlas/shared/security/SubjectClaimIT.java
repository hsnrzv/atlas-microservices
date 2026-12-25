package dev.myatlas.shared.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;

import dev.myatlas.ApiIntegrationTest;
import dev.myatlas.TestJwt;
import dev.myatlas.TestSessions;

/** The owner key is {@code iss} plus the configured claim, so Entra's pairwise {@code sub} maps to one owner (BFF-1). */
@TestPropertySource(properties = "atlas.security.subject-claim=oid")
class SubjectClaimIT extends ApiIntegrationTest {

	@Test
	void tokensWithTheSameOidButDifferentSubResolveToOneOwner() {
		String oid = "object-" + UUID.randomUUID();
		String webToken = TestJwt.builder().subject("pairwise-web-" + oid).claim("oid", oid).sign();
		String nativeToken = TestJwt.builder().subject("pairwise-native-" + oid).claim("oid", oid).sign();
		http.get().uri("/api/v1/profile").headers(h -> h.setBearerAuth(webToken)).exchange().expectStatus().isOk();
		http.get().uri("/api/v1/profile").headers(h -> h.setBearerAuth(nativeToken)).exchange().expectStatus().isOk();
		assertThat(jdbc.queryForList("select subject from atlas.profile_app_user where subject like ?", String.class,
				"%" + oid)).containsExactly(oid);
	}

	@Test
	void aBearerTokenAndASessionWithTheSameOidResolveToOneOwner() {
		String oid = "object-" + UUID.randomUUID();
		String nativeToken = TestJwt.builder().subject("pairwise-native-" + oid).claim("oid", oid).sign();
		String webSession = TestSessions.signedIn(sessionRepository, "oid",
				Map.of("sub", "pairwise-web-" + oid, "oid", oid));
		http.get().uri("/api/v1/profile").headers(h -> h.setBearerAuth(nativeToken)).exchange().expectStatus().isOk();
		http.get().uri("/api/v1/profile").header(HttpHeaders.COOKIE, webSession).exchange().expectStatus().isOk();
		assertThat(jdbc.queryForList("select subject from atlas.profile_app_user where subject like ?", String.class,
				"%" + oid)).containsExactly(oid);
	}

	@Test
	void aTokenWithoutTheClaimIsRejected() {
		String noOid = TestJwt.builder().subject("pairwise-" + UUID.randomUUID()).sign();
		http.get().uri("/api/v1/profile").headers(h -> h.setBearerAuth(noOid)).exchange()
			.expectStatus().isUnauthorized()
			.expectBody().jsonPath("$.code").isEqualTo("UNAUTHENTICATED");
	}

}
