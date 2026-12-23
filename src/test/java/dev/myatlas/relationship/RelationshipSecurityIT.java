package dev.myatlas.relationship;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractOwnerIsolationIT;

/**
 * Owner isolation of the relationship endpoints (BE-8.59): another owner's living plan (and its impacts) is
 * {@code 404}, references to another owner's goal are {@code 404}, and collections only show the owner's data. The
 * {@code 401} matrix is in {@code SecurityIT}.
 */
class RelationshipSecurityIT extends AbstractOwnerIsolationIT {

	private static final String PLAN_BODY = """
			{ "title": "%s", "currentArrangement": "LIVING_ALONE", "targetArrangement": "WITH_PARTNER"%s }""";

	@Override
	protected String pathPrefix() {
		return "/api/v1/relationship/";
	}

	@Override
	protected Map<String, String> createOwnerAResources() {
		String goal = createGoal();
		String plan = read(post("/api/v1/relationship/living-plans")
			.body(PLAN_BODY.formatted("Owner A plan", ", \"goalId\": \"%s\", \"requirements\": [ { \"text\": \"Flat\", "
					.formatted(goal) + "\"category\": \"HOUSING\" } ]"))
			.exchange()
			.expectStatus().isCreated()).read("$.id");
		return Map.of("goalId", goal, "livingPlanId", plan);
	}

	@Override
	protected String stateOfA() {
		return jdbc.queryForObject("""
				select (select version || '|' || title from atlas.relationship_living_plan where id = ?::uuid)
				  || '|' || (select count(*) from atlas.relationship_plan_requirement where plan_id = ?::uuid)""",
				String.class, idsA.get("livingPlanId"), idsA.get("livingPlanId"));
	}

	@Override
	protected String body(String method, String path) {
		return "PUT /api/v1/relationship/living-plans/{livingPlanId}".equals(method + " " + path)
				? PLAN_BODY.formatted("Intruder", "") : "{}";
	}

	@Test
	void referencesToAnotherOwnersGoalAreNotFound() {
		post("/api/v1/relationship/living-plans")
			.body(PLAN_BODY.formatted("Intruder", ", \"goalId\": \"%s\"".formatted(idsA.get("goalId"))))
			.exchange()
			.expectStatus().isNotFound();
		assertThat(getJson("/api/v1/relationship/living-plans?goalId=" + idsA.get("goalId"))
			.<List<Object>>read("$.content")).isEmpty();
	}

	@Test
	void collectionsOnlyShowTheOwnersData() {
		assertThat(getJson("/api/v1/relationship/living-plans").<List<Object>>read("$.content")).isEmpty();
	}

}
