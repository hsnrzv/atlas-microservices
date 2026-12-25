package dev.myatlas;

import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;

/**
 * Signed-in browser sessions without running the sign-in flow: the security context the BFF stores after a
 * successful sign-in, written straight into the session store.
 */
public final class TestSessions {

	/** The session cookie (bff-session.md §3.4). */
	public static final String COOKIE = "__Host-atlas-session";

	private TestSessions() {
	}

	/**
	 * Stores a session whose ID token carries {@link TestJwt#ISSUER}, the given claims and a {@code sub} defaulting to
	 * the name attribute's value.
	 * @return the {@code Cookie} header value that sends the session
	 */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	public static String signedIn(SessionRepository<?> repository, String nameAttribute, Map<String, Object> claims) {
		Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
		Map<String, Object> all = new LinkedHashMap<>();
		all.put("iss", issuer());
		all.put("sub", claims.get(nameAttribute));
		all.put("aud", List.of("atlas-web"));
		all.put("iat", now);
		all.put("exp", now.plusSeconds(3600));
		all.putAll(claims);
		OidcIdToken idToken = new OidcIdToken("id-token-" + now.toEpochMilli(), now, now.plusSeconds(3600), all);
		Set<GrantedAuthority> authorities = Set.of(new OidcUserAuthority(idToken, null, nameAttribute),
				new SimpleGrantedAuthority("SCOPE_openid"));
		OAuth2AuthenticationToken authentication = new OAuth2AuthenticationToken(
				new DefaultOidcUser(authorities, idToken, nameAttribute), authorities, "oidc");
		SessionRepository<Session> sessions = (SessionRepository) repository;
		Session session = sessions.createSession();
		session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
				new SecurityContextImpl(authentication));
		sessions.save(session);
		return cookie(session.getId());
	}

	/** The {@code Cookie} header value for a session ID (Spring Session encodes it in Base64). */
	public static String cookie(String sessionId) {
		return COOKIE + "=" + Base64.getEncoder().encodeToString(sessionId.getBytes(StandardCharsets.UTF_8));
	}

	private static Object issuer() {
		try {
			return URI.create(TestJwt.ISSUER).toURL();
		}
		catch (MalformedURLException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
