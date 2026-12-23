package dev.myatlas.fitness;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

/** Fitness API (API-CONTRACT §9.12, BE-8.21…BE-8.26). */
class FitnessIT extends GoalApiTest {

	private static final String PROFILE = "/api/v1/fitness/profile";

	private static final String METRICS = "/api/v1/fitness/metrics";

	private static final String METRIC = "/api/v1/fitness/metrics/{id}";

	private static final String ENTRIES = "/api/v1/fitness/metrics/{id}/entries";

	private static final String SESSIONS = "/api/v1/fitness/sessions";

	private static final String SESSION = "/api/v1/fitness/sessions/{id}";

	private static final String RUN = """
			{ "occurredOn": "2026-03-02", "kind": "CARDIO", "title": "Easy run", "durationMinutes": 40,
			  "perceivedEffort": 4 }""";

	private static final String PRODUCTS = "/api/v1/fitness/products";

	private static final String PRODUCT = "/api/v1/fitness/products/{id}";

	private static final String CREATINE = """
			{ "name": "Creatine", "kind": "SUPPLEMENT", "cost": { "amount": "19.9", "currency": "EUR" },
			  "costFrequency": "MONTHLY" }""";

	private static final String WEIGHT = """
			{ "name": "Body weight", "kind": "BODY", "unit": "KG", "direction": "DECREASE", "targetValue": "75.50" }""";

	// BE-8.21 profile

	@Test
	void profileIsEmptyWithVersionZeroBeforeTheFirstWrite() {
		get(PROFILE).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("""
					{ "currentSessionsPerWeek": null, "targetSessionsPerWeek": null, "selfAssessedStrength": null,
					  "restDays": null, "goalId": null, "nodeId": null, "notes": null, "version": 0 }""");
	}

	@Test
	void putReplacesTheProfileWithIfMatchAndLinksTheGoal() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Run 10 km");
		String body = """
				{ "currentSessionsPerWeek": 1, "targetSessionsPerWeek": 3, "selfAssessedStrength": 2,
				  "restDays": " Sunday ", "goalId": "%s", "nodeId": "%s", "notes": " " }""".formatted(goal, milestone);
		put(PROFILE).body(body).exchange()
			.expectStatus().isEqualTo(428)
			.expectBody().jsonPath("$.code").isEqualTo("PRECONDITION_REQUIRED");
		put(PROFILE).header(IF_MATCH, ifMatch(0)).body(body).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().json("""
					{ "currentSessionsPerWeek": 1, "targetSessionsPerWeek": 3, "selfAssessedStrength": 2,
					  "restDays": "Sunday", "goalId": "%s", "nodeId": "%s", "notes": null, "version": 1 }"""
				.formatted(goal, milestone));
		put(PROFILE).header(IF_MATCH, ifMatch(0)).body("{}").exchange().expectStatus().isEqualTo(412);
		put(PROFILE).header(IF_MATCH, ifMatch(1)).body("{ \"nodeId\": \"%s\" }".formatted(milestone)).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("goalId");
		put(PROFILE).header(IF_MATCH, ifMatch(1)).body("{ \"goalId\": \"%s\" }".formatted(randomId())).exchange()
			.expectStatus().isNotFound();
		put(PROFILE).header(IF_MATCH, ifMatch(1)).body("{ \"targetSessionsPerWeek\": 15 }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("targetSessionsPerWeek");
		put(PROFILE).header(IF_MATCH, ifMatch(1)).body("{}").exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"targetSessionsPerWeek\": null, \"goalId\": null, \"version\": 2 }");
	}

	// BE-8.22 metrics

	@Test
	void metricsAreCreatedListedByNameAndUniqueIgnoringCase() {
		DocumentContext created = read(post(METRICS).body(WEIGHT).exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectHeader().exists("Location"));
		assertThat(created.read("$.target.value", String.class)).isEqualTo("75.5");
		assertThat(created.read("$.target.unit", String.class)).isEqualTo("KG");
		String weight = created.read("$.id");
		String pushUps = createMetric("""
				{ "name": "Max push-ups", "kind": "STRENGTH", "unit": "REPETITIONS", "direction": "INCREASE" }""");
		assertThat(getJson(METRICS).<List<String>>read("$.content[*].id")).containsExactly(weight, pushUps);
		assertThat(getJson(METRICS + "?kind=STRENGTH").<List<String>>read("$.content[*].id")).containsExactly(pushUps);

		post(METRICS).body(WEIGHT.replace("Body weight", " body WEIGHT ")).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		put(METRIC, pushUps).header(IF_MATCH, ifMatch(0)).body(WEIGHT).exchange().expectStatus().isEqualTo(422);
		put(METRIC, weight).header(IF_MATCH, ifMatch(0))
			.body("{ \"name\": \"Weight\", \"kind\": \"BODY\", \"unit\": \"LB\", \"direction\": \"MAINTAIN\" }")
			.exchange()
			.expectStatus().isOk()
			.expectBody().json("""
					{ "name": "Weight", "unit": "LB", "direction": "MAINTAIN", "target": null, "version": 1 }""");
		put(METRIC, weight).header(IF_MATCH, ifMatch(0)).body(WEIGHT).exchange().expectStatus().isEqualTo(412);
		delete(METRIC, weight).exchange().expectStatus().isEqualTo(428);
		delete(METRIC, weight).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isNoContent();
		get(METRIC, weight).exchange().expectStatus().isNotFound();
	}

	@Test
	void invalidMetricsAreRejected() {
		assertMetricFieldError(WEIGHT.replace("\"75.50\"", "\"-1\""), "targetValue", "DecimalMin");
		assertMetricFieldError(WEIGHT.replace("\"75.50\"", "\"1.2345\""), "targetValue", "Digits");
		assertMetricFieldError(WEIGHT.replace("\"KG\"", "\"STONE\""), "unit", "InvalidEnum");
		assertMetricFieldError(WEIGHT.replace("\"Body weight\"", "\" \""), "name", "NotBlank");
	}

	@Test
	void metricsLinkToTheOwnersGoalsAndNodes() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Under 80 kg");
		String foreignNode = createNode(createGoal(), null, "MILESTONE", "Elsewhere");
		post(METRICS).body(withLink(WEIGHT, null, milestone)).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("goalId");
		post(METRICS).body(withLink(WEIGHT, randomId(), null)).exchange().expectStatus().isNotFound();
		post(METRICS).body(withLink(WEIGHT, goal, foreignNode)).exchange().expectStatus().isNotFound();
		String metric = createMetric(withLink(WEIGHT, goal, milestone));
		createMetric("{ \"name\": \"5 km\", \"kind\": \"ENDURANCE\", \"unit\": \"SECONDS\", \"direction\": \"DECREASE\" }");
		assertThat(getJson(METRICS + "?goalId={g}", goal).<List<String>>read("$.content[*].id"))
			.containsExactly(metric);

		post("/api/v1/goals/{id}/archive", goal).exchange().expectStatus().isOk();
		put(METRIC, metric).header(IF_MATCH, ifMatch(0)).body(withLink(WEIGHT, goal, milestone)).exchange()
			.expectStatus().isOk();
		post(METRICS).body(withLink(WEIGHT.replace("Body weight", "Waist"), goal, null)).exchange()
			.expectStatus().isEqualTo(422);
	}

	// BE-8.23 entries and progress

	@Test
	void entriesDeriveTheProgressAndBumpTheMetricVersion() {
		String metric = createMetric(WEIGHT);
		get(METRIC, metric).exchange().expectBody().json("""
				{ "first": null, "latest": null, "change": null, "remainingToTarget": null, "targetReached": null,
				  "entryCount": 0 }""");
		addEntry(metric, "2026-02-01", "80.2", 1).json("""
				{ "first": { "measuredOn": "2026-02-01", "value": { "value": "80.2", "unit": "KG" } },
				  "latest": { "measuredOn": "2026-02-01", "value": { "value": "80.2", "unit": "KG" } },
				  "change": { "value": "0", "unit": "KG" }, "remainingToTarget": { "value": "-4.7", "unit": "KG" },
				  "targetReached": false, "entryCount": 1 }""");
		addEntry(metric, "2026-03-01", "75", 2).json("""
				{ "latest": { "measuredOn": "2026-03-01", "value": { "value": "75" } }, "change": { "value": "-5.2" },
				  "remainingToTarget": { "value": "0.5" }, "targetReached": true, "entryCount": 2 }""");
		addEntry(metric, "2026-01-01", "82", 3).json("""
				{ "first": { "measuredOn": "2026-01-01", "value": { "value": "82" } },
				  "latest": { "measuredOn": "2026-03-01" }, "change": { "value": "-7" }, "entryCount": 3 }""");
		assertThat(getJson(METRICS).<List<Integer>>read("$.content[*].entryCount")).containsExactly(3);

		DocumentContext page = getJson(ENTRIES, metric);
		assertThat(page.<List<String>>read("$.content[*].measuredOn"))
			.containsExactly("2026-03-01", "2026-02-01", "2026-01-01");
		assertThat(page.read("$.content[0].value.value", String.class)).isEqualTo("75");
		assertThat(getJson(ENTRIES + "?from=2026-01-15&to=2026-02-15", metric)
			.<List<String>>read("$.content[*].measuredOn")).containsExactly("2026-02-01");
		get(ENTRIES + "?from=2026-02-15&to=2026-01-15", metric).exchange().expectStatus().isBadRequest();

		String latest = page.read("$.content[0].id");
		delete(ENTRIES + "/{entry}", metric, latest).exchange().expectStatus().isEqualTo(428);
		delete(ENTRIES + "/{entry}", metric, latest).header(IF_MATCH, ifMatch(2)).exchange()
			.expectStatus().isEqualTo(412);
		delete(ENTRIES + "/{entry}", metric, latest).header(IF_MATCH, ifMatch(3)).exchange()
			.expectStatus().isNoContent();
		delete(ENTRIES + "/{entry}", metric, latest).header(IF_MATCH, ifMatch(4)).exchange()
			.expectStatus().isNotFound();
		get(METRIC, metric).exchange()
			.expectHeader().valueEquals("ETag", "\"4\"")
			.expectBody().json("""
					{ "latest": { "measuredOn": "2026-02-01" }, "targetReached": false, "entryCount": 2 }""");

		delete(METRIC, metric).header(IF_MATCH, ifMatch(4)).exchange().expectStatus().isNoContent();
		assertThat(jdbc.queryForObject("select count(*) from atlas.fitness_metric_entry where metric_id = ?::uuid",
				Integer.class, metric)).isZero();
	}

	@Test
	void entriesAreValidatedAndTheUnitIsFixedOnceThereAreEntries() {
		String metric = createMetric(WEIGHT);
		post(ENTRIES, metric).body("{ \"measuredOn\": \"2999-01-01\", \"value\": \"80\" }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("measuredOn")
			.jsonPath("$.errors[0].code").isEqualTo("PastOrPresent");
		post(ENTRIES, metric).body("{ \"measuredOn\": \"2026-01-01\", \"value\": \"-0.1\" }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].code").isEqualTo("DecimalMin");
		post(ENTRIES, metric).body("{ \"measuredOn\": \"2026-01-01\" }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("value");
		post(ENTRIES, randomId()).body("{ \"measuredOn\": \"2026-01-01\", \"value\": \"80\" }").exchange()
			.expectStatus().isNotFound();
		get(ENTRIES, randomId()).exchange().expectStatus().isNotFound();

		put(METRIC, metric).header(IF_MATCH, ifMatch(0)).body(WEIGHT.replace("\"KG\"", "\"LB\"")).exchange()
			.expectStatus().isOk();
		addEntry(metric, "2026-01-01", "180", 2);
		put(METRIC, metric).header(IF_MATCH, ifMatch(2)).body(WEIGHT).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		put(METRIC, metric).header(IF_MATCH, ifMatch(2)).body(WEIGHT.replace("\"KG\"", "\"LB\"")
			.replace("75.50", "170")).exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"remainingToTarget\": { \"value\": \"-10\", \"unit\": \"LB\" } }");
	}

	@Test
	void aMetricKeepsAtMostAThousandEntries() {
		String metric = createMetric(WEIGHT);
		jdbc.update("""
				insert into atlas.fitness_metric_entry (id, owner_id, metric_id, measured_on, value, created_at)
				select gen_random_uuid(), owner_id, id, date '2020-01-01' + n, 80, now()
				  from atlas.fitness_metric, generate_series(1, 1000) n where id = ?::uuid""", metric);
		post(ENTRIES, metric).body("{ \"measuredOn\": \"2026-01-01\", \"value\": \"80\" }").exchange()
			.expectStatus().isEqualTo(422);
	}

	private org.springframework.test.web.servlet.client.RestTestClient.BodyContentSpec addEntry(String metric,
			String measuredOn, String value, long expectedVersion) {
		return post(ENTRIES, metric)
			.body("{ \"measuredOn\": \"" + measuredOn + "\", \"value\": \"" + value + "\", \"note\": \" \" }")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"" + expectedVersion + "\"")
			.expectBody();
	}

	// BE-8.24 training sessions

	@Test
	void trainingSessionsAreLoggedFilteredAndReplaced() {
		String run = read(post(SESSIONS).body(RUN).exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectHeader().exists("Location")).read("$.id");
		String gym = read(post(SESSIONS).body("""
				{ "occurredOn": "2026-03-04", "kind": "STRENGTH", "title": " Upper body ", "durationMinutes": 60,
				  "note": " " }""").exchange().expectStatus().isCreated()).read("$.id");
		get(SESSION, gym).exchange().expectBody().json("""
				{ "title": "Upper body", "perceivedEffort": null, "note": null, "version": 0 }""");
		assertThat(getJson(SESSIONS).<List<String>>read("$.content[*].id")).containsExactly(gym, run);
		assertThat(getJson(SESSIONS + "?kind=CARDIO").<List<String>>read("$.content[*].id")).containsExactly(run);
		assertThat(getJson(SESSIONS + "?from=2026-03-03&to=2026-03-31").<List<String>>read("$.content[*].id"))
			.containsExactly(gym);
		get(SESSIONS + "?from=2026-03-31&to=2026-03-03").exchange().expectStatus().isBadRequest();

		put(SESSION, run).body(RUN).exchange().expectStatus().isEqualTo(428);
		put(SESSION, run).header(IF_MATCH, ifMatch(0)).body(RUN.replace("40", "45")).exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"durationMinutes\": 45, \"version\": 1 }");
		delete(SESSION, run).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isEqualTo(412);
		delete(SESSION, run).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isNoContent();
		get(SESSION, run).exchange().expectStatus().isNotFound();
	}

	@Test
	void invalidTrainingSessionsAreRejected() {
		assertSessionFieldError(RUN.replace("2026-03-02", "2999-01-01"), "occurredOn", "PastOrPresent");
		assertSessionFieldError(RUN.replace("40", "0"), "durationMinutes", "Min");
		assertSessionFieldError(RUN.replace("40", "1441"), "durationMinutes", "Max");
		assertSessionFieldError(RUN.replace(": 4 }", ": 11 }"), "perceivedEffort", "Max");
		assertSessionFieldError(RUN.replace("Easy run", " "), "title", "NotBlank");
		assertSessionFieldError(RUN.replace("CARDIO", "YOGA"), "kind", "InvalidEnum");
	}

	private void assertSessionFieldError(String body, String field, String code) {
		post(SESSIONS).body(body).exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

	// BE-8.25 product notes

	@Test
	void productNotesKeepAnInformativeCost() {
		DocumentContext created = read(post(PRODUCTS).body(CREATINE).exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\""));
		assertThat(created.read("$.status", String.class)).isEqualTo("USING");
		assertThat(created.read("$.cost.amount", String.class)).isEqualTo("19.90");
		String creatine = created.read("$.id");
		String bands = read(post(PRODUCTS).body("""
				{ "name": "Resistance bands", "kind": "EQUIPMENT", "status": "CONSIDERING" }""").exchange()
			.expectStatus().isCreated()).read("$.id");
		assertThat(getJson(PRODUCTS).<List<String>>read("$.content[*].id")).containsExactly(creatine, bands);
		assertThat(getJson(PRODUCTS + "?status=CONSIDERING").<List<String>>read("$.content[*].id"))
			.containsExactly(bands);

		put(PRODUCT, creatine).header(IF_MATCH, ifMatch(0)).body("""
				{ "name": "Creatine", "kind": "SUPPLEMENT", "status": "STOPPED" }""").exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"status\": \"STOPPED\", \"cost\": null, \"costFrequency\": null, \"version\": 1 }");
		delete(PRODUCT, creatine).exchange().expectStatus().isEqualTo(428);
		delete(PRODUCT, creatine).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isNoContent();
		get(PRODUCT, creatine).exchange().expectStatus().isNotFound();
	}

	@Test
	void productCostNeedsAFrequencyAndIsNotNegative() {
		assertProductFieldError(CREATINE.replace(",\n  \"costFrequency\": \"MONTHLY\"", ""), "costFrequency",
				"NotNull");
		assertProductFieldError("{ \"name\": \"Bands\", \"kind\": \"EQUIPMENT\", \"costFrequency\": \"ONE_TIME\" }",
				"costFrequency", "Null");
		assertProductFieldError(CREATINE.replace("19.9", "-1"), "cost.amount", "Min");
		assertProductFieldError(CREATINE.replace("SUPPLEMENT", "DRUG"), "kind", "InvalidEnum");
	}

	private void assertProductFieldError(String body, String field, String code) {
		post(PRODUCTS).body(body).exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

	// BE-8.26 week and goal clean-up

	@Test
	void theWeekCountsSessionsAgainstTheTargetWithPlannedTime() {
		get("/api/v1/fitness/week?weekOf=2026-03-04").exchange()
			.expectStatus().isOk()
			.expectBody().json("""
					{ "weekStart": "2026-03-02", "weekEnd": "2026-03-08", "targetSessionsPerWeek": null,
					  "sessionCount": 0, "sessionMinutes": 0, "targetMet": null, "goalId": null,
					  "plannedMinutes": null, "capacityConflicts": [] }""",
					org.springframework.test.json.JsonCompareMode.STRICT);
		assertThat(getJson("/api/v1/fitness/week").read("$.weekStart", String.class))
			.satisfies(monday -> assertThat(java.time.LocalDate.parse(monday).getDayOfWeek())
				.isEqualTo(java.time.DayOfWeek.MONDAY));

		String goal = createGoal();
		String otherGoal = createGoal();
		put(PROFILE).header(IF_MATCH, ifMatch(0))
			.body("{ \"targetSessionsPerWeek\": 2, \"goalId\": \"%s\" }".formatted(goal)).exchange()
			.expectStatus().isOk();
		put("/api/v1/capacity/plans/{g}", goal).header(IF_MATCH, ifMatch(0))
			.body("{ \"entries\": [ { \"minutesPerWeek\": 180, \"periodFrom\": \"2026-01-05\" } ] }").exchange()
			.expectStatus().isOk();
		put("/api/v1/capacity/plans/{g}", otherGoal).header(IF_MATCH, ifMatch(0))
			.body("{ \"entries\": [ { \"minutesPerWeek\": 60, \"periodFrom\": \"2026-01-05\" } ] }").exchange()
			.expectStatus().isOk();
		post(SESSIONS).body(RUN).exchange().expectStatus().isCreated();
		post(SESSIONS).body(RUN.replace("2026-03-02", "2026-03-01")).exchange().expectStatus().isCreated();
		post(SESSIONS).body(RUN.replace("2026-03-02", "2026-03-09")).exchange().expectStatus().isCreated();

		get("/api/v1/fitness/week?weekOf=2026-03-08").exchange().expectBody().json("""
				{ "weekStart": "2026-03-02", "targetSessionsPerWeek": 2, "sessionCount": 1, "sessionMinutes": 40,
				  "targetMet": false, "goalId": "%s", "plannedMinutes": 180,
				  "capacityConflicts": [ { "type": "NO_AVAILABILITY", "minutes": 240 } ] }""".formatted(goal));
		post(SESSIONS).body(RUN.replace("2026-03-02", "2026-03-08").replace("40", "50")).exchange()
			.expectStatus().isCreated();
		get("/api/v1/fitness/week?weekOf=2026-03-02").exchange().expectBody().json("""
				{ "sessionCount": 2, "sessionMinutes": 90, "targetMet": true }""");
	}

	@Test
	void deletingGoalsAndNodesClearsFitnessLinks() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Under 80 kg");
		String other = createNode(goal, null, "MILESTONE", "10 km");
		put(PROFILE).header(IF_MATCH, ifMatch(0))
			.body("{ \"goalId\": \"%s\", \"nodeId\": \"%s\" }".formatted(goal, milestone)).exchange()
			.expectStatus().isOk();
		String weight = createMetric(withLink(WEIGHT, goal, milestone));
		String run = createMetric(withLink(
				"{ \"name\": \"10 km\", \"kind\": \"ENDURANCE\", \"unit\": \"SECONDS\", \"direction\": \"DECREASE\" }",
				goal, other));

		delete("/api/v1/goals/{g}/nodes/{n}", goal, milestone).header(IF_MATCH, ifMatch(nodeVersion(goal, milestone)))
			.exchange()
			.expectStatus().isNoContent();
		get(PROFILE).exchange().expectBody().json("{ \"goalId\": \"%s\", \"nodeId\": null, \"version\": 2 }"
			.formatted(goal));
		get(METRIC, weight).exchange().expectBody().json("{ \"goalId\": \"%s\", \"nodeId\": null, \"version\": 1 }"
			.formatted(goal));
		get(METRIC, run).exchange().expectBody().json("{ \"nodeId\": \"%s\", \"version\": 0 }".formatted(other));

		delete("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(goalVersion(goal)))
			.exchange()
			.expectStatus().isNoContent();
		get(PROFILE).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 3 }");
		get(METRIC, weight).exchange().expectBody().json("{ \"goalId\": null, \"version\": 2 }");
		get(METRIC, run).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 1 }");
	}

	private String createMetric(String body) {
		return read(post(METRICS).body(body).exchange().expectStatus().isCreated()).read("$.id");
	}

	private static String withLink(String body, String goalId, String nodeId) {
		String link = (goalId == null ? "" : ", \"goalId\": \"" + goalId + "\"")
				+ (nodeId == null ? "" : ", \"nodeId\": \"" + nodeId + "\"");
		return body.substring(0, body.lastIndexOf('}')) + link + " }";
	}

	private void assertMetricFieldError(String body, String field, String code) {
		post(METRICS).body(body).exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

}
