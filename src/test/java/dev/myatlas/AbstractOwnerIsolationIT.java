package dev.myatlas;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.jayway.jsonpath.JsonPath;

import dev.myatlas.goals.GoalApiTest;
import dev.myatlas.shared.idempotency.IdempotencyExecutor;

/**
 * Owner-isolation matrix of one module (R-3, BE-3.81), kept in the module's own test class so that modules built in
 * parallel never edit the same security test (Phase 8). Owner A's resources are created once; every operation under
 * {@link #pathPrefix()} with a path variable is then called as a fresh owner B with owner A's ids and must answer
 * {@code 404 RESOURCE_NOT_FOUND} without changing {@link #stateOfA()}. {@link SecurityIT} keeps the {@code 401}
 * matrix for every operation in the snapshot; subclasses add their reference and collection checks as plain tests.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class AbstractOwnerIsolationIT extends GoalApiTest {

	private static final Path SNAPSHOT = Path.of("docs/api/openapi.json");

	/** Owner A's bearer token. */
	protected String tokenA;

	/** Owner A's resource ids by path-variable name, e.g. {@code skillId}. */
	protected Map<String, String> idsA;

	@BeforeAll
	void createOwnerA() {
		tokenA = TestJwt.newUser();
		token = tokenA;
		idsA = Map.copyOf(createOwnerAResources());
	}

	/** The module's path prefix, e.g. {@code /api/v1/career/}. */
	protected abstract String pathPrefix();

	/**
	 * Creates owner A's resources (the current token is owner A's) and returns their ids by path-variable name; every
	 * path variable under {@link #pathPrefix()} needs an entry.
	 */
	protected abstract Map<String, String> createOwnerAResources();

	/** Owner A's resources as stored (e.g. versions and counts), to show that a rejected request changed nothing. */
	protected abstract String stateOfA();

	/** A valid request body for the operation, so that the request fails on ownership and not on validation. */
	protected String body(String method, String path) {
		return "{}";
	}

	Stream<Arguments> ownerScopedOperations() throws IOException {
		Map<String, Map<String, Object>> paths = JsonPath.parse(Files.readString(SNAPSHOT)).read("$.paths");
		return paths.entrySet().stream()
			.filter(path -> path.getKey().startsWith(pathPrefix()) && path.getKey().contains("{"))
			.flatMap(path -> path.getValue().keySet().stream()
				.filter(method -> !"parameters".equals(method))
				.map(method -> Arguments.of(method.toUpperCase(), path.getKey())));
	}

	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("ownerScopedOperations")
	void anotherOwnersResourcesAreNotFound(String method, String path) {
		String before = stateOfA();
		MediaType type = "PATCH".equals(method) ? MediaType.valueOf("application/merge-patch+json")
				: MediaType.APPLICATION_JSON;
		RestTestClient.RequestHeadersSpec<?> request = http.method(HttpMethod.valueOf(method))
			.uri(expand(path, idsA))
			.headers(h -> {
				h.setBearerAuth(token);
				h.set(IF_MATCH, ifMatch(0));
				h.set(IdempotencyExecutor.HEADER, UUID.randomUUID().toString());
			})
			.contentType(type)
			.body(body(method, path));
		request.exchange()
			.expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("RESOURCE_NOT_FOUND");
		assertThat(stateOfA()).isEqualTo(before);
	}

	private static String expand(String template, Map<String, String> ids) {
		String uri = template;
		for (Map.Entry<String, String> id : ids.entrySet()) {
			uri = uri.replace("{" + id.getKey() + "}", id.getValue());
		}
		assertThat(uri).as("every path variable of %s has an id of owner A", template).doesNotContain("{");
		return uri;
	}

}
