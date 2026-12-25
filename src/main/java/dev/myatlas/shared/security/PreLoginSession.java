package dev.myatlas.shared.security;

import java.time.Duration;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.jspecify.annotations.Nullable;

/**
 * The short session that carries a sign-in from {@code /api/auth/login} to the callback (bff-session.md §2.3 step 2,
 * §2.7): where to return, whether the user asked to sign up, and Spring Security's authorization request.
 */
final class PreLoginSession {

	static final String RETURN_TO = "atlas.sign-in.return-to";

	static final String SIGN_UP = "atlas.sign-in.sign-up";

	private PreLoginSession() {
	}

	static void start(HttpServletRequest request, String returnTo, boolean signUp, Duration timeout) {
		HttpSession session = request.getSession();
		session.setAttribute(RETURN_TO, returnTo);
		session.setAttribute(SIGN_UP, signUp);
		session.setMaxInactiveInterval((int) timeout.toSeconds());
	}

	static boolean signUp(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		return session != null && Boolean.TRUE.equals(session.getAttribute(SIGN_UP));
	}

	/** Ends the pre-login part of the session: the normal idle timeout applies again. */
	static String finish(HttpServletRequest request, Duration idleTimeout) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return ReturnTo.DEFAULT;
		}
		@Nullable Object returnTo = session.getAttribute(RETURN_TO);
		session.removeAttribute(RETURN_TO);
		session.removeAttribute(SIGN_UP);
		session.setMaxInactiveInterval((int) idleTimeout.toSeconds());
		return ReturnTo.sanitize((returnTo instanceof String path) ? path : null);
	}

}
