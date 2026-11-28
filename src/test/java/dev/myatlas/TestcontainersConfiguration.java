package dev.myatlas;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Shared PostgreSQL container for integration tests (the test identity is configured by
 * {@link TestIdentityContextCustomizerFactory}). Declared as beans so that every test class
 * importing this configuration reuses the same container through Spring's test context cache.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	/** Keep in sync with {@code compose.yaml} and the infrastructure repository. */
	static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:18.6-alpine");

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(POSTGRES_IMAGE);
	}

	/** Production gets this check from {@code issuer-uri}; picked up by Boot as an additional JWT validator. */
	@Bean
	OAuth2TokenValidator<Jwt> testIssuerValidator() {
		return new JwtIssuerValidator(TestJwt.ISSUER);
	}

}
