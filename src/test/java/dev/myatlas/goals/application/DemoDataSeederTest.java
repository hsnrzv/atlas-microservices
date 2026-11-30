package dev.myatlas.goals.application;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class DemoDataSeederTest {

	@Test
	void refusesDeployedStages() {
		for (String profile : DemoDataSeeder.FORBIDDEN_PROFILES) {
			MockEnvironment environment = new MockEnvironment();
			environment.setActiveProfiles("local", profile);
			assertThatIllegalStateException().isThrownBy(() -> DemoDataSeeder.check(environment))
				.withMessageContaining("atlas.demo-data.enabled")
				.withMessageContaining(profile);
		}
	}

	@Test
	void requiresTheLocalProfile() {
		MockEnvironment none = new MockEnvironment();
		assertThatIllegalStateException().isThrownBy(() -> DemoDataSeeder.check(none)).withMessageContaining("local");
		MockEnvironment other = new MockEnvironment();
		other.setActiveProfiles("perf");
		assertThatIllegalStateException().isThrownBy(() -> DemoDataSeeder.check(other));
	}

	@Test
	void allowsLocal() {
		MockEnvironment environment = new MockEnvironment();
		environment.setActiveProfiles("local");
		assertThatNoException().isThrownBy(() -> DemoDataSeeder.check(environment));
	}

}
