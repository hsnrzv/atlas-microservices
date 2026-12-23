package dev.myatlas.freelance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

/** Freelance API (API-CONTRACT §9.13, BE-8.31…BE-8.36). */
class FreelanceIT extends GoalApiTest {

	private static final String PROFILE = "/api/v1/freelance/profile";

	private static final String PROJECTS = "/api/v1/freelance/projects";

	private static final String PROJECT = PROJECTS + "/{id}";

	// BE-8.31 profile

	@Test
	void profileIsEmptyWithVersionZeroBeforeTheFirstWrite() {
		get(PROFILE).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("""
					{ "targetMonthlyIncome": null, "targetDate": null, "desiredProjectCount": null,
					  "desiredProjectTypes": null, "goalId": null, "nodeId": null, "notes": null, "version": 0 }""");
	}

	@Test
	void putReplacesTheProfileWithIfMatch() {
		String goal = createGoal();
		String node = createNode(goal, null, "MILESTONE", "First client");
		String body = """
				{ "targetMonthlyIncome": { "amount": "1500", "currency": "EUR" }, "targetDate": "2027-12-31",
				  "desiredProjectCount": 2, "desiredProjectTypes": " Web apps ", "goalId": "%s", "nodeId": "%s",
				  "notes": " " }""".formatted(goal, node);
		put(PROFILE).body(body).exchange()
			.expectStatus().isEqualTo(428)
			.expectBody().jsonPath("$.code").isEqualTo("PRECONDITION_REQUIRED");
		put(PROFILE).header(IF_MATCH, ifMatch(0)).body(body).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().json("""
					{ "targetMonthlyIncome": { "amount": "1500.00", "currency": "EUR" }, "targetDate": "2027-12-31",
					  "desiredProjectCount": 2, "desiredProjectTypes": "Web apps", "goalId": "%s", "nodeId": "%s",
					  "notes": null, "version": 1 }""".formatted(goal, node));
		get(PROFILE).exchange().expectHeader().valueEquals("ETag", "\"1\"");
		put(PROFILE).header(IF_MATCH, ifMatch(0)).body("{}").exchange().expectStatus().isEqualTo(412);
		put(PROFILE).header(IF_MATCH, ifMatch(1)).body("{ \"goalId\": \"%s\" }".formatted(randomId())).exchange()
			.expectStatus().isNotFound();
		put(PROFILE).header(IF_MATCH, ifMatch(1)).body("{ \"nodeId\": \"%s\" }".formatted(node)).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("goalId");
		put(PROFILE).header(IF_MATCH, ifMatch(1)).body("{}").exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"targetMonthlyIncome\": null, \"goalId\": null, \"version\": 2 }");
	}

	@Test
	void invalidProfilesAreRejected() {
		assertProfileError("{ \"desiredProjectCount\": 0 }", "desiredProjectCount", "Min");
		assertProfileError("{ \"desiredProjectCount\": 101 }", "desiredProjectCount", "Max");
		assertProfileError("{ \"targetMonthlyIncome\": { \"amount\": \"-1\", \"currency\": \"EUR\" } }",
				"targetMonthlyIncome.amount", "Min");
		assertProfileError("{ \"targetMonthlyIncome\": { \"amount\": \"1.001\", \"currency\": \"EUR\" } }",
				"targetMonthlyIncome.amount", "Scale");
		assertProfileError("{ \"desiredProjectTypes\": \"%s\" }".formatted("x".repeat(501)), "desiredProjectTypes",
				"Size");
		String archived = createGoal();
		post("/api/v1/goals/{id}/archive", archived).exchange().expectStatus().isOk();
		put(PROFILE).header(IF_MATCH, ifMatch(0)).body("{ \"goalId\": \"%s\" }".formatted(archived)).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
	}

	// BE-8.32 projects

	@Test
	void projectLifecycleFromLeadToCompleted() {
		String goal = createGoal();
		String node = createNode(goal, null, "MILESTONE", "Launch");
		String project = id(read(post(PROJECTS).body("""
				{ "name": " Shop relaunch ", "clientLabel": "Bakery", "kind": "web app",
				  "estimatedValue": { "amount": "4000", "currency": "EUR" }, "expectedStart": "2026-03-01",
				  "expectedEnd": "2026-06-30", "goalId": "%s", "nodeId": "%s", "notes": "" }"""
			.formatted(goal, node)).exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")));
		get(PROJECT, project).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("""
					{ "name": "Shop relaunch", "clientLabel": "Bakery", "kind": "web app", "stage": "LEAD",
					  "closedOn": null, "estimatedValue": { "amount": "4000.00", "currency": "EUR" },
					  "expectedStart": "2026-03-01", "expectedEnd": "2026-06-30", "goalId": "%s", "nodeId": "%s",
					  "notes": null, "version": 0 }""".formatted(goal, node));
		String completed = """
				{ "name": "Shop relaunch", "stage": "COMPLETED", "closedOn": "2026-01-31", "goalId": "%s" }"""
			.formatted(goal);
		put(PROJECT, project).body(completed).exchange().expectStatus().isEqualTo(428);
		put(PROJECT, project).header(IF_MATCH, ifMatch(0)).body(completed).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().json("""
					{ "stage": "COMPLETED", "closedOn": "2026-01-31", "clientLabel": null, "estimatedValue": null,
					  "goalId": "%s", "nodeId": null, "version": 1 }""".formatted(goal));
		put(PROJECT, project).header(IF_MATCH, ifMatch(0)).body(completed).exchange().expectStatus().isEqualTo(412);
		delete(PROJECT, project).exchange().expectStatus().isEqualTo(428);
		delete(PROJECT, project).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isNoContent();
		get(PROJECT, project).exchange().expectStatus().isNotFound();
	}

	@Test
	void projectsAreListedInPipelineOrderAndFiltered() {
		String goal = createGoal();
		String lost = createProject("{ \"name\": \"Alpha\", \"stage\": \"LOST\", \"closedOn\": \"2026-01-02\" }");
		String active = createProject("{ \"name\": \"beta\", \"stage\": \"ACTIVE\", \"goalId\": \"%s\" }"
			.formatted(goal));
		String lead = createProject("{ \"name\": \"Gamma\" }");
		String activeToo = createProject("{ \"name\": \"Alpha\", \"stage\": \"ACTIVE\" }");
		assertThat(ids(PROJECTS)).containsExactly(lead, activeToo, active, lost);
		assertThat(ids(PROJECTS + "?sort=createdAt,desc")).containsExactly(activeToo, lead, active, lost);
		assertThat(ids(PROJECTS + "?stage=ACTIVE&stage=LOST")).containsExactly(activeToo, active, lost);
		assertThat(ids(PROJECTS + "?goalId=" + goal)).containsExactly(active);
		get(PROJECTS + "?sort=clientLabel").exchange().expectStatus().isBadRequest();
		get(PROJECTS + "?stage=WON").exchange().expectStatus().isBadRequest();
	}

	@Test
	void invalidProjectsAreRejected() {
		assertProjectError("{ \"name\": \" \" }", "name", "NotBlank");
		assertProjectError("{ \"name\": \"%s\" }".formatted("x".repeat(161)), "name", "Size");
		assertProjectError("{ \"name\": \"P\", \"stage\": \"LOST\" }", "closedOn", "NotNull");
		assertProjectError("{ \"name\": \"P\", \"closedOn\": \"2026-01-01\" }", "closedOn", "Null");
		assertProjectError("{ \"name\": \"P\", \"stage\": \"COMPLETED\", \"closedOn\": \"2999-01-01\" }",
				"closedOn", "PastOrPresent");
		assertProjectError("""
				{ "name": "P", "expectedStart": "2026-02-01", "expectedEnd": "2026-01-31" }""", "expectedEnd",
				"InvalidRange");
		assertProjectError("{ \"name\": \"P\", \"estimatedValue\": { \"amount\": \"-5\", \"currency\": \"EUR\" } }",
				"estimatedValue.amount", "Min");
		assertProjectError("{ \"name\": \"P\", \"nodeId\": \"%s\" }".formatted(randomId()), "goalId", "NotNull");
		post(PROJECTS).body("{ \"name\": \"P\", \"goalId\": \"%s\" }".formatted(randomId())).exchange()
			.expectStatus().isNotFound();
		String goal = createGoal();
		post(PROJECTS).body("{ \"name\": \"P\", \"goalId\": \"%s\", \"nodeId\": \"%s\" }"
			.formatted(goal, randomId())).exchange().expectStatus().isNotFound();
		post("/api/v1/goals/{id}/archive", goal).exchange().expectStatus().isOk();
		post(PROJECTS).body("{ \"name\": \"P\", \"goalId\": \"%s\" }".formatted(goal)).exchange()
			.expectStatus().isEqualTo(422);
		get(PROJECT, randomId()).exchange().expectStatus().isNotFound();
	}

	@Test
	void anExistingLinkToAnArchivedGoalSurvivesAReplace() {
		String goal = createGoal();
		String project = createProject("{ \"name\": \"P\", \"goalId\": \"%s\" }".formatted(goal));
		post("/api/v1/goals/{id}/archive", goal).exchange().expectStatus().isOk();
		put(PROJECT, project).header(IF_MATCH, ifMatch(0))
			.body("{ \"name\": \"Renamed\", \"goalId\": \"%s\" }".formatted(goal)).exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.goalId").isEqualTo(goal);
	}

	protected String createProject(String body) {
		return id(read(post(PROJECTS).body(body).exchange().expectStatus().isCreated()));
	}

	private void assertProjectError(String body, String field, String code) {
		post(PROJECTS).body(body).exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

	private void assertProfileError(String body, String field, String code) {
		put(PROFILE).header(IF_MATCH, ifMatch(0)).body(body).exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

	protected List<String> ids(String uri, Object... vars) {
		return getJson(uri, vars).read("$.content[*].id");
	}

	protected static String id(DocumentContext json) {
		return json.read("$.id");
	}

}
