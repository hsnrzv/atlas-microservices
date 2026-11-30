package dev.myatlas.shared.security;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class ResourceServerGuardTest {

	private static final DevIdentityProperties DISABLED = new DevIdentityProperties(false, null, null);

	private static final DevIdentityProperties ENABLED = new DevIdentityProperties(true, null, null);

	@Test
	void requiresAProviderWithoutTheLocalIdentity() {
		MockEnvironment staging = new MockEnvironment();
		staging.setActiveProfiles("staging");
		assertThatIllegalStateException().isThrownBy(() -> ResourceServerGuard.check(DISABLED, staging))
			.withMessageContaining("SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI");
	}

	@Test
	void allowsTheLocalIdentityWithoutAProvider() {
		assertThatNoException().isThrownBy(() -> ResourceServerGuard.check(ENABLED, new MockEnvironment()));
	}

	@Test
	void requiresAnAudienceForEveryProvider() {
		for (String provider : ResourceServerGuard.PROVIDER_PROPERTIES) {
			MockEnvironment environment = new MockEnvironment()
				.withProperty(ResourceServerGuard.PREFIX + provider, "https://login.example/tenant/v2.0")
				.withProperty(ResourceServerGuard.PREFIX + "audiences", " ");
			assertThatIllegalStateException().isThrownBy(() -> ResourceServerGuard.check(DISABLED, environment))
				.withMessageContaining("_AUDIENCES");
			assertThatIllegalStateException().isThrownBy(() -> ResourceServerGuard.check(ENABLED, environment))
				.withMessageContaining("_AUDIENCES");
		}
	}

	@Test
	void acceptsAProviderWithAudiences() {
		MockEnvironment commaSeparated = new MockEnvironment()
			.withProperty(ResourceServerGuard.PREFIX + "issuer-uri", "https://login.example/tenant/v2.0")
			.withProperty(ResourceServerGuard.PREFIX + "audiences", "api://atlas,api://atlas-e2e");
		assertThatNoException().isThrownBy(() -> ResourceServerGuard.check(DISABLED, commaSeparated));
		MockEnvironment indexed = new MockEnvironment()
			.withProperty(ResourceServerGuard.PREFIX + "issuer-uri", "https://login.example/tenant/v2.0")
			.withProperty(ResourceServerGuard.PREFIX + "audiences[0]", "api://atlas");
		assertThatNoException().isThrownBy(() -> ResourceServerGuard.check(DISABLED, indexed));
	}

}
