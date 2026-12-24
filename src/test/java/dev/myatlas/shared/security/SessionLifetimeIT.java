package dev.myatlas.shared.security;

import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import dev.myatlas.BffIntegrationTest;
import dev.myatlas.StubOidcProvider;
import dev.myatlas.TestBrowser;
import dev.myatlas.TestSessions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Session lifetime (bff-session.md §2.7): idle 30 min, absolute 12 h, pre-login 10 min. Spring Session checks expiry
 * against the system clock and the absolute limit compares the stored creation time with the {@code Clock} bean, so
 * the tests age the stored session instead of waiting.
 */
class SessionLifetimeIT extends BffIntegrationTest {

	@Test
	void anIdleSessionEndsAfter30Minutes() {
		signIn();
		age(Duration.ofMinutes(29), false);
		assertThat(browser.get("/api/v1/me").statusCode()).isEqualTo(200);

		age(Duration.ofMinutes(31), false);

		assertThat(browser.get("/api/v1/me").statusCode()).isEqualTo(401);
		assertThat(rows()).isZero();
	}

	@Test
	void anActiveSessionEndsAfter12Hours() {
		signIn();
		String session = sessionId();
		age(Duration.ofHours(12).minusMinutes(1), true);
		assertThat(browser.get("/api/v1/me").statusCode()).isEqualTo(200);

		age(Duration.ofMinutes(2), true);

		try (SecurityEventLog log = new SecurityEventLog()) {
			HttpResponse<String> me = browser.get("/api/v1/me");

			assertThat(me.statusCode()).isEqualTo(401);
			assertThat(TestBrowser.setCookies(me)).anySatisfy(cookie -> assertThat(cookie)
				.startsWith(TestSessions.COOKIE + "=;").contains("Max-Age=0"));
			assertThat(log.last(SecurityEvents.SESSION_EXPIRED)).containsEntry("atlas.reason", "absolute-timeout");
		}
		assertThat(jdbc.queryForObject("select count(*) from spring_session where session_id = ?", Integer.class,
				session)).isZero();
		signIn();
		assertThat(browser.get("/api/v1/me").statusCode()).isEqualTo(200);
	}

	@Test
	void aStartedSignInExpiresAfter10Minutes() {
		HttpResponse<String> toProvider = browser.follow(browser.get("/api/auth/login?returnTo=/goals"));
		assertThat(TestBrowser.location(toProvider).toString()).startsWith(provider.issuer());
		age(Duration.ofMinutes(11), false);

		HttpResponse<String> callback = browser.followAll(toProvider);

		assertThat(callback.headers().firstValue("Location")).hasValue("/sign-in?authError=sign_in_failed");
		assertThat(browser.get("/api/v1/me").statusCode()).isEqualTo(401);
	}

	@Test
	void noTokenCodeOrSecretIsLogged() {
		try (SecurityEventLog log = SecurityEventLog.everything()) {
			signIn("/api/auth/signup");
			browser.get("/api/v1/me");
			browser.post("/api/auth/logout", "X-XSRF-TOKEN", browser.cookie("XSRF-TOKEN"));
			provider.failTokenRequest("invalid_client", "AADSTS7000222: The provided client secret keys are expired.");
			signIn();

			assertThat(log.text()).contains(SecurityEvents.SIGN_IN_SUCCEEDED, SecurityEvents.SIGNED_OUT,
					SecurityEvents.SIGN_IN_FAILED, "AADSTS7000222")
				.doesNotContain(provider.lastIdToken())
				.doesNotContain(provider.lastCode())
				.doesNotContain(StubOidcProvider.ACCESS_TOKEN_PREFIX)
				.doesNotContain(StubOidcProvider.REFRESH_TOKEN_PREFIX)
				.doesNotContain(StubOidcProvider.CLIENT_SECRET)
				.doesNotContain(DISPLAY_NAME)
				.doesNotContain("client secret keys are expired");
		}
	}

	/** Moves the browser's session into the past: its last access, or also its creation. */
	private void age(Duration by, boolean creation) {
		long millis = by.toMillis();
		int updated = jdbc.update("""
				update spring_session set last_access_time = last_access_time - ?, expiry_time = expiry_time - ?,
				creation_time = creation_time - ? where session_id = ?""", creation ? 0 : millis,
				creation ? 0 : millis, creation ? millis : 0, sessionId());
		assertThat(updated).isOne();
	}

	private Integer rows() {
		return jdbc.queryForObject("select count(*) from spring_session where session_id = ?", Integer.class,
				sessionId());
	}

}
