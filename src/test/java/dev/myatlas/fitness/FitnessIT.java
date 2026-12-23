package dev.myatlas.fitness;

import org.junit.jupiter.api.Test;

import dev.myatlas.goals.GoalApiTest;

/** Fitness API (API-CONTRACT §9.12, BE-8.21…BE-8.26). */
class FitnessIT extends GoalApiTest {

	private static final String PROFILE = "/api/v1/fitness/profile";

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

}
