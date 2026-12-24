package dev.myatlas.profile;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.json.JsonCompareMode;

import dev.myatlas.ApiIntegrationTest;
import dev.myatlas.TestJwt;
import dev.myatlas.TestSessions;

/** {@code GET /api/v1/me} (bff-session.md §3.2) on both chains. */
class MeIT extends ApiIntegrationTest {

	@Test
	void aBearerTokenGetsItsNameAndCreatesTheOwner() {
		String named = TestJwt.builder().subject(subject).claim("name", "  Mara  ").sign();

		http.get().uri("/api/v1/me").headers(h -> h.setBearerAuth(named)).exchange()
			.expectStatus().isOk()
			.expectBody().json("{\"displayName\": \"Mara\"}", JsonCompareMode.STRICT);
		assertThat(ownerId()).isNotNull();
	}

	@Test
	void aSessionGetsItsNameAndTheCsrfCookie() {
		String session = TestSessions.signedIn(sessionRepository, "sub", Map.of("sub", subject, "name", "Mara"));

		http.get().uri("/api/v1/me").header(HttpHeaders.COOKIE, session).exchange()
			.expectStatus().isOk()
			.expectHeader().value(HttpHeaders.SET_COOKIE, cookie -> assertThat(cookie).startsWith("XSRF-TOKEN="))
			.expectBody().jsonPath("$.displayName").isEqualTo("Mara");
		assertThat(ownerId()).isNotNull();
	}

	@Test
	void withoutANameTheDisplayNameIsNull() {
		get("/api/v1/me").exchange()
			.expectStatus().isOk()
			.expectBody().json("{\"displayName\": null}", JsonCompareMode.STRICT);
		String blank = TestJwt.builder().subject(subject).claim("name", "   ").sign();
		http.get().uri("/api/v1/me").headers(h -> h.setBearerAuth(blank)).exchange()
			.expectBody().jsonPath("$.displayName").isEmpty();
	}

	@Test
	void aLongNameIsCutAt200Characters() {
		String name = "\uD83D\uDE00".repeat(150) + "x".repeat(100);
		String token = TestJwt.builder().subject(subject).claim("name", name).sign();

		http.get().uri("/api/v1/me").headers(h -> h.setBearerAuth(token)).exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.displayName").value(String.class, displayName -> assertThat(displayName)
				.isEqualTo(name.substring(0, name.offsetByCodePoints(0, 200))));
	}

	@Test
	void withoutCredentialsItIsUnauthenticated() {
		http.get().uri("/api/v1/me").exchange()
			.expectStatus().isUnauthorized()
			.expectBody().jsonPath("$.code").isEqualTo("UNAUTHENTICATED");
		Integer owners = jdbc.queryForObject("select count(*) from atlas.profile_app_user where subject = ?",
				Integer.class, subject);
		assertThat(owners).isZero();
	}

}
