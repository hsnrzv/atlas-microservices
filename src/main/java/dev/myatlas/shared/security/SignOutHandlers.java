package dev.myatlas.shared.security;

import java.io.IOException;
import java.util.Collections;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

import dev.myatlas.shared.CurrentOwner;

/**
 * Sign-out (bff-session.md §2.6, §3.3): Spring Security invalidates the session, Spring Session deletes the row and
 * expires the session cookie, and this answers {@code 200 {"logoutUrl": …}} with a fresh {@code XSRF-TOKEN}. The URL
 * is the provider's {@code end_session_endpoint} with {@code id_token_hint}, {@code client_id} and
 * {@code post_logout_redirect_uri={baseUrl}/}; it is {@code null} without a provider session, so a repeated or
 * unauthenticated sign-out succeeds as well.
 */
final class SignOutHandlers implements LogoutHandler, LogoutSuccessHandler {

	static final String LOGOUT_PATH = "/api/auth/logout";

	private static final AuthenticationTrustResolver TRUST = new AuthenticationTrustResolverImpl();

	private final JsonMapper jsonMapper;

	private final CsrfTokenRepository csrfTokens;

	private final CurrentOwner currentOwner;

	private final @Nullable ClientRegistrationRepository registrations;

	private final @Nullable EndSessionUrl endSessionUrl;

	SignOutHandlers(JsonMapper jsonMapper, CsrfTokenRepository csrfTokens, CurrentOwner currentOwner,
			@Nullable ClientRegistrationRepository registrations) {
		this.jsonMapper = jsonMapper;
		this.csrfTokens = csrfTokens;
		this.currentOwner = currentOwner;
		this.registrations = registrations;
		this.endSessionUrl = (registrations != null) ? new EndSessionUrl(registrations) : null;
	}

	/** Runs before the session ends, while the owner is still known. */
	@Override
	public void logout(HttpServletRequest request, HttpServletResponse response,
			@Nullable Authentication authentication) {
		if (TRUST.isAuthenticated(authentication)) {
			SecurityEvents.signedOut(currentOwner.get());
		}
	}

	@Override
	public void onLogoutSuccess(HttpServletRequest request, HttpServletResponse response,
			@Nullable Authentication authentication) throws IOException {
		csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);
		response.setStatus(HttpServletResponse.SC_OK);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.getWriter()
			.write(jsonMapper.writeValueAsString(
					Collections.singletonMap("logoutUrl", logoutUrl(request, response, authentication))));
	}

	private @Nullable String logoutUrl(HttpServletRequest request, HttpServletResponse response,
			@Nullable Authentication authentication) {
		if (endSessionUrl == null || registrations == null
				|| !(authentication instanceof OAuth2AuthenticationToken token)) {
			return null;
		}
		ClientRegistration registration = registrations.findByRegistrationId(token.getAuthorizedClientRegistrationId());
		String url = endSessionUrl.determineTargetUrl(request, response, authentication);
		if (registration == null || url.startsWith("/")) {
			return null;
		}
		return UriComponentsBuilder.fromUriString(url)
			.queryParam("client_id", registration.getClientId())
			.build(true)
			.toUriString();
	}

	/**
	 * Spring Security's RP-initiated logout URL ({@code end_session_endpoint} from discovery); a relative URL means
	 * the provider or the session has none.
	 */
	private static final class EndSessionUrl extends OidcClientInitiatedLogoutSuccessHandler {

		EndSessionUrl(ClientRegistrationRepository registrations) {
			super(registrations);
			setPostLogoutRedirectUri("{baseUrl}/");
		}

		@Override
		public String determineTargetUrl(HttpServletRequest request, HttpServletResponse response,
				@Nullable Authentication authentication) {
			return super.determineTargetUrl(request, response, authentication);
		}

	}

}
