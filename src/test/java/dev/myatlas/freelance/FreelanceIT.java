package dev.myatlas.freelance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

/** Freelance API (API-CONTRACT §9.13, BE-8.31…BE-8.36). */
class FreelanceIT extends GoalApiTest {

	private static final String PROFILE = "/api/v1/freelance/profile";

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
