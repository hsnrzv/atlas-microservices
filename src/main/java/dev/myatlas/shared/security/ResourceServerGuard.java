package dev.myatlas.shared.security;

import java.util.List;

import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

/**
 * Refuses to start with an incomplete resource-server configuration (ADR-0005): without the local identity a token
 * provider is required, and a provider without an accepted audience would accept every token of the issuer (for
 * example tokens of other applications in the same tenant).
 */
final class ResourceServerGuard {

	static final String PREFIX = "spring.security.oauth2.resourceserver.jwt.";

	static final List<String> PROVIDER_PROPERTIES = List.of("issuer-uri", "jwk-set-uri", "public-key-location");

	private ResourceServerGuard() {
	}

	static boolean providerConfigured(Environment environment) {
		return PROVIDER_PROPERTIES.stream()
			.anyMatch(name -> StringUtils.hasText(environment.getProperty(PREFIX + name)));
	}

	static void check(DevIdentityProperties devIdentity, Environment environment) {
		if (!providerConfigured(environment)) {
			if (devIdentity.enabled()) {
				return;
			}
			throw new IllegalStateException("No JWT provider is configured: set "
					+ "SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI and _AUDIENCES (ADR-0005).");
		}
		boolean audience = Binder.get(environment)
			.bind(PREFIX + "audiences", Bindable.listOf(String.class))
			.orElse(List.of())
			.stream()
			.anyMatch(StringUtils::hasText);
		if (!audience) {
			throw new IllegalStateException("A JWT provider is configured without an accepted audience: set "
					+ "SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_AUDIENCES (ADR-0005).");
		}
	}

}
