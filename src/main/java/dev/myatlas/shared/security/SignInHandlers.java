package dev.myatlas.shared.security;

import java.io.IOException;
import java.time.Duration;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.OwnerId;

/**
 * Where the callback sends the browser (bff-session.md §2.3 steps 5–6, §3.1): to {@code returnTo} after a sign-in,
 * and to the public sign-in page with an {@code authError} code otherwise, never to a {@code 401}, so the SPA cannot
 * loop between the provider and the app.
 */
final class SignInHandlers implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

	static final String SIGN_IN_PAGE = "/sign-in";

	static final String ACCESS_DENIED = "access_denied";

	static final String SIGN_IN_FAILED = "sign_in_failed";

	private final CurrentOwner currentOwner;

	private final Duration idleTimeout;

	SignInHandlers(CurrentOwner currentOwner, Duration idleTimeout) {
		this.currentOwner = currentOwner;
		this.idleTimeout = idleTimeout;
	}

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
			Authentication authentication) throws IOException {
		String returnTo = PreLoginSession.finish(request, idleTimeout);
		OwnerId owner = currentOwner.get();
		SecurityEvents.signInSucceeded(owner);
		response.sendRedirect(returnTo);
	}

	@Override
	public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException exception) throws IOException {
		OAuth2Error error = (exception instanceof OAuth2AuthenticationException oauth2) ? oauth2.getError() : null;
		String authError = (error != null && OAuth2ErrorCodes.ACCESS_DENIED.equals(error.getErrorCode()))
				? ACCESS_DENIED : SIGN_IN_FAILED;
		SecurityEvents.signInFailed(authError, (error != null) ? error.getErrorCode() : null,
				(error != null) ? error.getDescription() : null);
		response.sendRedirect(SIGN_IN_PAGE + "?authError=" + authError);
	}

}
