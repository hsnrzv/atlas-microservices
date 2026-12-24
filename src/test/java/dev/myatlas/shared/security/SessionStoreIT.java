package dev.myatlas.shared.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.core.endpoint.PkceParameterNames;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;

import dev.myatlas.ApiIntegrationTest;

/**
 * The session store on the Flyway tables (BE-9.00 framework check, BE-9.02): what the BFF keeps in a session
 * round-trips through {@code jsonb}, unreadable attributes are absent instead of failing, and expired rows are
 * cleaned up.
 */
class SessionStoreIT extends ApiIntegrationTest {

	private static final String AUTHORIZATION_REQUEST = "org.springframework.security.oauth2.client.web."
			+ "HttpSessionOAuth2AuthorizationRequestRepository.AUTHORIZATION_REQUEST";

	private JdbcIndexedSessionRepository repository;

	private SessionRepository<Session> sessions;

	@Autowired
	@SuppressWarnings({ "unchecked", "rawtypes" })
	void sessions(JdbcIndexedSessionRepository repository) {
		this.repository = repository;
		this.sessions = (SessionRepository) repository;
	}

	@Test
	void theSignedInSecurityContextRoundTripsAsJson() throws Exception {
		Instant issuedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
		Map<String, Object> claims = new LinkedHashMap<>();
		claims.put("iss", URI.create("https://issuer.test/v2.0").toURL());
		claims.put("sub", "pairwise-1");
		claims.put("oid", "object-1");
		claims.put("aud", List.of("client-1"));
		claims.put("name", "Mara");
		claims.put("nonce", "nonce-1");
		claims.put("iat", issuedAt);
		claims.put("exp", issuedAt.plusSeconds(3600));
		OidcIdToken idToken = new OidcIdToken("header.payload.signature", issuedAt, issuedAt.plusSeconds(3600), claims);
		Set<GrantedAuthority> authorities = Set.of(new OidcUserAuthority(idToken, null, "oid"),
				new SimpleGrantedAuthority("SCOPE_openid"), FactorGrantedAuthority.fromAuthority("FACTOR_AUTHORIZATION_CODE"));
		OAuth2AuthenticationToken authentication = new OAuth2AuthenticationToken(
				new DefaultOidcUser(authorities, idToken, "oid"), authorities, "oidc");

		Session session = sessions.createSession();
		session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
				new SecurityContextImpl(authentication));
		session.setAttribute("returnTo", "/goals/1");
		sessions.save(session);

		assertThat(jdbc.queryForObject("select principal_name from atlas.spring_session where session_id = ?",
				String.class, session.getId())).isEqualTo("object-1");
		assertThat(jdbc.queryForList("""
				select jsonb_typeof(a.attribute_bytes) from atlas.spring_session_attributes a
				join atlas.spring_session s on s.primary_id = a.session_primary_id where s.session_id = ?""",
				String.class, session.getId())).containsOnly("object", "string");

		SecurityContext read = sessions.findById(session.getId())
			.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
		OAuth2AuthenticationToken restored = (OAuth2AuthenticationToken) read.getAuthentication();
		OidcUser user = (OidcUser) restored.getPrincipal();
		assertThat(restored.getName()).isEqualTo("object-1");
		assertThat(restored.getAuthorizedClientRegistrationId()).isEqualTo("oidc");
		assertThat(restored.isAuthenticated()).isTrue();
		assertThat(restored.getAuthorities()).extracting(GrantedAuthority::getAuthority)
			.containsExactlyInAnyOrderElementsOf(authorities.stream().map(GrantedAuthority::getAuthority).toList());
		assertThat(user.getIdToken().getTokenValue()).isEqualTo("header.payload.signature");
		assertThat(user.getIssuer().toString()).isEqualTo("https://issuer.test/v2.0");
		assertThat(user.getClaimAsString("oid")).isEqualTo("object-1");
		assertThat(user.getFullName()).isEqualTo("Mara");
		assertThat(user.getIssuedAt()).isEqualTo(issuedAt);
		assertThat(user.getExpiresAt()).isEqualTo(issuedAt.plusSeconds(3600));
		assertThat(user.getAudience()).containsExactly("client-1");
		assertThat(sessions.findById(session.getId()).<String>getAttribute("returnTo")).isEqualTo("/goals/1");
	}

	@Test
	void theAuthorizationRequestRoundTripsAsJson() {
		OAuth2AuthorizationRequest request = OAuth2AuthorizationRequest.authorizationCode()
			.authorizationUri("https://issuer.test/authorize")
			.clientId("client-1")
			.redirectUri("https://app.test/api/auth/login/oauth2/code/oidc")
			.scopes(Set.of("openid", "profile"))
			.state("state-1")
			.additionalParameters(Map.of(PkceParameterNames.CODE_CHALLENGE, "challenge",
					PkceParameterNames.CODE_CHALLENGE_METHOD, "S256", OidcParameterNames.NONCE, "hashed-nonce",
					"prompt", "create"))
			.attributes(Map.of(OAuth2ParameterNames.REGISTRATION_ID, "oidc", PkceParameterNames.CODE_VERIFIER,
					"verifier", OidcParameterNames.NONCE, "nonce-1"))
			.authorizationRequestUri("https://issuer.test/authorize?client_id=client-1")
			.build();
		Session session = sessions.createSession();
		session.setAttribute(AUTHORIZATION_REQUEST, request);
		sessions.save(session);

		OAuth2AuthorizationRequest restored = sessions.findById(session.getId()).getAttribute(AUTHORIZATION_REQUEST);
		assertThat(restored).usingRecursiveComparison().isEqualTo(request);
	}

	@Test
	void anUnreadableAttributeIsAbsent() {
		Session session = sessions.createSession();
		session.setAttribute("returnTo", "/goals/1");
		session.setAttribute("other", "kept");
		sessions.save(session);
		jdbc.update("""
				update atlas.spring_session_attributes set attribute_bytes = ?::jsonb
				where attribute_name = 'returnTo' and session_primary_id =
				  (select primary_id from atlas.spring_session where session_id = ?)""",
				"[\"java.lang.ProcessBuilder\", {\"command\": [\"true\"]}]", session.getId());

		Session read = sessions.findById(session.getId());
		assertThat(read.<Object>getAttribute("returnTo")).isNull();
		assertThat(read.<String>getAttribute("other")).isEqualTo("kept");
	}

	@Test
	void expiredSessionsAreCleanedUp() {
		Session expired = sessions.createSession();
		Session active = sessions.createSession();
		sessions.save(expired);
		sessions.save(active);
		jdbc.update("update atlas.spring_session set expiry_time = 0 where session_id = ?", expired.getId());

		repository.cleanUpExpiredSessions();

		assertThat(jdbc.queryForList("select session_id from atlas.spring_session where session_id in (?, ?)",
				String.class, expired.getId(), active.getId())).containsExactly(active.getId());
	}

}
