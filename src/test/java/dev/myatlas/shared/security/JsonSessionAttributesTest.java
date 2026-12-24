package dev.myatlas.shared.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

class JsonSessionAttributesTest {

	private final JsonSessionAttributes json = new JsonSessionAttributes(getClass().getClassLoader());

	@Test
	void anOidcUserWithAUrlIssuerRoundTrips() throws Exception {
		Instant issuedAt = Instant.parse("2026-12-24T10:00:00Z");
		URL issuer = URI.create("https://issuer.test/v2.0").toURL();
		OidcIdToken idToken = new OidcIdToken("h.p.s", issuedAt, issuedAt.plusSeconds(3600),
				Map.of("iss", issuer, "oid", "object-1", "aud", List.of("client-1"), "iat", issuedAt));
		Set<GrantedAuthority> authorities = Set.of(new OidcUserAuthority(idToken, null, "oid"),
				new SimpleGrantedAuthority("SCOPE_openid"));
		SecurityContext context = new SecurityContextImpl(
				new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, idToken, "oid"), authorities, "oidc"));

		SecurityContext read = (SecurityContext) json.read(json.write(context));

		OidcUser user = (OidcUser) read.getAuthentication().getPrincipal();
		assertThat(user.getIssuer()).isEqualTo(issuer);
		assertThat(user.getName()).isEqualTo("object-1");
		assertThat(user.getAudience()).containsExactly("client-1");
		assertThat(user.getIssuedAt()).isEqualTo(issuedAt);
	}

	@Test
	void typesOutsideTheAllowListAreAbsent() {
		assertThat(json.read(bytes("[\"java.lang.ProcessBuilder\", {\"command\": [\"true\"]}]"))).isNull();
		assertThat(json.read(bytes("{\"@class\": \"java.io.File\", \"path\": \"/\"}"))).isNull();
	}

	@Test
	void malformedJsonIsAbsent() {
		assertThat(json.read(bytes("{not json"))).isNull();
	}

	@Test
	void plainValuesKeepTheirType() {
		assertThat(json.read(json.write("/goals/1"))).isEqualTo("/goals/1");
		assertThat(json.read(json.write(Boolean.TRUE))).isEqualTo(Boolean.TRUE);
	}

	private static byte[] bytes(String value) {
		return value.getBytes(StandardCharsets.UTF_8);
	}

}
