package dev.myatlas.freelance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.AbstractOwnerIsolationIT;

/**
 * Owner isolation of the freelance endpoints (BE-8.39): another owner's project or time entry is {@code 404}, references to another
 * owner's goal are {@code 404}, and collections only show the owner's data. The {@code 401} matrix is in
 * {@code SecurityIT}.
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
		String project = read(post("/api/v1/freelance/projects").body("""
				{ "name": "Owner A project", "stage": "ACTIVE", "goalId": "%s" }""".formatted(goal)).exchange()
			.expectStatus().isCreated()).read("$.id");
		String entry = read(post("/api/v1/freelance/projects/{p}/time-entries", project).body("""
				{ "occurredOn": "2026-01-05", "durationMinutes": 60 }""").exchange().expectStatus().isCreated())
			.read("$.id");
		return Map.of("goalId", goal, "freelanceProjectId", project, "timeEntryId", entry);
	}

	@Override
	protected String stateOfA() {
		return jdbc.queryForObject("""
				select (select version from atlas.freelance_project where id = ?::uuid)
				  || '|' || (select version from atlas.freelance_profile where goal_id = ?::uuid)
				  || '|' || (select version || ':' || duration_minutes from atlas.freelance_time_entry where id = ?::uuid)
				  || '|' || (select count(*) from atlas.freelance_time_entry where project_id = ?::uuid)""",
				String.class, idsA.get("freelanceProjectId"), idsA.get("goalId"), idsA.get("timeEntryId"),
				idsA.get("freelanceProjectId"));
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
		assertThat(getJson("/api/v1/freelance/projects?goalId=" + idsA.get("goalId")).<List<Object>>read("$.content"))
			.isEmpty();
	}

	@Test
	void collectionsOnlyShowTheOwnersData() {
		DocumentContext profile = getJson("/api/v1/freelance/profile");
		assertThat((Object) profile.read("$.desiredProjectCount")).isNull();
		assertThat(profile.read("$.version", Integer.class)).isZero();
		assertThat(getJson("/api/v1/freelance/projects").<List<Object>>read("$.content")).isEmpty();
	}

}
