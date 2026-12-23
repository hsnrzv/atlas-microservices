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
