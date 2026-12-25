package dev.myatlas.shared.security;

import java.io.IOException;
import java.net.URI;
import java.util.List;

import dev.myatlas.shared.error.ErrorCode;
import dev.myatlas.shared.error.ProblemDetailsAdvice;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Problem Details for the security filter chains: {@code 401 UNAUTHENTICATED} with {@code WWW-Authenticate: Bearer}
 * and {@code 403 FORBIDDEN} instead of Spring Security's empty bodies (ADR-0005 §2). A rejected CSRF token gives
 * {@code 403 CSRF_REJECTED} (bff-session.md §2.5), unless nobody is signed in on a path that requires it: then the
 * missing session is the problem, and the SPA must sign in again rather than retry.
 */
class ProblemResponses implements AuthenticationEntryPoint, AccessDeniedHandler {

	private static final AuthenticationTrustResolver TRUST = new AuthenticationTrustResolverImpl();

	private final JsonMapper jsonMapper;

	ProblemResponses(JsonMapper jsonMapper) {
		this.jsonMapper = jsonMapper;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) throws IOException {
		response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
		write(request, response, ErrorCode.UNAUTHENTICATED, "Authentication is required.");
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException accessDeniedException) throws IOException {
		if (accessDeniedException instanceof CsrfException) {
			boolean signedIn = TRUST.isAuthenticated(SecurityContextHolder.getContext().getAuthentication());
			if (!signedIn && SecurityConfiguration.SIGNED_IN_API.matches(request)) {
				commence(request, response, new InsufficientAuthenticationException("No session"));
			}
			else {
				write(request, response, ErrorCode.CSRF_REJECTED,
						"The X-XSRF-TOKEN header is missing or does not match the XSRF-TOKEN cookie.");
			}
			return;
		}
		write(request, response, ErrorCode.FORBIDDEN, "Access to this resource is denied.");
	}

	private void write(HttpServletRequest request, HttpServletResponse response, ErrorCode code, String detail)
			throws IOException {
		ProblemDetail problem = ProblemDetailsAdvice.problem(code, detail, List.of());
		problem.setInstance(URI.create(request.getRequestURI()));
		response.setStatus(code.status().value());
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		jsonMapper.writeValue(response.getOutputStream(), problem);
	}

}
