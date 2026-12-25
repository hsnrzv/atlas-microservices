package dev.myatlas.shared.security;

import java.time.Clock;
import java.time.Duration;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

import dev.myatlas.shared.CurrentOwner;

/**
 * Two filter chains, chosen per request (bff-session.md §2.1):
 * <ol>
 * <li>{@code bearerApi}: {@code /api/**} with an {@code Authorization} header (except {@code /api/auth/**}) is an
 * OAuth2 resource server (ADR-0005): stateless, JWT validated for signature, issuer, audience and expiry by Boot's
 * {@code spring.security.oauth2.resourceserver.jwt.*} properties; {@code iss} and the configured subject claim
 * ({@link AtlasSecurityProperties#subjectClaim()}) are mandatory. A header cannot be forged across sites, so CSRF is
 * off, and a session cookie on the same request is ignored.</li>
 * <li>{@code browser}: everything else. The web BFF's session (Spring Session JDBC) or, in {@code local}, the
 * development identity authenticates; unsafe {@code /api/**} requests need the {@code X-XSRF-TOKEN} header.</li>
 * </ol>
 * Health, info and the OpenAPI document stay public. No scope is required yet; the {@code 403} handler is in place.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({ DevIdentityProperties.class, AtlasSecurityProperties.class })
class SecurityConfiguration {

	/** Endpoints of the sign-in flow itself: public, and never served by the bearer chain. */
	static final RequestMatcher AUTH = PathPatternRequestMatcher.pathPattern("/api/auth/**");

	/** The API that needs a signed-in user (a token or a session). */
	static final RequestMatcher SIGNED_IN_API = new AndRequestMatcher(PathPatternRequestMatcher.pathPattern("/api/**"),
			new NegatedRequestMatcher(AUTH));

	private static final RequestMatcher BEARER = new AndRequestMatcher(SIGNED_IN_API,
			request -> request.getHeader(HttpHeaders.AUTHORIZATION) != null);

	private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

	private static final RequestMatcher UNSAFE_API = new AndRequestMatcher(
			PathPatternRequestMatcher.pathPattern("/api/**"), request -> !SAFE_METHODS.contains(request.getMethod()));

	@Bean
	@Order(1)
	SecurityFilterChain bearerApi(HttpSecurity http, JsonMapper jsonMapper, DevIdentityProperties devIdentity,
			Environment environment) throws Exception {
		DevIdentityGuard.check(devIdentity, environment);
		ResourceServerGuard.check(devIdentity, environment);
		ProblemResponses problems = new ProblemResponses(jsonMapper);
		http.securityMatcher(BEARER)
			.csrf(csrf -> csrf.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.httpBasic(basic -> basic.disable())
			.formLogin(form -> form.disable())
			.requestCache(cache -> cache.disable())
			.anonymous(anonymous -> anonymous.disable())
			.authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
			.oauth2ResourceServer(server -> server.jwt(jwt -> {
			}).authenticationEntryPoint(problems).accessDeniedHandler(problems))
			.exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(problems)
				.accessDeniedHandler(problems));
		return http.build();
	}

	@Bean
	@Order(2)
	SecurityFilterChain browser(HttpSecurity http, JsonMapper jsonMapper, DevIdentityProperties devIdentity,
			AtlasSecurityProperties atlasSecurity, Environment environment, Clock clock, CurrentOwner currentOwner,
			ObjectProvider<ClientRegistrationRepository> client,
			ObjectProvider<OAuth2AuthorizedClientRepository> authorizedClients) throws Exception {
		BffGuard.check(environment, devIdentity);
		ProblemResponses problems = new ProblemResponses(jsonMapper);
		CookieCsrfTokenRepository csrfTokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
		csrfTokens.setCookiePath("/");
		csrfTokens.setCookieCustomizer(cookie -> cookie.sameSite("Lax"));
		http.csrf(csrf -> {
			csrf.csrfTokenRepository(csrfTokens)
				.csrfTokenRequestHandler(new HeaderOnlyCsrfTokenRequestHandler())
				.requireCsrfProtectionMatcher(UNSAFE_API);
			if (devIdentity.enabled()) {
				// Local e2e names its owner in this header; it is no ambient credential a foreign site could use.
				csrf.ignoringRequestMatchers(request -> request.getHeader(DevIdentityFilter.USER_HEADER) != null);
			}
		})
			.httpBasic(basic -> basic.disable())
			.formLogin(form -> form.disable())
			.requestCache(cache -> cache.disable())
			.authorizeHttpRequests(requests -> requests
				.requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
				.requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/error").permitAll()
				.requestMatchers(AUTH).permitAll()
				.requestMatchers(SIGNED_IN_API).authenticated()
				.anyRequest().permitAll())
			.exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(problems)
				.accessDeniedHandler(problems));
		http.addFilterBefore(new SessionLifetimeFilter(atlasSecurity.session().absoluteTimeout(), clock),
				SecurityContextHolderFilter.class);
		if (devIdentity.enabled()) {
			http.addFilterBefore(new DevIdentityFilter(devIdentity, atlasSecurity.subjectClaim(), clock),
					CsrfFilter.class);
		}
		ClientRegistrationRepository registrations = client.getIfAvailable();
		SignOutHandlers signOut = new SignOutHandlers(jsonMapper, csrfTokens, currentOwner, registrations);
		http.logout(logout -> logout
			.logoutRequestMatcher(PathPatternRequestMatcher.pathPattern(HttpMethod.POST, SignOutHandlers.LOGOUT_PATH))
			.addLogoutHandler(signOut)
			.logoutSuccessHandler(signOut));
		if (registrations != null) {
			Duration idleTimeout = environment.getProperty("spring.session.timeout", Duration.class,
					Duration.ofMinutes(30));
			SignInHandlers handlers = new SignInHandlers(currentOwner, idleTimeout);
			http.oauth2Login(login -> login.loginPage(SignInHandlers.SIGN_IN_PAGE)
				.clientRegistrationRepository(registrations)
				.authorizedClientRepository(authorizedClients.getObject())
				.authorizationEndpoint(endpoint -> endpoint.baseUri(BffAuthorizationRequestResolver.BASE_URI)
					.authorizationRequestResolver(new BffAuthorizationRequestResolver(registrations,
							atlasSecurity.session().preLoginTimeout())))
				.redirectionEndpoint(endpoint -> endpoint.baseUri("/api/auth/login/oauth2/code/*"))
				.userInfoEndpoint(userInfo -> userInfo.oidcUserService(
						new IdTokenUserService(atlasSecurity.subjectClaim())))
				.authenticationDetailsSource(request -> null)
				.successHandler(handlers)
				.failureHandler(handlers));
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
