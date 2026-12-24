package dev.myatlas.shared.security;

import java.net.URI;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.myatlas.BffIntegrationTest;
import dev.myatlas.StubOidcProvider;
import dev.myatlas.TestBrowser;
import dev.myatlas.TestSessions;

import static org.assertj.core.api.Assertions.assertThat;

/** Sign-in and sign-up through the BFF against a stub OIDC provider (bff-session.md §2.3, §3.1, §6). */
class BffLoginIT extends BffIntegrationTest {

	@Test
	void signInReturnsToTheRequestedPageWithANewSessionOfTheOwner() {
		HttpResponse<String> login = browser.get("/api/auth/login?returnTo=/goals/7%3Ftab%3Dopen");
		assertThat(login.statusCode()).isEqualTo(302);
		assertThat(TestBrowser.location(login).getPath()).isEqualTo("/api/auth/oauth2/authorization/oidc");
		String preLoginSession = sessionId();
		assertThat(preLoginSession).isNotNull();
		assertThat(maxInactiveInterval(preLoginSession)).isEqualTo(600);

		try (SecurityEventLog log = new SecurityEventLog()) {
			HttpResponse<String> callback = browser.followAll(login);

			assertThat(callback.statusCode()).isEqualTo(302);
			assertThat(callback.headers().firstValue("Location")).hasValue("/goals/7?tab=open");
			assertThat(sessionId()).isNotNull().isNotEqualTo(preLoginSession);
			assertThat(jdbc.queryForObject("select count(*) from spring_session where session_id = ?", Integer.class,
					preLoginSession)).isZero();
			assertThat(maxInactiveInterval(sessionId())).isEqualTo(1800);
			assertThat(log.last(SecurityEvents.SIGN_IN_SUCCEEDED)).containsEntry("atlas.owner_id",
					ownerId().toString());
		}
		assertThat(browser.get("/api/v1/profile").statusCode()).isEqualTo(200);
		assertThat(sessionAttributes()).doesNotContain(StubOidcProvider.ACCESS_TOKEN_PREFIX)
			.doesNotContain(StubOidcProvider.REFRESH_TOKEN_PREFIX)
			.doesNotContain("goals/7");
	}

	@Test
	void theAuthorizationRequestUsesPkceAndANonceAndTheFixedCallback() {
		signIn();

		Map<String, String> authorize = provider.lastAuthorizeRequest();
		assertThat(authorize).containsEntry("response_type", "code")
			.containsEntry("client_id", StubOidcProvider.CLIENT_ID)
			.containsEntry("scope", "openid profile")
			.containsEntry("code_challenge_method", "S256")
			.containsEntry("redirect_uri", "http://localhost:" + port + "/api/auth/login/oauth2/code/oidc")
			.containsKeys("state", "nonce", "code_challenge")
			.doesNotContainKey("prompt");
		assertThat(provider.tokenRequests()).singleElement()
			.satisfies(token -> assertThat(token).containsKey("code_verifier"));
	}

	@Test
	void signUpAsksTheProviderToCreateAnAccount() {
		HttpResponse<String> callback = signIn("/api/auth/signup?returnTo=/onboarding");

		assertThat(provider.lastAuthorizeRequest()).containsEntry("prompt", "create");
		assertThat(callback.headers().firstValue("Location")).hasValue("/onboarding");
		HttpResponse<String> me = browser.get("/api/v1/me");
		assertThat(me.statusCode()).isEqualTo(200);
		assertThat(me.body()).isEqualTo("{\"displayName\":\"" + DISPLAY_NAME + "\"}");
	}

	@Test
	void aForeignReturnToFallsBackToTheStart() {
		HttpResponse<String> callback = signIn("/api/auth/login?returnTo=https://evil.example/x");

		assertThat(callback.headers().firstValue("Location")).hasValue("/");
	}

	@Test
	void aSignedInBrowserIsSentStraightBack() {
		signIn();
		String session = sessionId();

		HttpResponse<String> again = browser.get("/api/auth/signup?returnTo=/goals");

		assertThat(again.statusCode()).isEqualTo(302);
		assertThat(again.headers().firstValue("Location")).hasValue("/goals");
		assertThat(sessionId()).isEqualTo(session);
	}

	@Test
	void aDeclinedSignInGoesToTheSignInPageWithoutASession() {
		provider.failAuthorization("access_denied");

		try (SecurityEventLog log = new SecurityEventLog()) {
			HttpResponse<String> callback = signIn();

			assertThat(callback.headers().firstValue("Location")).hasValue("/sign-in?authError=access_denied");
			assertThat(log.last(SecurityEvents.SIGN_IN_FAILED)).containsEntry("atlas.auth_error", "access_denied")
				.containsEntry("error.code", "access_denied")
				.containsEntry("atlas.provider_error", "AADSTS65004");
		}
		assertThat(browser.get("/api/v1/profile").statusCode()).isEqualTo(401);
	}

	@Test
	void aFailedCodeExchangeLogsOnlyTheErrorCodes() {
		provider.failTokenRequest("invalid_grant", "AADSTS54005: OAuth2 Authorization code was already redeemed, "
				+ "please retry with a new valid code. Trace ID: 0b6b0b3c");

		try (SecurityEventLog log = new SecurityEventLog()) {
			HttpResponse<String> callback = signIn();

			assertThat(callback.headers().firstValue("Location")).hasValue("/sign-in?authError=sign_in_failed");
			assertThat(log.last(SecurityEvents.SIGN_IN_FAILED)).containsEntry("atlas.auth_error", "sign_in_failed")
				.containsEntry("error.code", "invalid_grant")
				.containsEntry("atlas.provider_error", "AADSTS54005");
			assertThat(log.events().toString()).doesNotContain("Trace ID").doesNotContain("redeemed");
		}
		assertThat(browser.get("/api/v1/profile").statusCode()).isEqualTo(401);
	}

	@Test
	void anIdTokenWithoutTheSubjectClaimFailsTheSignIn() {
		Map<String, Object> claims = new HashMap<>();
		claims.put("name", DISPLAY_NAME);
		provider.signInAs(claims);

		try (SecurityEventLog log = new SecurityEventLog()) {
			HttpResponse<String> callback = signIn();

			assertThat(callback.headers().firstValue("Location")).hasValue("/sign-in?authError=sign_in_failed");
			assertThat(log.last(SecurityEvents.SIGN_IN_FAILED)).containsEntry("error.code",
					IdTokenUserService.MISSING_SUBJECT_CLAIM);
		}
		assertThat(browser.get("/api/v1/profile").statusCode()).isEqualTo(401);
	}

	@Test
	void aCallbackWithoutAStartedSignInFails() {
		HttpResponse<String> callback = browser.get("/api/auth/login/oauth2/code/oidc?code=forged&state=forged");

		assertThat(callback.statusCode()).isEqualTo(302);
		assertThat(callback.headers().firstValue("Location")).hasValue("/sign-in?authError=sign_in_failed");
		assertThat(provider.tokenRequests()).isEmpty();
	}

	@Test
	void behindTheTlsProxyTheCallbackIsHttps() {
		HttpResponse<String> authorize = browser.get("/api/auth/oauth2/authorization/oidc", "X-Forwarded-Proto",
				"https");

		URI location = TestBrowser.location(authorize);
		assertThat(StubOidcProvider.query(location).get("redirect_uri"))
			.isEqualTo("https://localhost/api/auth/login/oauth2/code/oidc");
		assertThat(maxInactiveInterval(sessionId())).isEqualTo(600);
	}

	@Test
	void aSessionThatCannotBeReadIsSignedOut() {
		signIn();
		jdbc.update("""
				update spring_session_attributes set attribute_bytes = '{"@class": "java.lang.ProcessBuilder"}'::jsonb
				where session_primary_id = (select primary_id from spring_session where session_id = ?)""",
				sessionId());

		assertThat(browser.get("/api/v1/profile").statusCode()).isEqualTo(401);
	}

	@Test
	void theCookiesAreHostOnlySecureAndLax() {
		HttpResponse<String> login = browser.get("/api/auth/login");

		assertThat(TestBrowser.setCookies(login)).anySatisfy(cookie -> assertThat(cookie)
			.startsWith(TestSessions.COOKIE + "=")
			.contains("Path=/")
			.contains("Secure")
			.contains("HttpOnly")
			.containsIgnoringCase("SameSite=Lax")
			.doesNotContainIgnoringCase("Domain=")
			.doesNotContainIgnoringCase("Max-Age"));
	}

	private Integer maxInactiveInterval(String sessionId) {
		return jdbc.queryForObject("select max_inactive_interval from spring_session where session_id = ?",
				Integer.class, sessionId);
	}

	private String sessionAttributes() {
		return String.join("\n", jdbc.queryForList("""
				select a.attribute_name || ' ' || a.attribute_bytes::text from spring_session_attributes a
				join spring_session s on s.primary_id = a.session_primary_id where s.session_id = ?""", String.class,
				sessionId()));
	}

}
