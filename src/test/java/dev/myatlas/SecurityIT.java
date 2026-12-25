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
 * operation is covered: {@code 401} without or with an invalid token, {@code 404} for another owner's goal,
 * capacity and finance resources, and owner isolation of the singleton and read-model endpoints. Health, info and
 * the OpenAPI document stay public. Domain extensions (Phase 8) keep their owner-isolation matrix in their own
 * {@link AbstractOwnerIsolationIT} subclass (e.g. {@code CareerSecurityIT}); their {@code 401} checks stay here.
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
		String baselineItem = read(put("/api/v1/finance/baseline").header(IF_MATCH, ifMatch(0)).body("""
				{ "incomeSources": [ { "name": "Owner A salary", "kind": "EMPLOYMENT",
				    "money": { "amount": "3000", "currency": "EUR" }, "frequency": "MONTHLY", "basis": "NET",
				    "effectiveFrom": "2026-01-01" } ], "expenses": [], "savingPositions": [] }""")
			.exchange().expectStatus().isOk()).read("$.incomeSources[0].id");
		String impact = read(post("/api/v1/finance/goal-impacts").header(IdempotencyExecutor.HEADER, randomId())
			.body("""
					{ "goalId": "%s", "title": "Owner A fees", "category": "ONE_TIME_COST",
					  "money": { "amount": "1000", "currency": "EUR" }, "frequency": "ONE_TIME",
					  "effectiveFrom": { "date": "2027-01-01", "precision": "MONTH" } }""".formatted(goal))
			.exchange().expectStatus().isCreated()).read("$.id");
		String scenario = read(post("/api/v1/finance/scenarios").body("""
				{ "name": "Owner A scenario", "impactIds": ["%s"] }""".formatted(impact))
			.exchange().expectStatus().isCreated()).read("$.id");
		String snapshot = read(post("/api/v1/finance/projection-snapshots").body("""
				{ "scenarioId": "%s", "label": "Owner A snapshot" }""".formatted(scenario))
			.exchange().expectStatus().isCreated()).read("$.id");
		idsA = Map.ofEntries(Map.entry("goalId", goal), Map.entry("nodeId", task),
				Map.entry("dependencyId", dependency), Map.entry("linkId", link), Map.entry("noteId", note),
				Map.entry("otherGoalId", other), Map.entry("prerequisiteId", milestone),
				Map.entry("commitmentId", commitment), Map.entry("baselineItemId", baselineItem),
				Map.entry("impactId", impact), Map.entry("scenarioId", scenario), Map.entry("snapshotId", snapshot));
	}

	static Stream<Arguments> operations() throws IOException {
		Map<String, Map<String, Object>> paths = JsonPath.parse(Files.readString(SNAPSHOT)).read("$.paths");
		return paths.entrySet().stream()
			.flatMap(path -> path.getValue().keySet().stream()
				.filter(method -> !"parameters".equals(method))
				.map(method -> Arguments.of(method.toUpperCase(), path.getKey())));
	}

	static Stream<Arguments> unsafeOperations() throws IOException {
		return operations().filter(operation -> !"GET".equals(operation.get()[0]));
	}

	static Stream<Arguments> goalScopedOperations() throws IOException {
		return operations().filter(operation -> ((String) operation.get()[1]).contains("{goalId}"));
	}

	static Stream<Arguments> commitmentOperations() throws IOException {
		return operations().filter(operation -> ((String) operation.get()[1]).contains("{commitmentId}"));
	}

	static Stream<Arguments> financeOperations() throws IOException {
		return operations()
			.filter(operation -> ((String) operation.get()[1]).matches(".*\\{(impactId|scenarioId|snapshotId)}.*"));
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

	/**
	 * CSRF matrix (bff-session.md §2.5, §6): a session's write needs the {@code X-XSRF-TOKEN} header matching the
	 * {@code XSRF-TOKEN} cookie; neither a missing header nor a {@code _csrf} parameter is accepted.
	 */
	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("unsafeOperations")
	void everyUnsafeOperationOfASessionNeedsTheCsrfHeader(String method, String path) {
		String session = sessionCookie();
		String csrf = UUID.randomUUID().toString();
		String uri = path.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
		sessionRequest(method, uri, session + "; XSRF-TOKEN=" + csrf).exchange()
			.expectStatus().isForbidden()
			.expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
			.expectBody().jsonPath("$.code").isEqualTo("CSRF_REJECTED");
		sessionRequest(method, uri + "?_csrf=" + csrf, session + "; XSRF-TOKEN=" + csrf).exchange()
			.expectStatus().isForbidden();
		sessionRequest(method, uri, session + "; XSRF-TOKEN=" + csrf).header("X-XSRF-TOKEN", "other").exchange()
			.expectStatus().isForbidden();
		sessionRequest(method, uri, session + "; XSRF-TOKEN=" + csrf).header("X-XSRF-TOKEN", csrf).exchange()
			.expectStatus().value(status -> assertThat(status).isNotIn(401, 403));
	}

	@Test
	void aSessionReadsAndWritesAsItsOwnerAndGetsTheCsrfCookie() {
		String session = sessionCookie();
		http.get().uri("/api/v1/goals").header(HttpHeaders.COOKIE, session).exchange()
			.expectStatus().isOk()
			.expectHeader().value(HttpHeaders.SET_COOKIE, cookie -> assertThat(cookie)
				.startsWith("XSRF-TOKEN=").contains("Path=/", "SameSite=Lax").doesNotContain("HttpOnly"));
		String goal = read(http.post().uri("/api/v1/goals").header(HttpHeaders.COOKIE, session + "; XSRF-TOKEN=t")
			.header("X-XSRF-TOKEN", "t").contentType(MediaType.APPLICATION_JSON)
			.body("{ \"title\": \"Session goal\", \"primaryAreaKey\": \"HEALTH\" }")
			.exchange().expectStatus().isCreated()).read("$.id");
		assertThat(getJson("/api/v1/goals").<List<String>>read("$.content[*].id")).containsExactly(goal);
	}

	@Test
	void signInIsNotFoundWithoutAWebClientAndCreatesNoSession() {
		for (String entry : List.of("/api/auth/login", "/api/auth/signup", "/api/auth/oauth2/authorization/oidc")) {
			http.get().uri(entry).exchange()
				.expectStatus().isNotFound()
				.expectHeader().value(HttpHeaders.SET_COOKIE,
						cookie -> assertThat(cookie).doesNotStartWith(TestSessions.COOKIE));
		}
	}

	@Test
	void aWriteWithoutASessionIsUnauthenticatedNotACsrfFailure() {
		http.post().uri("/api/v1/goals").header(HttpHeaders.COOKIE, TestSessions.cookie("unknown-session"))
			.contentType(MediaType.APPLICATION_JSON).body("{}").exchange()
			.expectStatus().isUnauthorized()
			.expectBody().jsonPath("$.code").isEqualTo("UNAUTHENTICATED");
	}

	@Test
	void aBearerRequestNeedsNoCsrfTokenAndIgnoresASessionCookie() {
		String otherOwnersSession = TestSessions.signedIn(sessionRepository, "sub",
				Map.of("sub", "user-" + UUID.randomUUID()));
		http.put().uri("/api/v1/profile").headers(h -> h.setBearerAuth(tokenA))
			.header(HttpHeaders.COOKIE, otherOwnersSession).header(IF_MATCH, "\"0\"")
			.contentType(MediaType.APPLICATION_JSON).body("{}").exchange()
			.expectStatus().value(status -> assertThat(status).isNotIn(401, 403));
		http.get().uri("/api/v1/profile").headers(h -> h.setBearerAuth(tokenA))
			.header(HttpHeaders.COOKIE, otherOwnersSession).exchange()
			.expectStatus().isOk()
			.expectHeader().doesNotExist(HttpHeaders.SET_COOKIE)
			.expectBody().jsonPath("$.displayName").isEqualTo("Owner A");
	}

	@Test
	void theDevelopmentUserHeaderIsNoCsrfExemptionWhileTheDevelopmentIdentityIsOff() {
		http.post().uri("/api/v1/goals").header(HttpHeaders.COOKIE, sessionCookie())
			.header("X-Atlas-Dev-User", "e2e-user").contentType(MediaType.APPLICATION_JSON).body("{}").exchange()
			.expectStatus().isForbidden()
			.expectBody().jsonPath("$.code").isEqualTo("CSRF_REJECTED");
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

	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("financeOperations")
	void anotherOwnersFinanceResourcesAreNotFound(String method, String path) {
		String before = financeStateOfA();
		request(method, expand(path, idsA), path).exchange()
			.expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("RESOURCE_NOT_FOUND");
		assertThat(financeStateOfA()).isEqualTo(before);
	}

	@Test
	void referencesToAnotherOwnersFinanceResourcesAreNotFound() {
		String own = createGoal();
		String ownImpact = read(post("/api/v1/finance/goal-impacts").header(IdempotencyExecutor.HEADER, randomId())
			.body("""
					{ "goalId": "%s", "title": "Own", "category": "INCOME",
					  "money": { "amount": "10", "currency": "EUR" }, "frequency": "MONTHLY",
					  "effectiveFrom": { "date": "2027-01-01", "precision": "MONTH" } }""".formatted(own))
			.exchange().expectStatus().isCreated()).read("$.id");
		post("/api/v1/finance/goal-impacts").header(IdempotencyExecutor.HEADER, randomId()).body("""
				{ "goalId": "%s", "title": "Intruder", "category": "INCOME",
				  "money": { "amount": "10", "currency": "EUR" }, "frequency": "MONTHLY",
				  "effectiveFrom": { "date": "2027-01-01", "precision": "MONTH" } }""".formatted(idsA.get("goalId")))
			.exchange().expectStatus().isNotFound();
		post("/api/v1/finance/goal-impacts/{i}/realize", ownImpact).header(IdempotencyExecutor.HEADER, randomId())
			.header(IF_MATCH, ifMatch(0))
			.body("{ \"baselineItemId\": \"%s\" }".formatted(idsA.get("baselineItemId")))
			.exchange().expectStatus().isNotFound();
		post("/api/v1/finance/scenarios").body("""
				{ "name": "Intruder", "impactIds": ["%s"] }""".formatted(idsA.get("impactId")))
			.exchange().expectStatus().isNotFound();
		get("/api/v1/finance/projections?scenarioId=" + idsA.get("scenarioId")).exchange()
			.expectStatus().isNotFound();
		post("/api/v1/finance/projection-snapshots").body("{ \"scenarioId\": \"%s\" }"
			.formatted(idsA.get("scenarioId"))).exchange().expectStatus().isNotFound();
		assertThat(getJson("/api/v1/finance/projection-snapshots?scenarioId=" + idsA.get("scenarioId"))
			.<List<Object>>read("$.content")).isEmpty();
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
	void exportsOnlyShowTheOwnersData() {
		DocumentContext roadmap = getJson("/api/v1/exports/roadmap?goalId={g}&includeRewards=true&includeNotes=true"
				+ "&includeFinancialImpacts=true&detailLevel=DETAILED", idsA.get("goalId"));
		assertThat(roadmap.<List<Object>>read("$.goals")).isEmpty();
		assertThat(roadmap.<List<Object>>read("$.context.areas")).isEmpty();
		DocumentContext calendar = getJson("/api/v1/exports/calendar?goalId={g}&from=2027-06-01&to=2027-06-30"
				+ "&includeRewards=true", idsA.get("goalId"));
		assertThat(calendar.<List<Object>>read("$.months[*].entries[*]")).isEmpty();
		assertThat(calendar.read("$.context.timezone", String.class)).isEqualTo("UTC");
		assertThat(roadmap.jsonString() + calendar.jsonString()).doesNotContain("Owner A");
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
		DocumentContext baseline = getJson("/api/v1/finance/baseline");
		assertThat(baseline.<List<Object>>read("$.incomeSources")).isEmpty();
		assertThat(baseline.read("$.version", Integer.class)).isZero();
		assertThat(getJson("/api/v1/finance/goal-impacts").<List<Object>>read("$.content")).isEmpty();
		assertThat(getJson("/api/v1/finance/scenarios").<List<Object>>read("$.content")).isEmpty();
		assertThat(getJson("/api/v1/finance/projection-snapshots").<List<Object>>read("$.content")).isEmpty();
		DocumentContext projection = getJson("/api/v1/finance/projections?from=2027-01");
		assertThat(projection.<List<Object>>read("$.currencies")).isEmpty();
		assertThat(projection.<List<Object>>read("$.inputs")).isEmpty();
		assertThat(dashboard.read("$.moneySnapshot", Object.class)).isNull();
		assertThat(dashboard.read("$.timeCapacity", Object.class)).isNull();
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

	/** Owner A's impact, scenario and snapshot as stored, to show that a rejected request changed nothing. */
	private String financeStateOfA() {
		return jdbc.queryForObject("""
				select (select version || ':' || state from atlas.finance_goal_impact where id = ?::uuid)
				  || '|' || (select version from atlas.finance_scenario where id = ?::uuid)
				  || '|' || (select count(*) from atlas.finance_projection_snapshot where id = ?::uuid)""",
				String.class, idsA.get("impactId"), idsA.get("scenarioId"), idsA.get("snapshotId"));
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

	private RestTestClient.RequestBodySpec sessionRequest(String method, String uri, String cookies) {
		MediaType type = "PATCH".equals(method) ? MediaType.valueOf("application/merge-patch+json")
				: MediaType.APPLICATION_JSON;
		RestTestClient.RequestBodySpec spec = http.method(HttpMethod.valueOf(method)).uri(uri)
			.header(HttpHeaders.COOKIE, cookies)
			.header(IF_MATCH, ifMatch(0))
			.header(IdempotencyExecutor.HEADER, UUID.randomUUID().toString())
			.contentType(type);
		spec.body("{}");
		return spec;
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
			case "PUT /api/v1/finance/scenarios/{scenarioId}" -> "{ \"name\": \"Intruder\", \"impactIds\": [] }";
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
