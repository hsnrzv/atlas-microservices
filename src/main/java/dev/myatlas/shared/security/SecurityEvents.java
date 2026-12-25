package dev.myatlas.shared.security;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.myatlas.shared.OwnerId;

/**
 * Security event logs of the web BFF (bff-session.md §2.7): never a token, code, name or email (§13.2), only the
 * owner ID and error codes. The event name is the message and {@code event.action}.
 */
final class SecurityEvents {

	static final String SIGN_IN_SUCCEEDED = "auth.sign-in.succeeded";

	static final String SIGN_IN_FAILED = "auth.sign-in.failed";

	static final String SIGNED_OUT = "auth.signed-out";

	static final String SESSION_EXPIRED = "auth.session.expired";

	private static final Pattern ERROR_CODE = Pattern.compile("[A-Za-z0-9_.-]{1,64}");

	private static final Pattern ENTRA_CODE = Pattern.compile("AADSTS\\d{1,10}");

	private static final Logger log = LoggerFactory.getLogger(SecurityEvents.class);

	private SecurityEvents() {
	}

	static void signInSucceeded(OwnerId owner) {
		log.atInfo().addKeyValue("event.action", SIGN_IN_SUCCEEDED).addKeyValue("atlas.owner_id", owner.toString())
			.log(SIGN_IN_SUCCEEDED);
	}

	/**
	 * @param errorCode the OAuth2 error code (kept only if it looks like one)
	 * @param description the provider's error description, of which only an Entra code such as {@code AADSTS7000222}
	 * is kept
	 */
	static void signInFailed(String authError, @Nullable String errorCode, @Nullable String description) {
		var event = log.atWarn().addKeyValue("event.action", SIGN_IN_FAILED).addKeyValue("atlas.auth_error", authError);
		if (errorCode != null && ERROR_CODE.matcher(errorCode).matches()) {
			event = event.addKeyValue("error.code", errorCode);
		}
		if (description != null) {
			Matcher entra = ENTRA_CODE.matcher(description);
			if (entra.find()) {
				event = event.addKeyValue("atlas.provider_error", entra.group());
			}
		}
		event.log(SIGN_IN_FAILED);
	}

	static void signedOut(@Nullable OwnerId owner) {
		var event = log.atInfo().addKeyValue("event.action", SIGNED_OUT);
		if (owner != null) {
			event = event.addKeyValue("atlas.owner_id", owner.toString());
		}
		event.log(SIGNED_OUT);
	}

	static void sessionExpired() {
		log.atInfo().addKeyValue("event.action", SESSION_EXPIRED).addKeyValue("atlas.reason", "absolute-timeout")
			.log(SESSION_EXPIRED);
	}

}
