package dev.myatlas.shared.security;

import java.util.Arrays;
import java.util.List;

import org.springframework.core.env.Environment;

/** Refuses to start when the local identity is enabled together with a deployed profile (ADR-0005 §6). */
final class DevIdentityGuard {

	/** Deployed stages ({@code test}, {@code prod}) and the retired {@code dev}/{@code staging} names. */
	static final List<String> FORBIDDEN_PROFILES = List.of("test", "prod", "dev", "staging");

	private DevIdentityGuard() {
	}

	static void check(DevIdentityProperties properties, Environment environment) {
		if (!properties.enabled()) {
			return;
		}
		List<String> active = Arrays.stream(environment.getActiveProfiles())
			.filter(FORBIDDEN_PROFILES::contains)
			.toList();
		if (!active.isEmpty()) {
			throw new IllegalStateException("atlas.security.dev-identity.enabled must not be true with profile(s) "
					+ active + "; it is only allowed in 'local' and tests.");
		}
	}

}
