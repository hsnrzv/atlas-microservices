package dev.myatlas.freelance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.AbstractOwnerIsolationIT;

/**
 * Owner isolation of the freelance endpoints (BE-8.39): another owner's project or time entry is {@code 404},
 * references to another owner's goal or finance impact are {@code 404}, and collections only show the owner's data.
 * The {@code 401} matrix is in {@code SecurityIT}.
 */
class FreelanceSecurityIT extends AbstractOwnerIsolationIT {

	@Override
	protected String pathPrefix() {
		return "/api/v1/freelance/";
	}

	@Override
	protected Map<String, String> createOwnerAResources() {
		String goal = createGoal();
		put("/api/v1/freelance/profile").header(IF_MATCH, ifMatch(0)).body("""
				{ "desiredProjectCount": 3, "goalId": "%s" }""".formatted(goal)).exchange().expectStatus().isOk();
		String impact = read(post("/api/v1/finance/goal-impacts").header("Idempotency-Key", randomId()).body("""
				{ "goalId": "%s", "title": "Owner A invoice", "category": "INCOME", "state": "PLANNED",
				  "money": { "amount": "500", "currency": "EUR" }, "frequency": "ONE_TIME",
				  "effectiveFrom": { "date": "2026-01-01", "precision": "DAY" } }""".formatted(goal)).exchange()
			.expectStatus().isCreated()).read("$.id");
		String project = read(post("/api/v1/freelance/projects").body("""
				{ "name": "Owner A project", "stage": "ACTIVE", "goalId": "%s", "incomeImpactIds": ["%s"] }"""
			.formatted(goal, impact)).exchange()
			.expectStatus().isCreated()).read("$.id");
		String entry = read(post("/api/v1/freelance/projects/{p}/time-entries", project).body("""
				{ "occurredOn": "2026-01-05", "durationMinutes": 60 }""").exchange().expectStatus().isCreated())
			.read("$.id");
		return Map.of("goalId", goal, "impactId", impact, "freelanceProjectId", project, "timeEntryId", entry);
	}

	@Override
	protected String stateOfA() {
		return jdbc.queryForObject("""
				select (select version from atlas.freelance_project where id = ?::uuid)
				  || '|' || (select version from atlas.freelance_profile where goal_id = ?::uuid)
				  || '|' || (select version || ':' || duration_minutes from atlas.freelance_time_entry where id = ?::uuid)
				  || '|' || (select count(*) from atlas.freelance_time_entry where project_id = ?::uuid)
				  || '|' || (select count(*) from atlas.freelance_project_income where project_id = ?::uuid)""",
				String.class, idsA.get("freelanceProjectId"), idsA.get("goalId"), idsA.get("timeEntryId"),
				idsA.get("freelanceProjectId"), idsA.get("freelanceProjectId"));
	}

	@Override
	protected String body(String method, String path) {
		return switch (method + " " + path) {
			case "PUT /api/v1/freelance/projects/{freelanceProjectId}" -> "{ \"name\": \"Intruder\" }";
			case "POST /api/v1/freelance/projects/{freelanceProjectId}/time-entries",
					"PUT /api/v1/freelance/projects/{freelanceProjectId}/time-entries/{timeEntryId}" ->
				"{ \"occurredOn\": \"2026-01-05\", \"durationMinutes\": 1 }";
			default -> "{}";
		};
	}

	@Test
	void referencesToAnotherOwnersResourcesAreNotFound() {
		put("/api/v1/freelance/profile").header(IF_MATCH, ifMatch(0))
			.body("{ \"goalId\": \"%s\" }".formatted(idsA.get("goalId")))
			.exchange().expectStatus().isNotFound();
		post("/api/v1/freelance/projects").body("""
				{ "name": "Intruder", "goalId": "%s" }""".formatted(idsA.get("goalId")))
			.exchange().expectStatus().isNotFound();
		post("/api/v1/freelance/projects").body("""
				{ "name": "Intruder", "incomeImpactIds": ["%s"] }""".formatted(idsA.get("impactId")))
			.exchange().expectStatus().isNotFound();
		assertThat(getJson("/api/v1/freelance/projects?goalId=" + idsA.get("goalId")).<List<Object>>read("$.content"))
			.isEmpty();
	}

	@Test
	void collectionsOnlyShowTheOwnersData() {
		DocumentContext profile = getJson("/api/v1/freelance/profile");
		assertThat((Object) profile.read("$.desiredProjectCount")).isNull();
		assertThat(profile.read("$.version", Integer.class)).isZero();
		assertThat(getJson("/api/v1/freelance/projects").<List<Object>>read("$.content")).isEmpty();
		DocumentContext summary = getJson("/api/v1/freelance/summary?from=2026-01-01&to=2026-12-31");
		assertThat(summary.<List<Object>>read("$.projects")).isEmpty();
		assertThat(summary.<List<Object>>read("$.unassignedIncome")).isEmpty();
		assertThat(summary.<List<Object>>read("$.expectedMonthly")).isEmpty();
		assertThat(summary.read("$.projectsByStage.ACTIVE", Integer.class)).isZero();
	}

}
