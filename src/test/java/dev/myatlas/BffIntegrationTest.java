package dev.myatlas;

import java.net.http.HttpResponse;
import java.util.Base64;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base for tests of the web sign-in (bff-session.md §6): the application as a confidential OIDC client of
 * {@link StubOidcProvider}, with Entra's subject claim {@code oid}. Every test gets a fresh browser, and the provider
 * signs in this test's owner ({@code oid} = {@link #subject}).
 */
public abstract class BffIntegrationTest extends ApiIntegrationTest {

	protected static final String DISPLAY_NAME = "Ada Lovelace";

	protected final StubOidcProvider provider = StubOidcProvider.instance();

	@LocalServerPort
	protected int port;

	protected TestBrowser browser;

	@DynamicPropertySource
	static void webClient(DynamicPropertyRegistry registry) {
		StubOidcProvider stub = StubOidcProvider.instance();
		registry.add("spring.security.oauth2.client.registration.oidc.client-id", () -> StubOidcProvider.CLIENT_ID);
		registry.add("spring.security.oauth2.client.registration.oidc.client-secret",
				() -> StubOidcProvider.CLIENT_SECRET);
		registry.add("spring.security.oauth2.client.provider.oidc.issuer-uri", stub::issuer);
		registry.add("atlas.security.subject-claim", () -> "oid");
	}

	@BeforeEach
	void newBrowser() {
		provider.reset();
		provider.signInAs(Map.of("oid", subject, "name", DISPLAY_NAME));
		browser = new TestBrowser("http://localhost:" + port);
	}

	/** Signs in through the whole flow and returns the callback's final redirect. */
	protected HttpResponse<String> signIn(String entry) {
		HttpResponse<String> callback = browser.followAll(browser.get(entry));
		assertThat(callback.uri().getPath()).isEqualTo("/api/auth/login/oauth2/code/oidc");
		return callback;
	}

	protected HttpResponse<String> signIn() {
		return signIn("/api/auth/login");
	}

	/** The browser's current session ID (the cookie holds it Base64-encoded). */
	protected String sessionId() {
		String cookie = browser.cookie(TestSessions.COOKIE);
		return (cookie == null) ? null : new String(Base64.getDecoder().decode(cookie));
	}

}
