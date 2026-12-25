package dev.myatlas.shared.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

import dev.myatlas.ApiIntegrationTest;

/**
 * With the development identity (local), a request naming its owner in {@code X-Atlas-Dev-User} needs no CSRF token
 * (local e2e); without the header the local identity is an ambient credential and gets the real CSRF check. The
 * browser counts as signed in, so the sign-in entry points send it straight back; {@code /me} has no display name,
 * and sign-out has no provider logout URL.
 */
@TestPropertySource(properties = "atlas.security.dev-identity.enabled=true")
class DevIdentityBrowserIT extends ApiIntegrationTest {

	private static final String GOAL = "{ \"title\": \"Local goal\", \"primaryAreaKey\": \"HEALTH\" }";

	@Test
	void aRequestNamingItsDevelopmentUserNeedsNoCsrfToken() {
		http.post().uri("/api/v1/goals").header(DevIdentityFilter.USER_HEADER, "e2e-" + subject)
			.contentType(MediaType.APPLICATION_JSON).body(GOAL).exchange()
			.expectStatus().isCreated();
	}

	@Test
	void theLocalIdentityWithoutTheHeaderNeedsTheCsrfHeader() {
		http.post().uri("/api/v1/goals").contentType(MediaType.APPLICATION_JSON).body(GOAL).exchange()
			.expectStatus().isForbidden()
			.expectBody().jsonPath("$.code").isEqualTo("CSRF_REJECTED");
		http.post().uri("/api/v1/goals").header(HttpHeaders.COOKIE, "XSRF-TOKEN=t").header("X-XSRF-TOKEN", "t")
			.contentType(MediaType.APPLICATION_JSON).body(GOAL).exchange()
			.expectStatus().isCreated();
	}

	@Test
	void signInReturnsAtOnceBecauseTheBrowserIsSignedIn() {
		http.get().uri("/api/auth/login?returnTo=/goals").exchange()
			.expectStatus().isFound()
			.expectHeader().location("/goals");
		http.get().uri("/api/auth/signup?returnTo=//evil.example").exchange()
			.expectStatus().isFound()
			.expectHeader().location("/");
	}

	@Test
	void meHasNoDisplayName() {
		http.get().uri("/api/v1/me").exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.displayName").isEmpty();
	}

	@Test
	void signOutHasNoProviderLogoutUrl() {
		http.post().uri("/api/auth/logout").header(DevIdentityFilter.USER_HEADER, "e2e-" + subject).exchange()
			.expectStatus().isOk()
			.expectBody().json("{\"logoutUrl\": null}");
	}

}
