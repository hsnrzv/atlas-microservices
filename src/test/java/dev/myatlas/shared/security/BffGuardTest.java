package dev.myatlas.shared.security;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class BffGuardTest {

	private static final String ISSUER = "https://tenant.ciamlogin.com/tenant-id/v2.0";

	private static final DevIdentityProperties NO_DEV_IDENTITY = new DevIdentityProperties(false, null, null);

	@Test
	void acceptsAConfiguredClientWithTheApiIssuer() {
		MockEnvironment environment = client("oidc", ISSUER + "/").withProperty(
				"spring.security.oauth2.resourceserver.jwt.issuer-uri", ISSUER);
		environment.setActiveProfiles("prod");

		assertThatNoException().isThrownBy(() -> BffGuard.check(environment, NO_DEV_IDENTITY));
	}

	@Test
	void acceptsNoClientOutsideProd() {
		MockEnvironment environment = hostCookie(new MockEnvironment());
		environment.setActiveProfiles("test");

		assertThatNoException().isThrownBy(() -> BffGuard.check(environment, NO_DEV_IDENTITY));
	}

	@Test
	void refusesProdWithoutAClient() {
		MockEnvironment environment = hostCookie(new MockEnvironment());
		environment.setActiveProfiles("prod");

		assertThatIllegalStateException().isThrownBy(() -> BffGuard.check(environment, NO_DEV_IDENTITY))
			.withMessageContaining("CLIENT_ID");
	}

	@Test
	void refusesAnotherRegistration() {
		assertThatIllegalStateException().isThrownBy(() -> BffGuard.check(client("entra", ISSUER), NO_DEV_IDENTITY))
			.withMessageContaining("entra");
	}

	@Test
	void refusesAClientWithoutIssuer() {
		MockEnvironment environment = hostCookie(new MockEnvironment())
			.withProperty("spring.security.oauth2.client.registration.oidc.client-id", "web");

		assertThatIllegalStateException().isThrownBy(() -> BffGuard.check(environment, NO_DEV_IDENTITY))
			.withMessageContaining("ISSUER_URI");
	}

	@Test
	void refusesAnIssuerOtherThanTheApis() {
		MockEnvironment environment = client("oidc", ISSUER)
			.withProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri", "https://other.example/v2.0");

		assertThatIllegalStateException().isThrownBy(() -> BffGuard.check(environment, NO_DEV_IDENTITY))
			.withMessageContaining("issuer");
	}

	@Test
	void refusesTheDevelopmentIdentityNextToAClient() {
		assertThatIllegalStateException()
			.isThrownBy(() -> BffGuard.check(client("oidc", ISSUER), new DevIdentityProperties(true, null, null)))
			.withMessageContaining("dev-identity");
	}

	@Test
	void refusesAHostCookieTheBrowserWouldReject() {
		for (String[] property : new String[][] { { "secure", "false" }, { "path", "/api" },
				{ "domain", "myatlas.dev" } }) {
			MockEnvironment environment = hostCookie(new MockEnvironment())
				.withProperty(BffGuard.COOKIE_PREFIX + property[0], property[1]);

			assertThatIllegalStateException().isThrownBy(() -> BffGuard.check(environment, NO_DEV_IDENTITY))
				.withMessageContaining("__Host-");
		}
	}

	private static MockEnvironment client(String registration, String issuer) {
		return hostCookie(new MockEnvironment())
			.withProperty("spring.security.oauth2.client.registration." + registration + ".client-id", "web")
			.withProperty("spring.security.oauth2.client.provider." + registration + ".issuer-uri", issuer);
	}

	private static MockEnvironment hostCookie(MockEnvironment environment) {
		return environment.withProperty(BffGuard.COOKIE_PREFIX + "name", "__Host-atlas-session")
			.withProperty(BffGuard.COOKIE_PREFIX + "secure", "true")
			.withProperty(BffGuard.COOKIE_PREFIX + "path", "/");
	}

}
