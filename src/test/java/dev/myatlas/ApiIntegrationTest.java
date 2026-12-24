package dev.myatlas;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.session.SessionRepository;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Base for API integration tests: full application on a random port against PostgreSQL 18, and a fresh owner
 * (a new token subject) for every test, so tests never see each other's data.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
public abstract class ApiIntegrationTest {

	@Autowired
	protected RestTestClient http;

	@Autowired
	protected JdbcTemplate jdbc;

	@Autowired
	protected SessionRepository<?> sessionRepository;

	/** Token subject and bearer token of this test's owner. */
	protected String subject;

	protected String token;

	@BeforeEach
	void newOwner() {
		subject = "user-" + UUID.randomUUID();
		token = TestJwt.forSubject(subject);
	}

	/** Internal id of this test's owner (exists after the first API request). */
	protected UUID ownerId() {
		return jdbc.queryForObject("select id from atlas.profile_app_user where subject = ?", UUID.class, subject);
	}

	/** A browser session of this test's owner (the BFF's state after sign-in), as a {@code Cookie} header value. */
	protected String sessionCookie() {
		return TestSessions.signedIn(sessionRepository, "sub", Map.of("sub", subject));
	}

	protected RestTestClient.RequestHeadersSpec<?> get(String uri, Object... vars) {
		return http.get().uri(uri, vars).headers(h -> h.setBearerAuth(token));
	}

	protected RestTestClient.RequestBodySpec post(String uri, Object... vars) {
		return http.post().uri(uri, vars).headers(h -> h.setBearerAuth(token)).contentType(MediaType.APPLICATION_JSON);
	}

	protected RestTestClient.RequestBodySpec put(String uri, Object... vars) {
		return http.put().uri(uri, vars).headers(h -> h.setBearerAuth(token)).contentType(MediaType.APPLICATION_JSON);
	}

	protected RestTestClient.RequestBodySpec patch(String uri, Object... vars) {
		return http.patch().uri(uri, vars)
			.headers(h -> h.setBearerAuth(token))
			.contentType(MediaType.valueOf("application/merge-patch+json"));
	}

	protected RestTestClient.RequestHeadersSpec<?> delete(String uri, Object... vars) {
		return http.delete().uri(uri, vars).headers(h -> h.setBearerAuth(token));
	}

	protected static String ifMatch(long version) {
		return "\"" + version + "\"";
	}

	protected static final String IF_MATCH = HttpHeaders.IF_MATCH;

}
