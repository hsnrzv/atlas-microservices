package dev.myatlas.shared.security;

import java.util.Arrays;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientProperties;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

/**
 * Refuses to start with a web sign-in configuration that cannot work or would weaken it (bff-session.md §2.8):
 * {@code prod} without the client, a registration other than {@code oidc}, a client issuer other than the resource
 * server's, the development identity next to a real sign-in, or a {@code __Host-} session cookie the browser would
 * reject.
 */
final class BffGuard {

	static final String CLIENT_PREFIX = "spring.security.oauth2.client";

	static final String COOKIE_PREFIX = "server.servlet.session.cookie.";

	private BffGuard() {
	}

	static void check(Environment environment, DevIdentityProperties devIdentity) {
		OAuth2ClientProperties client = Binder.get(environment)
			.bind(CLIENT_PREFIX, OAuth2ClientProperties.class)
			.orElseGet(OAuth2ClientProperties::new);
		boolean configured = !client.getRegistration().isEmpty();
		if (!configured) {
			if (Arrays.asList(environment.getActiveProfiles()).contains("prod")) {
				fail("prod needs the web sign-in client: set SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_ID, "
						+ "_CLIENT_SECRET and SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER_URI.");
			}
		}
		else {
			if (!client.getRegistration().keySet().equals(Set.of(BffClientConfiguration.REGISTRATION_ID))) {
				fail("The only supported client registration is '" + BffClientConfiguration.REGISTRATION_ID
						+ "', found " + client.getRegistration().keySet() + ".");
			}
			OAuth2ClientProperties.Provider provider = client.getProvider().get(BffClientConfiguration.REGISTRATION_ID);
			String clientIssuer = (provider != null) ? provider.getIssuerUri() : null;
			if (!StringUtils.hasText(clientIssuer)) {
				fail("Set SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER_URI for the web sign-in client.");
			}
			String apiIssuer = environment.getProperty(ResourceServerGuard.PREFIX + "issuer-uri");
			if (StringUtils.hasText(apiIssuer) && !normalized(apiIssuer).equals(normalized(clientIssuer))) {
				fail("The web sign-in issuer must equal the resource server's issuer, so both produce the same iss.");
			}
			if (devIdentity.enabled()) {
				fail("atlas.security.dev-identity.enabled must not be true together with the web sign-in client.");
			}
		}
		String cookie = environment.getProperty(COOKIE_PREFIX + "name", "");
		if (cookie.startsWith("__Host-")) {
			boolean secure = environment.getProperty(COOKIE_PREFIX + "secure", Boolean.class, false);
			String path = environment.getProperty(COOKIE_PREFIX + "path");
			if (!secure || !"/".equals(path) || StringUtils.hasText(environment.getProperty(COOKIE_PREFIX + "domain"))) {
				fail("A __Host- session cookie must be Secure, have Path=/ and no Domain; browsers reject it otherwise.");
			}
		}
	}

	private static String normalized(@Nullable String issuer) {
		return (issuer == null) ? "" : issuer.replaceAll("/+$", "");
	}

	private static void fail(String message) {
		throw new IllegalStateException(message);
	}

}
