package dev.myatlas.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class DevIdentityGuardTest {

	@Test
	void refusesDeployedProfiles() {
		for (String profile : DevIdentityGuard.FORBIDDEN_PROFILES) {
			MockEnvironment environment = new MockEnvironment();
			environment.setActiveProfiles("local", profile);
			assertThatIllegalStateException()
				.isThrownBy(() -> DevIdentityGuard.check(new DevIdentityProperties(true, null, null), environment))
				.withMessageContaining(profile);
		}
	}

	@Test
	void allowsLocalOrDisabled() {
		MockEnvironment local = new MockEnvironment();
		local.setActiveProfiles("local");
		assertThatNoException().isThrownBy(() -> DevIdentityGuard.check(new DevIdentityProperties(true, "", " "), local));
		MockEnvironment prod = new MockEnvironment();
		prod.setActiveProfiles("prod");
		assertThatNoException().isThrownBy(() -> DevIdentityGuard.check(new DevIdentityProperties(false, null, null), prod));
	}

	@Test
	void defaultsTheLocalIdentity() {
		DevIdentityProperties properties = new DevIdentityProperties(true, null, "");
		assertThat(properties.issuer()).isEqualTo("urn:atlas:local");
		assertThat(properties.subject()).isEqualTo("local-user");
	}

}
