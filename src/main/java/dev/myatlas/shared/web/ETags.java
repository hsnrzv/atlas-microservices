package dev.myatlas.shared.web;

import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;

/**
 * Strong {@code ETag: "<version>"} values and {@code If-Match} checks (API-CONTRACT §7): a missing header is
 * {@code 428 PRECONDITION_REQUIRED}, a stale one {@code 412 VERSION_CONFLICT} carrying the current ETag.
 */
public final class ETags {

	public static final String IF_MATCH = "If-Match";

	private ETags() {
	}

	public static String of(long version) {
		return "\"" + version + "\"";
	}

	/** Fails unless {@code ifMatch} lists the current version (or is {@code *}). */
	public static void requireMatch(String ifMatch, long currentVersion) {
		if (ifMatch == null || ifMatch.isBlank()) {
			throw AtlasException.of(ErrorCode.PRECONDITION_REQUIRED,
					"This request requires an If-Match header with the current ETag.");
		}
		if (!matches(ifMatch, currentVersion)) {
			throw new AtlasException(ErrorCode.VERSION_CONFLICT,
					"The resource was changed in the meantime; reload and retry.", null, of(currentVersion));
		}
	}

	/**
	 * For actions where {@code If-Match} is optional (API-CONTRACT §3): checks it only when the client sent one.
	 */
	public static void checkIfPresent(String ifMatch, long currentVersion) {
		if (ifMatch != null && !ifMatch.isBlank() && !matches(ifMatch, currentVersion)) {
			throw new AtlasException(ErrorCode.VERSION_CONFLICT,
					"The resource was changed in the meantime; reload and retry.", null, of(currentVersion));
		}
	}

	static boolean matches(String ifMatch, long currentVersion) {
		String current = of(currentVersion);
		for (String tag : ifMatch.split(",")) {
			String trimmed = tag.trim();
			if (trimmed.equals("*") || trimmed.equals(current)) {
				return true;
			}
		}
		return false;
	}

}
