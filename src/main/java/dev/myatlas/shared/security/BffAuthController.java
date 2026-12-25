package dev.myatlas.shared.security;

import java.net.URI;
import java.time.Duration;

import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;

/**
 * The SPA's entry points into sign-in and sign-up (bff-session.md §3.1): browser navigations answered with
 * {@code 302}, so they are left out of the OpenAPI document.
 */
@RestController
class BffAuthController {

	private static final AuthenticationTrustResolver TRUST = new AuthenticationTrustResolverImpl();

	private final ObjectProvider<ClientRegistrationRepository> client;

	private final Duration preLoginTimeout;

	BffAuthController(ObjectProvider<ClientRegistrationRepository> client, AtlasSecurityProperties atlasSecurity) {
		this.client = client;
		this.preLoginTimeout = atlasSecurity.session().preLoginTimeout();
	}

	@GetMapping("/api/auth/login")
	ResponseEntity<Void> login(@RequestParam(required = false) @Nullable String returnTo, HttpServletRequest request) {
		return start(returnTo, false, request);
	}

	@GetMapping("/api/auth/signup")
	ResponseEntity<Void> signup(@RequestParam(required = false) @Nullable String returnTo, HttpServletRequest request) {
		return start(returnTo, true, request);
	}

	private ResponseEntity<Void> start(@Nullable String returnTo, boolean signUp, HttpServletRequest request) {
		String target = ReturnTo.sanitize(returnTo);
		if (TRUST.isAuthenticated(SecurityContextHolder.getContext().getAuthentication())) {
			return redirect(target);
		}
		if (client.getIfAvailable() == null) {
			throw AtlasException.of(ErrorCode.RESOURCE_NOT_FOUND, "Sign-in is not configured on this stage.");
		}
		PreLoginSession.start(request, target, signUp, preLoginTimeout);
		return redirect(BffAuthorizationRequestResolver.BASE_URI + "/" + BffClientConfiguration.REGISTRATION_ID);
	}

	private static ResponseEntity<Void> redirect(String location) {
		return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(location)).build();
	}

}
