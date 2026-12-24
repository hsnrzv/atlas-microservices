package dev.myatlas.shared.security;

import java.time.Clock;

import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

/**
 * OAuth2 resource server for {@code /api/**} (ADR-0005): stateless, JWT validated for signature, issuer, audience
 * and expiry by Boot's {@code spring.security.oauth2.resourceserver.jwt.*} properties; {@code iss} and the configured
 * subject claim ({@link AtlasSecurityProperties#subjectClaim()}) are mandatory. Health, info and the OpenAPI document stay public. No scope is required yet: the single owner
 * scope arrives with the provider choice (ADR-0005 §2, Phase 9); the {@code 403} handler is already in place.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({ DevIdentityProperties.class, AtlasSecurityProperties.class })
class SecurityConfiguration {

	@Bean
	SecurityFilterChain apiSecurity(HttpSecurity http, JsonMapper jsonMapper, DevIdentityProperties devIdentity,
			AtlasSecurityProperties atlasSecurity, Environment environment, Clock clock) throws Exception {
		DevIdentityGuard.check(devIdentity, environment);
		ResourceServerGuard.check(devIdentity, environment);
		ProblemResponses problems = new ProblemResponses(jsonMapper);
		http.csrf(csrf -> csrf.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.httpBasic(basic -> basic.disable())
			.formLogin(form -> form.disable())
			.logout(logout -> logout.disable())
			.requestCache(cache -> cache.disable())
			.authorizeHttpRequests(requests -> requests
				.requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
				.requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/error").permitAll()
				.requestMatchers("/api/**").authenticated()
				.anyRequest().permitAll())
			.oauth2ResourceServer(server -> server.jwt(jwt -> {
			}).authenticationEntryPoint(problems).accessDeniedHandler(problems))
			.exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(problems)
				.accessDeniedHandler(problems));
		if (devIdentity.enabled()) {
			http.addFilterBefore(new DevIdentityFilter(devIdentity, atlasSecurity.subjectClaim(), clock), BearerTokenAuthenticationFilter.class);
		}
		return http.build();
	}

	/** Every token must carry the subject claim; Boot adds these validators to its decoder. */
	@Bean
	OAuth2TokenValidator<Jwt> subjectRequired(AtlasSecurityProperties atlasSecurity) {
		return new JwtClaimValidator<Object>(atlasSecurity.subjectClaim(),
				subject -> subject != null && StringUtils.hasText(subject.toString()));
	}

	@Bean
	OAuth2TokenValidator<Jwt> issuerRequired() {
		return new JwtClaimValidator<Object>(JwtClaimNames.ISS, issuer -> issuer != null);
	}

	/**
	 * With only the local identity and no provider configured, bearer tokens are rejected instead of failing the
	 * start-up for a missing {@link JwtDecoder} (ADR-0005 §2 spike S-6).
	 */
	@Bean
	@Conditional(LocalIdentityWithoutProvider.class)
	JwtDecoder rejectingJwtDecoder() {
		return token -> {
			throw new BadJwtException("No identity provider is configured; only the local identity is available.");
		};
	}

	static final class LocalIdentityWithoutProvider extends SpringBootCondition {

		@Override
		public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
			Environment environment = context.getEnvironment();
			boolean enabled = environment.getProperty("atlas.security.dev-identity.enabled", Boolean.class, false);
			boolean provider = ResourceServerGuard.providerConfigured(environment);
			return (enabled && !provider) ? ConditionOutcome.match("local identity without provider")
					: ConditionOutcome.noMatch("provider configured or local identity disabled");
		}

	}

}
