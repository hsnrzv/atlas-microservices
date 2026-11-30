package dev.myatlas.goals.application;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class DemoDataSeederTest {

	@Test
	void refusesProduction() {
		MockEnvironment environment = new MockEnvironment();
		environment.setActiveProfiles("staging", "prod");
		assertThatIllegalStateException().isThrownBy(() -> DemoDataSeeder.check(environment))
			.withMessageContaining("atlas.demo-data.enabled")
			.withMessageContaining("prod");
	}

	@Test
	void allowsOtherProfiles() {
		for (String profile : new String[] { "local", "dev", "staging" }) {
			MockEnvironment environment = new MockEnvironment();
			environment.setActiveProfiles(profile);
			assertThatNoException().isThrownBy(() -> DemoDataSeeder.check(environment));
		}
	}

}
