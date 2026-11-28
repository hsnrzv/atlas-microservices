package dev.myatlas;

import java.util.List;
import java.util.Map;

import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;

/**
 * Configures every Spring test context to validate {@link TestJwt} tokens (signature, audience, expiry) through Boot's
 * regular resource-server wiring, and enables the OpenAPI document. Boot ignores {@code public-key-location} when
 * {@code issuer-uri} is set (it would run OIDC discovery), so the issuer is checked by the validator bean in
 * {@link TestcontainersConfiguration} instead. Registered in
 * {@code META-INF/spring.factories}; the properties must exist before auto-configuration conditions are evaluated,
 * which a {@code DynamicPropertyRegistrar} bean would be too late for.
 */
class TestIdentityContextCustomizerFactory implements ContextCustomizerFactory {

	@Override
	public ContextCustomizer createContextCustomizer(Class<?> testClass,
			List<ContextConfigurationAttributes> configAttributes) {
		return new TestIdentityContextCustomizer();
	}

	private static final class TestIdentityContextCustomizer implements ContextCustomizer {

		@Override
		public void customizeContext(ConfigurableApplicationContext context,
				MergedContextConfiguration mergedConfig) {
			context.getEnvironment()
				.getPropertySources()
				.addFirst(new MapPropertySource("atlasTestIdentity", Map.of(
						"spring.security.oauth2.resourceserver.jwt.public-key-location",
						TestJwt.publicKeyFile().toUri().toString(),
						"spring.security.oauth2.resourceserver.jwt.audiences", TestJwt.AUDIENCE,
						"springdoc.api-docs.enabled", "true")));
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof TestIdentityContextCustomizer;
		}

		@Override
		public int hashCode() {
			return TestIdentityContextCustomizer.class.hashCode();
		}

	}

}
