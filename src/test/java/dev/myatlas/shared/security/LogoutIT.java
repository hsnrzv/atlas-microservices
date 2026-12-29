package dev.myatlas.shared.security;

import java.net.URI;
import java.net.http.HttpResponse;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;

import dev.myatlas.BffIntegrationTest;
import dev.myatlas.StubOidcProvider;
import dev.myatlas.TestBrowser;
import dev.myatlas.TestSessions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

/** {@code POST /api/auth/logout} (bff-session.md §2.6, §3.3). */
class LogoutIT extends BffIntegrationTest {

	@Test
	void signOutEndsTheSessionAndReturnsTheProvidersLogoutUrl() {
		signIn();
		String session = sessionId();
		String csrf = browser.cookie("XSRF-TOKEN");

		HttpResponse<String> logout;
		try (SecurityEventLog log = new SecurityEventLog()) {
			logout = browser.post("/api/auth/logout", "X-XSRF-TOKEN", csrf);

			assertThat(log.last(SecurityEvents.SIGNED_OUT)).containsEntry("atlas.owner_id", ownerId().toString());
		}

		assertThat(logout.statusCode()).isEqualTo(200);
		assertThat(logout.headers().firstValue("Content-Type")).hasValueSatisfying(
				type -> assertThat(type).startsWith("application/json"));
		String logoutUrl = JsonPath.read(logout.body(), "$.logoutUrl");
		assertThat(logoutUrl).startsWith(provider.issuer() + "/logout?");
		assertThat(StubOidcProvider.query(URI.create(logoutUrl))).containsExactly(
				entry("id_token_hint", provider.lastIdToken()),
				entry("post_logout_redirect_uri", "http://localhost:" + port + "/"),
				entry("client_id", StubOidcProvider.CLIENT_ID));

		assertThat(jdbc.queryForObject("select count(*) from spring_session where session_id = ?", Integer.class,
				session)).isZero();
		assertThat(TestBrowser.setCookies(logout)).anySatisfy(cookie -> assertThat(cookie)
			.startsWith(TestSessions.COOKIE + "=;")
			.contains("Max-Age=0", "Path=/", "Secure"));
		assertThat(browser.cookie(TestSessions.COOKIE)).isNull();
		assertThat(browser.cookie("XSRF-TOKEN")).isNotBlank().isNotEqualTo(csrf);
		assertThat(browser.get("/api/v1/me").statusCode()).isEqualTo(401);
	}

	@Test
	void theLoginHintClaimBecomesTheLogoutHint() {
		String loginHint = "O.aHR0cHM6Ly9sb2dpbi+/hint==";
		provider.signInAs(Map.of("oid", subject, "name", DISPLAY_NAME, SignOutHandlers.LOGIN_HINT_CLAIM, loginHint));
		signIn();

		HttpResponse<String> logout = browser.post("/api/auth/logout", "X-XSRF-TOKEN", browser.cookie("XSRF-TOKEN"));

		String logoutUrl = JsonPath.read(logout.body(), "$.logoutUrl");
		assertThat(StubOidcProvider.query(URI.create(logoutUrl))).containsEntry("logout_hint", loginHint)
			.containsEntry("client_id", StubOidcProvider.CLIENT_ID);
	}

	@Test
	void signOutNeedsTheCsrfHeader() {
		signIn();

		HttpResponse<String> logout = browser.post("/api/auth/logout");

		assertThat(logout.statusCode()).isEqualTo(403);
		assertThat(logout.body()).contains("\"code\":\"CSRF_REJECTED\"");
		assertThat(browser.post("/api/auth/logout", "X-XSRF-TOKEN", "wrong").statusCode()).isEqualTo(403);
		assertThat(browser.get("/api/v1/me").statusCode()).isEqualTo(200);
	}

	@Test
	void signingOutAgainOrWithoutASessionSucceedsWithoutLogoutUrl() {
		signIn();
		browser.post("/api/auth/logout", "X-XSRF-TOKEN", browser.cookie("XSRF-TOKEN"));

		HttpResponse<String> again = browser.post("/api/auth/logout", "X-XSRF-TOKEN", browser.cookie("XSRF-TOKEN"));

		assertThat(again.statusCode()).isEqualTo(200);
		assertThat(again.body()).isEqualTo("{\"logoutUrl\":null}");
		TestBrowser fresh = new TestBrowser("http://localhost:" + port);
		HttpResponse<String> anonymous = fresh.post("/api/auth/logout", "Cookie", "XSRF-TOKEN=t", "X-XSRF-TOKEN",
				"t");
		assertThat(anonymous.statusCode()).isEqualTo(200);
		assertThat(anonymous.body()).isEqualTo("{\"logoutUrl\":null}");
	}

}
