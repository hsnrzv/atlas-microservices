package dev.myatlas.shared.security;

import java.net.URI;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Where the browser goes after sign-in (bff-session.md §3.1): only a relative SPA path, so the sign-in endpoints can
 * never be used as an open redirect. Anything else becomes {@code /}.
 */
final class ReturnTo {

	static final String DEFAULT = "/";

	static final int MAX_LENGTH = 512;

	private static final Pattern API = Pattern.compile("^/api([/?#].*)?$");

	private static final Logger log = LoggerFactory.getLogger(ReturnTo.class);

	private ReturnTo() {
	}

	static String sanitize(@Nullable String returnTo) {
		if (returnTo == null || returnTo.isEmpty()) {
			return DEFAULT;
		}
		if (!isRelativeSpaPath(returnTo)) {
			log.debug("returnTo rejected; using {}", DEFAULT);
			return DEFAULT;
		}
		return returnTo;
	}

	private static boolean isRelativeSpaPath(String path) {
		if (path.length() > MAX_LENGTH || !path.startsWith("/") || path.startsWith("//") || API.matcher(path).matches()) {
			return false;
		}
		for (int i = 0; i < path.length(); i++) {
			char c = path.charAt(i);
			if (c == '\\' || Character.isWhitespace(c) || Character.isSpaceChar(c) || Character.isISOControl(c)) {
				return false;
			}
		}
		try {
			URI uri = new URI(path);
			return uri.getScheme() == null && uri.getRawAuthority() == null;
		}
		catch (Exception ex) {
			return false;
		}
	}

}
