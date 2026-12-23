package dev.myatlas.freelance;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

/** Freelance API (API-CONTRACT §9.13, BE-8.31…BE-8.36). */
class FreelanceIT extends GoalApiTest {

	private static final String PROFILE = "/api/v1/freelance/profile";

	private static final String PROJECTS = "/api/v1/freelance/projects";

	private static final String PROJECT = PROJECTS + "/{id}";

	private static final String ENTRIES = PROJECT + "/time-entries";

	private static final String ENTRY = ENTRIES + "/{entryId}";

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

	// BE-8.33 time entries

	@Test
	void timeEntriesAreLoggedListedAndDerivedOnTheProject() {
		String project = createProject("{ \"name\": \"P\", \"stage\": \"ACTIVE\" }");
		String first = createEntry(project, "2026-01-05", 90, " kickoff ");
		get(ENTRY, project, first).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("""
					{ "projectId": "%s", "occurredOn": "2026-01-05", "durationMinutes": 90, "note": "kickoff",
					  "version": 0 }""".formatted(project));
		String second = createEntry(project, "2026-01-20", 30, null);
		String third = createEntry(project, "2026-01-10", 60, null);
		assertThat(ids(ENTRIES, project)).containsExactly(second, third, first);
		assertThat(ids(ENTRIES + "?from=2026-01-06&to=2026-01-19", project)).containsExactly(third);
		assertThat(ids(ENTRIES + "?sort=durationMinutes", project)).containsExactly(second, third, first);
		get(ENTRIES + "?from=2026-02-01&to=2026-01-01", project).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("to");
		get(PROJECT, project).exchange()
			.expectBody().json("{ \"minutesLogged\": 180, \"lastWorkedOn\": \"2026-01-20\", \"version\": 0 }");
		String body = "{ \"occurredOn\": \"2026-01-21\", \"durationMinutes\": 45 }";
		put(ENTRY, project, second).body(body).exchange().expectStatus().isEqualTo(428);
		put(ENTRY, project, second).header(IF_MATCH, ifMatch(0)).body(body).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().json("{ \"occurredOn\": \"2026-01-21\", \"durationMinutes\": 45, \"note\": null }");
		delete(ENTRY, project, first).exchange().expectStatus().isEqualTo(428);
		delete(ENTRY, project, first).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isNoContent();
		get(ENTRY, project, first).exchange().expectStatus().isNotFound();
		assertThat(getJson(PROJECTS).<Integer>read("$.content[0].minutesLogged")).isEqualTo(105);
		delete(PROJECT, project).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isNoContent();
		assertThat(jdbc.queryForObject("select count(*) from atlas.freelance_time_entry where project_id = ?::uuid",
				Integer.class, project)).isZero();
	}

	@Test
	void timeEntriesAreRefusedOnLostProjectsAndInTheFuture() {
		String project = createProject("{ \"name\": \"P\" }");
		String entry = createEntry(project, "2026-01-05", 60, null);
		post(ENTRIES, project).body("{ \"occurredOn\": \"2999-01-01\", \"durationMinutes\": 60 }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("occurredOn");
		post(ENTRIES, project).body("{ \"occurredOn\": \"2026-01-01\", \"durationMinutes\": 1441 }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("durationMinutes");
		post(ENTRIES, project).body("{ \"durationMinutes\": 10 }").exchange().expectStatus().isBadRequest();
		post(ENTRIES, randomId()).body("{ \"occurredOn\": \"2026-01-01\", \"durationMinutes\": 10 }").exchange()
			.expectStatus().isNotFound();
		get(ENTRIES, randomId()).exchange().expectStatus().isNotFound();
		String other = createProject("{ \"name\": \"Other\" }");
		get(ENTRY, other, entry).exchange().expectStatus().isNotFound();
		put(PROJECT, project).header(IF_MATCH, ifMatch(0))
			.body("{ \"name\": \"P\", \"stage\": \"LOST\", \"closedOn\": \"2026-01-06\" }").exchange()
			.expectStatus().isOk();
		post(ENTRIES, project).body("{ \"occurredOn\": \"2026-01-01\", \"durationMinutes\": 10 }").exchange()
			.expectStatus().isEqualTo(422);
		put(ENTRY, project, entry).header(IF_MATCH, ifMatch(0))
			.body("{ \"occurredOn\": \"2026-01-01\", \"durationMinutes\": 10 }").exchange()
			.expectStatus().isEqualTo(422);
		delete(ENTRY, project, entry).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isNoContent();
	}

	protected String createEntry(String project, String occurredOn, int minutes, String note) {
		String body = "{ \"occurredOn\": \"%s\", \"durationMinutes\": %d, \"note\": %s }".formatted(occurredOn,
				minutes, note == null ? "null" : "\"" + note + "\"");
		return id(read(post(ENTRIES, project).body(body).exchange().expectStatus().isCreated()));
	}

	// BE-8.34 income links

	@Test
	void projectsLinkFinanceIncomeImpacts() {
		String goal = createGoal();
		String first = createImpact(goal, "Invoice 1", "INCOME", "PLANNED", "800", "MONTHLY", "2026-01-01");
		String second = createImpact(goal, "Invoice 2", "INCOME", "PLANNED", "200", "ONE_TIME", "2026-02-01");
		String expense = createImpact(goal, "Laptop", "EXPENSE", "PLANNED", "1500", "ONE_TIME", "2026-01-01");
		String project = createProject("{ \"name\": \"P\", \"incomeImpactIds\": [\"%s\", \"%s\"] }"
			.formatted(second, first));
		assertThat(getJson(PROJECT, project).<List<String>>read("$.incomeImpactIds"))
			.containsExactlyInAnyOrder(first, second);
		String other = createProject("{ \"name\": \"Other\" }");
		put(PROJECT, other).header(IF_MATCH, ifMatch(0))
			.body("{ \"name\": \"Other\", \"incomeImpactIds\": [\"%s\"] }".formatted(first)).exchange()
			.expectStatus().isEqualTo(422);
		put(PROJECT, other).header(IF_MATCH, ifMatch(0))
			.body("{ \"name\": \"Other\", \"incomeImpactIds\": [\"%s\"] }".formatted(expense)).exchange()
			.expectStatus().isEqualTo(422);
		put(PROJECT, other).header(IF_MATCH, ifMatch(0))
			.body("{ \"name\": \"Other\", \"incomeImpactIds\": [\"%s\"] }".formatted(randomId())).exchange()
			.expectStatus().isNotFound();
		put(PROJECT, other).header(IF_MATCH, ifMatch(0))
			.body("{ \"name\": \"Other\", \"incomeImpactIds\": [\"%s\", \"%s\"] }".formatted(expense, expense))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[0].field").isEqualTo("incomeImpactIds[1]")
			.jsonPath("$.errors[0].code").isEqualTo("Duplicate");

		delete("/api/v1/finance/goal-impacts/{id}", second).header(IF_MATCH, ifMatch(0)).exchange()
			.expectStatus().isNoContent();
		get(PROJECT, project).exchange()
			.expectBody().json("{ \"incomeImpactIds\": [\"%s\"], \"version\": 0 }".formatted(first));
		put(PROJECT, project).header(IF_MATCH, ifMatch(0)).body("{ \"name\": \"P\", \"incomeImpactIds\": [\"%s\"] }"
			.formatted(first)).exchange().expectStatus().isOk();
		assertThat(jdbc.queryForObject("select count(*) from atlas.freelance_project_income where project_id = ?::uuid",
				Integer.class, project)).isOne();

		put(PROJECT, project).header(IF_MATCH, ifMatch(1)).body("{ \"name\": \"P\" }").exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"incomeImpactIds\": [], \"version\": 2 }");
		put(PROJECT, other).header(IF_MATCH, ifMatch(0))
			.body("{ \"name\": \"Other\", \"incomeImpactIds\": [\"%s\"] }".formatted(first)).exchange()
			.expectStatus().isOk();
		assertThat(getJson(PROJECTS + "?sort=name").<List<String>>read("$.content[0].incomeImpactIds"))
			.containsExactly(first);
	}

	protected String createImpact(String goal, String title, String category, String state, String amount,
			String frequency, String from) {
		return id(read(post("/api/v1/finance/goal-impacts").header("Idempotency-Key", randomId()).body("""
				{ "goalId": "%s", "title": "%s", "category": "%s", "state": "%s",
				  "money": { "amount": "%s", "currency": "EUR" }, "frequency": "%s",
				  "effectiveFrom": { "date": "%s", "precision": "DAY" } }"""
			.formatted(goal, title, category, state, amount, frequency, from)).exchange()
			.expectStatus().isCreated()));
	}

	// BE-8.35 goal cleanup

	@Test
	void deletingGoalsAndNodesClearsFreelanceLinks() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "First client");
		String other = createNode(goal, null, "MILESTONE", "Second client");
		put(PROFILE).header(IF_MATCH, ifMatch(0))
			.body("{ \"goalId\": \"%s\", \"nodeId\": \"%s\" }".formatted(goal, milestone)).exchange()
			.expectStatus().isOk();
		String project = createProject("{ \"name\": \"P\", \"goalId\": \"%s\", \"nodeId\": \"%s\" }"
			.formatted(goal, milestone));
		String untouched = createProject("{ \"name\": \"Q\", \"goalId\": \"%s\", \"nodeId\": \"%s\" }"
			.formatted(goal, other));

		delete("/api/v1/goals/{g}/nodes/{n}", goal, milestone).header(IF_MATCH, ifMatch(nodeVersion(goal, milestone)))
			.exchange()
			.expectStatus().isNoContent();
		get(PROFILE).exchange().expectBody().json("{ \"goalId\": \"%s\", \"nodeId\": null, \"version\": 2 }"
			.formatted(goal));
		get(PROJECT, project).exchange()
			.expectBody().json("{ \"goalId\": \"%s\", \"nodeId\": null, \"version\": 1 }".formatted(goal));
		get(PROJECT, untouched).exchange().expectBody().json("{ \"nodeId\": \"%s\", \"version\": 0 }"
			.formatted(other));

		delete("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(goalVersion(goal))).exchange()
			.expectStatus().isNoContent();
		get(PROFILE).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 3 }");
		get(PROJECT, project).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 2 }");
		get(PROJECT, untouched).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 1 }");
	}

	// BE-8.36 summary

	@Test
	void summaryShowsExpectedAndRealisedIncomeWithoutDoubleCounting() {
		String goal = createGoal();
		put(PROFILE).header(IF_MATCH, ifMatch(0)).body("""
				{ "targetMonthlyIncome": { "amount": "2000", "currency": "EUR" }, "targetDate": "2027-06-30",
				  "desiredProjectCount": 2, "goalId": "%s" }""".formatted(goal)).exchange().expectStatus().isOk();
		String retainer = createImpact(goal, "Retainer", "INCOME", "COMMITTED", "1000", "MONTHLY", "2026-01-01");
		String paid = createImpact(goal, "Maintenance", "INCOME", "COMMITTED", "300", "MONTHLY", "2026-01-01");
		post("/api/v1/finance/goal-impacts/{id}/realize", paid).header("Idempotency-Key", randomId())
			.header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isOk();
		String loose = createImpact(goal, "Workshop", "INCOME", "PLANNED", "250", "MONTHLY", "2026-03-01");
		createImpact(goal, "Laptop", "EXPENSE", "PLANNED", "1500", "ONE_TIME", "2026-03-01");
		String shop = createProject("""
				{ "name": "Shop", "stage": "ACTIVE", "estimatedValue": { "amount": "99999", "currency": "EUR" },
				  "incomeImpactIds": ["%s", "%s"] }""".formatted(retainer, paid));
		createEntry(shop, "2026-03-02", 120, null);
		createEntry(shop, "2026-02-27", 60, null);
		createProject("{ \"name\": \"Lead\" }");
		createProject("{ \"name\": \"Gone\", \"stage\": \"LOST\", \"closedOn\": \"2026-01-15\" }");

		get("/api/v1/freelance/summary?from=2026-03-01&to=2026-03-31").exchange()
			.expectStatus().isOk()
			.expectBody().json("""
					{ "from": "2026-03-01", "to": "2026-03-31",
					  "targetMonthlyIncome": { "amount": "2000.00", "currency": "EUR" }, "targetDate": "2027-06-30",
					  "desiredProjectCount": 2, "activeProjectCount": 1,
					  "projectsByStage": { "LEAD": 1, "PROPOSED": 0, "ACTIVE": 1, "PAUSED": 0, "COMPLETED": 0, "LOST": 1 },
					  "projects": [
					    { "name": "Lead", "stage": "LEAD", "minutesInPeriod": 0, "expected": [], "realised": [] },
					    { "projectId": "%s", "name": "Shop", "stage": "ACTIVE", "minutesInPeriod": 120,
					      "expected": [ { "impactId": "%s", "title": "Retainer", "state": "COMMITTED",
					                      "money": { "amount": "1000.00", "currency": "EUR" }, "frequency": "MONTHLY" } ],
					      "realised": [ { "impactId": "%s", "state": "REALIZED" } ] } ],
					  "unassignedIncome": [ { "impactId": "%s", "title": "Workshop" } ],
					  "expectedMonthly": [ { "amount": "1250.00", "currency": "EUR" } ],
					  "realisedMonthly": [ { "amount": "300.00", "currency": "EUR" } ] }"""
				.formatted(shop, retainer, paid, loose));
		get("/api/v1/freelance/summary?from=2026-03-01&to=2026-02-01").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("to");
		LocalDate today = LocalDate.now();
		get("/api/v1/freelance/summary").exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.from").isEqualTo(today.withDayOfMonth(1).toString())
			.jsonPath("$.to").isEqualTo(today.withDayOfMonth(today.lengthOfMonth()).toString());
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
