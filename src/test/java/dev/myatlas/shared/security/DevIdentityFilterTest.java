package dev.myatlas.shared.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class DevIdentityFilterTest {

	private static final Instant NOW = Instant.parse("2026-11-28T10:00:00Z");

	private final DevIdentityFilter filter = new DevIdentityFilter(
			new DevIdentityProperties(true, "urn:test", "dev-user"), Clock.fixed(NOW, ZoneOffset.UTC));

	@AfterEach
	void clear() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void authenticatesRequestsWithoutAuthorizationAsTheLocalIdentity() throws Exception {
		Authentication seen = run(new MockHttpServletRequest());
		assertThat(seen).isInstanceOf(JwtAuthenticationToken.class);
		JwtAuthenticationToken token = (JwtAuthenticationToken) seen;
		assertThat(token.getToken().getClaimAsString("iss")).isEqualTo("urn:test");
		assertThat(token.getToken().getSubject()).isEqualTo("dev-user");
		assertThat(token.getToken().getIssuedAt()).isEqualTo(NOW);
		assertThat(token.getToken().getExpiresAt()).isEqualTo(NOW.plusSeconds(3600));
	}

	@Test
	void leavesRequestsWithAuthorizationToTheResourceServer() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer token");
		assertThat(run(request)).isNull();
	}

	private Authentication run(MockHttpServletRequest request) throws Exception {
		AtomicReference<Authentication> seen = new AtomicReference<>();
		filter.doFilter(request, new MockHttpServletResponse(),
				(req, res) -> seen.set(SecurityContextHolder.getContext().getAuthentication()));
		return seen.get();
	}

}
