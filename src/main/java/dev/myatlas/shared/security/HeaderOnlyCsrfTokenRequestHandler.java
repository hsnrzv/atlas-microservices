package dev.myatlas.shared.security;

import java.util.function.Supplier;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.Nullable;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;

/**
 * Accepts the CSRF token only from the {@code X-XSRF-TOKEN} header, never from a {@code _csrf} form parameter
 * (bff-session.md §2.5, BFF-5): a page on a sibling subdomain may plant an {@code XSRF-TOKEN} cookie and submit a
 * form, but it cannot set the header. The token is loaded on every request, so the first response sets the cookie.
 */
final class HeaderOnlyCsrfTokenRequestHandler implements CsrfTokenRequestHandler {

	private final XorCsrfTokenRequestAttributeHandler masked = new XorCsrfTokenRequestAttributeHandler();

	HeaderOnlyCsrfTokenRequestHandler() {
		masked.setCsrfRequestAttributeName(null);
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> csrfToken) {
		masked.handle(request, response, csrfToken);
	}

	@Override
	public @Nullable String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
		return request.getHeader(csrfToken.getHeaderName());
	}

}
