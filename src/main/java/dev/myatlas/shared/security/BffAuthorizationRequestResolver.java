package dev.myatlas.shared.security;

import java.time.Duration;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/**
 * Builds the authorization request (bff-session.md §2.3 step 3): always with PKCE S256, which Spring Security applies
 * by itself only to public clients, and with {@code prompt=create} when the user asked to sign up (§2.9). A session
 * that starts here directly gets the short pre-login timeout as well.
 */
final class BffAuthorizationRequestResolver implements OAuth2AuthorizationRequestResolver {

	static final String BASE_URI = "/api/auth/oauth2/authorization";

	private final DefaultOAuth2AuthorizationRequestResolver signIn;

	private final DefaultOAuth2AuthorizationRequestResolver signUp;

	private final Duration preLoginTimeout;

	BffAuthorizationRequestResolver(ClientRegistrationRepository registrations, Duration preLoginTimeout) {
		this.preLoginTimeout = preLoginTimeout;
		this.signIn = new DefaultOAuth2AuthorizationRequestResolver(registrations, BASE_URI);
		this.signIn.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
		this.signUp = new DefaultOAuth2AuthorizationRequestResolver(registrations, BASE_URI);
		this.signUp.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce()
			.andThen(builder -> builder.additionalParameters(parameters -> parameters.put("prompt", "create"))));
	}

	@Override
	public @Nullable OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
		return started(request, resolver(request).resolve(request));
	}

	@Override
	public @Nullable OAuth2AuthorizationRequest resolve(HttpServletRequest request, String clientRegistrationId) {
		return started(request, resolver(request).resolve(request, clientRegistrationId));
	}

	private DefaultOAuth2AuthorizationRequestResolver resolver(HttpServletRequest request) {
		return PreLoginSession.signUp(request) ? signUp : signIn;
	}

	private @Nullable OAuth2AuthorizationRequest started(HttpServletRequest request,
			@Nullable OAuth2AuthorizationRequest authorizationRequest) {
		if (authorizationRequest != null) {
			HttpSession session = request.getSession();
			if (session.isNew()) {
				session.setMaxInactiveInterval((int) preLoginTimeout.toSeconds());
			}
		}
		return authorizationRequest;
	}

}
