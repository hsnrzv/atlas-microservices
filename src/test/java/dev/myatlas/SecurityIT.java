package dev.myatlas;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;

import dev.myatlas.goals.GoalApiTest;
import dev.myatlas.shared.idempotency.IdempotencyExecutor;

/**
 * Security matrix of the API (BE-3.03, BE-3.81), driven by the published OpenAPI snapshot so that every documented
 * operation is covered: {@code 401} without or with an invalid token, {@code 404} for another owner's goal
 * resources, and owner isolation of the singleton and read-model endpoints. Health, info and the OpenAPI document
 * stay public.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SecurityIT extends GoalApiTest {

	private static final Path SNAPSHOT = Path.of("docs/api/openapi.json");

	/** Owner A's resources, created once; every test runs as a fresh owner B. */
	private String tokenA;

	private Map<String, String> idsA;

	@BeforeAll
	void createOwnerAResources() {
		tokenA = TestJwt.newUser();
		token = tokenA;
		String goal = createGoal("""
				{ "title": "Owner A goal", "primaryAreaKey": "HEALTH", "status": "ACTIVE", "targetDate": {
				  "date": "2027-06-30", "precision": "DAY" } }""");
		String other = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "A milestone");
		String task = createNode(goal, milestone, "TASK", "A task");
		String dependency = read(post("/api/v1/goals/{g}/dependencies", goal).body("""
				{ "dependentNodeId": "%s", "prerequisiteNodeId": "%s" }""".formatted(task, createNode(goal, milestone,
				"TASK", "Prerequisite"))).exchange().expectStatus().isCreated()).read("$.id");
		String link = read(post("/api/v1/goals/{g}/links", goal).body("""
				{ "linkType": "SUPPORTS", "targetGoalId": "%s" }""".formatted(other))
			.exchange().expectStatus().isCreated()).read("$.id");
		String note = read(post("/api/v1/goals/{g}/notes", goal).body("{ \"body\": \"A note\" }")
			.exchange().expectStatus().isCreated()).read("$.id");
		put("/api/v1/goals/{g}/reward", goal).header(IF_MATCH, ifMatch(goalVersion(goal)))
			.body("{ \"description\": \"Owner A reward\" }").exchange().expectStatus().isOk();
		long profileVersion = ((Number) getJson("/api/v1/profile").read("$.version")).longValue();
		put("/api/v1/profile").header(IF_MATCH, ifMatch(profileVersion)).body("""
				{ "displayName": "Owner A", "preferences": { "locale": "de-DE", "timezone": "Europe/Berlin",
				  "currency": "EUR", "weekStart": "MONDAY", "measurementSystem": "METRIC", "theme": "DARK" } }""")
			.exchange().expectStatus().isOk();
		getJson("/api/v1/ikigai/areas");
		patch("/api/v1/ikigai/areas/{k}", "HEALTH").header(IF_MATCH, ifMatch(0)).body("{ \"label\": \"Owner A health\" }")
			.exchange().expectStatus().isOk();
		put("/api/v1/capacity/availability").header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [ { "effectiveFrom": "2026-01-05", "mode": "WEEKLY_TOTAL", "totalMinutes": 600 } ] }""")
			.exchange().expectStatus().isOk();
		put("/api/v1/capacity/plans/{g}", goal).header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [ { "nodeId": "%s", "minutesPerWeek": 180, "periodFrom": "2026-01-05" } ] }"""
			.formatted(task)).exchange().expectStatus().isOk();
		String commitment = read(post("/api/v1/capacity/commitments").body("""
				{ "title": "Owner A work", "recurrence": "WEEKLY", "minutes": 2400, "effectiveFrom": "2026-01-05" }""")
			.exchange().expectStatus().isCreated()).read("$.id");
		idsA = Map.of("goalId", goal, "nodeId", task, "dependencyId", dependency, "linkId", link, "noteId", note,
				"otherGoalId", other, "prerequisiteId", milestone, "commitmentId", commitment);
	}

	static Stream<Arguments> operations() throws IOException {
		Map<String, Map<String, Object>> paths = JsonPath.parse(Files.readString(SNAPSHOT)).read("$.paths");
		return paths.entrySet().stream()
			.flatMap(path -> path.getValue().keySet().stream()
				.filter(method -> !"parameters".equals(method))
				.map(method -> Arguments.of(method.toUpperCase(), path.getKey())));
	}

	static Stream<Arguments> goalScopedOperations() throws IOException {
		return operations().filter(operation -> ((String) operation.get()[1]).contains("{goalId}"));
	}

	static Stream<Arguments> commitmentOperations() throws IOException {
		return operations().filter(operation -> ((String) operation.get()[1]).contains("{commitmentId}"));
	}

	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("operations")
	void everyOperationRequiresAToken(String method, String path) {
		http.method(HttpMethod.valueOf(method)).uri(path.replaceAll("\\{[^}]+}", "CAREER"))
			.contentType(MediaType.APPLICATION_JSON)
			.body("{}")
			.exchange()
			.expectStatus().isUnauthorized()
			.expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
			.expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
			.expectBody().jsonPath("$.code").isEqualTo("UNAUTHENTICATED");
	}

	static Stream<Arguments> invalidTokens() {
		return Stream.of(
				Arguments.of("expired", TestJwt.builder().expiresAt(Instant.now().minusSeconds(120)).sign()),
				Arguments.of("wrong issuer", TestJwt.builder().issuer("https://evil.example").sign()),
				Arguments.of("wrong audience", TestJwt.builder().audience("another-api").sign()),
				Arguments.of("foreign signing key", TestJwt.builder().signedWithForeignKey().sign()),
				Arguments.of("malformed", "not-a-jwt"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("invalidTokens")
	void invalidTokensAreRejected(String reason, String invalidToken) {
		http.get().uri("/api/v1/goals").headers(h -> h.setBearerAuth(invalidToken)).exchange()
			.expectStatus().isUnauthorized()
			.expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
			.expectBody().jsonPath("$.code").isEqualTo("UNAUTHENTICATED");
	}

	@ParameterizedTest
	@ValueSource(strings = { "/actuator/health", "/actuator/info", "/v3/api-docs" })
	void operationalEndpointsArePublic(String path) {
		http.get().uri(path).exchange().expectStatus().isOk();
	}

	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("goalScopedOperations")
	void anotherOwnersGoalResourcesAreNotFound(String method, String path) {
		long versionBefore = versionOfGoalA();
		request(method, expand(path, idsA), path).exchange()
			.expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("RESOURCE_NOT_FOUND");
		assertThat(versionOfGoalA()).isEqualTo(versionBefore);
	}

	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("goalScopedOperations")
	void anotherOwnersSubResourcesAreNotFoundUnderOwnGoal(String method, String path) {
		if (!path.matches(".*\\{(nodeId|noteId|dependencyId|linkId)}.*")) {
			return;
		}
		Map<String, String> ids = new java.util.HashMap<>(idsA);
		ids.put("goalId", createGoal());
		request(method, expand(path, ids), path).exchange()
			.expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("RESOURCE_NOT_FOUND");
	}

	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("commitmentOperations")
	void anotherOwnersCommitmentsAreNotFound(String method, String path) {
		long versionBefore = versionOfCommitmentA();
		request(method, expand(path, idsA), path).exchange()
			.expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("RESOURCE_NOT_FOUND");
		assertThat(versionOfCommitmentA()).isEqualTo(versionBefore);
	}

	@Test
	void referencesToAnotherOwnersResourcesAreNotFound() {
		String own = createGoal();
		String ownNode = createNode(own, null, "TASK", "Own task");
		post("/api/v1/goals/{g}/links", own).body("""
				{ "linkType": "SUPPORTS", "targetGoalId": "%s" }""".formatted(idsA.get("goalId")))
			.exchange().expectStatus().isNotFound();
		post("/api/v1/goals/{g}/dependencies", own).body("""
				{ "dependentNodeId": "%s", "prerequisiteNodeId": "%s" }""".formatted(ownNode, idsA.get("nodeId")))
			.exchange().expectStatus().isNotFound();
		post("/api/v1/goals/{g}/nodes", own).body("""
				{ "parentId": "%s", "nodeType": "TASK", "title": "Child" }""".formatted(idsA.get("prerequisiteId")))
			.exchange().expectStatus().isNotFound();
	}

	@Test
	void collectionsAndReadModelsOnlyShowTheOwnersData() {
		assertThat(getJson("/api/v1/goals").<List<String>>read("$.content[*].id")).isEmpty();
		assertThat(getJson("/api/v1/timeline").<List<Object>>read("$.items")).isEmpty();
		assertThat(getJson("/api/v1/connections").<List<Object>>read("$")).isEmpty();
		DocumentContext rewards = getJson("/api/v1/rewards");
		assertThat(rewards.<List<Object>>read("$.rewards")).isEmpty();
		assertThat(rewards.<List<Object>>read("$.achievedWaypoints")).isEmpty();
		DocumentContext dashboard = getJson("/api/v1/dashboard");
		assertThat(dashboard.<List<Object>>read("$.activeGoals")).isEmpty();
		assertThat(dashboard.<List<Object>>read("$.upcomingDeadlines")).isEmpty();
		assertThat(dashboard.read("$.focus", Object.class)).isNull();
		DocumentContext availability = getJson("/api/v1/capacity/availability");
		assertThat(availability.<List<Object>>read("$.entries")).isEmpty();
		assertThat(availability.read("$.version", Integer.class)).isZero();
		assertThat(getJson("/api/v1/capacity/commitments").<List<Object>>read("$.content")).isEmpty();
		DocumentContext capacity = getJson("/api/v1/capacity/summary?weekOf=2026-01-05");
		assertThat((Object) capacity.read("$.availableMinutes")).isNull();
		assertThat(capacity.read("$.committedMinutes", Integer.class)).isZero();
		assertThat(capacity.read("$.plannedMinutes", Integer.class)).isZero();
		assertThat(capacity.<List<Object>>read("$.commitments")).isEmpty();
		assertThat(capacity.<List<Object>>read("$.plans")).isEmpty();
		assertThat(capacity.<List<Object>>read("$.unplannedEstimates")).isEmpty();
	}

	@Test
	void profileOnboardingAndIkigaiAreOwnerScoped() {
		DocumentContext profile = getJson("/api/v1/profile");
		assertThat(profile.read("$.displayName", String.class)).isNotEqualTo("Owner A");
		assertThat(profile.read("$.preferences.theme", String.class)).isNotEqualTo("DARK");
		assertThat(getJson("/api/v1/ikigai/areas").<List<String>>read("$[*].label")).doesNotContain("Owner A health");
		assertThat(getJson("/api/v1/onboarding").read("$.status", String.class)).isNotNull();
		assertThat(jdbc.queryForObject("select count(distinct id) from atlas.profile_app_user where subject = ?",
				Integer.class, subject)).isOne();
	}

	private long versionOfGoalA() {
		return ((Number) JsonPath.parse(http.get().uri("/api/v1/goals/{g}", idsA.get("goalId"))
			.headers(h -> h.setBearerAuth(tokenA))
			.exchange()
			.expectStatus().isOk()
			.expectBody(String.class).returnResult().getResponseBody()).read("$.version")).longValue();
	}

	private long versionOfCommitmentA() {
		return ((Number) JsonPath.parse(http.get().uri("/api/v1/capacity/commitments/{c}", idsA.get("commitmentId"))
			.headers(h -> h.setBearerAuth(tokenA))
			.exchange()
			.expectStatus().isOk()
			.expectBody(String.class).returnResult().getResponseBody()).read("$.version")).longValue();
	}

	private RestTestClient.RequestHeadersSpec<?> request(String method, String uri, String template) {
		MediaType type = "PATCH".equals(method) ? MediaType.valueOf("application/merge-patch+json")
				: MediaType.APPLICATION_JSON;
		return http.method(HttpMethod.valueOf(method)).uri(uri)
			.headers(h -> {
				h.setBearerAuth(token);
				h.set(IF_MATCH, ifMatch(0));
				h.set(IdempotencyExecutor.HEADER, UUID.randomUUID().toString());
			})
			.contentType(type)
			.body(body(method, template));
	}

	private String body(String method, String template) {
		return switch (method + " " + template.replaceFirst("^/api/v1/goals/\\{goalId}", "")) {
			case "POST /dependencies" -> """
					{ "dependentNodeId": "%s", "prerequisiteNodeId": "%s" }"""
				.formatted(idsA.get("nodeId"), idsA.get("prerequisiteId"));
			case "POST /links" -> """
					{ "linkType": "RELATED_TO", "targetGoalId": "%s" }""".formatted(idsA.get("otherGoalId"));
			case "POST /nodes" -> "{ \"nodeType\": \"TASK\", \"title\": \"Intruder\" }";
			case "POST /nodes/{nodeId}/lock-override" -> "{ \"reason\": \"Intruder\" }";
			case "PUT /reward", "PUT /nodes/{nodeId}/reward" -> "{ \"description\": \"Intruder\" }";
			case "PATCH /nodes/{nodeId}/unlock-condition" -> "{ \"unlockCondition\": \"ANY\" }";
			case "POST /notes" -> "{ \"body\": \"Intruder\" }";
			case "PUT /api/v1/capacity/plans/{goalId}" -> "{ \"entries\": [] }";
			default -> "{}";
		};
	}

	private static String expand(String template, Map<String, String> ids) {
		String uri = template;
		for (Map.Entry<String, String> id : ids.entrySet()) {
			uri = uri.replace("{" + id.getKey() + "}", id.getValue());
		}
		assertThat(uri).doesNotContain("{");
		return uri;
	}

}
