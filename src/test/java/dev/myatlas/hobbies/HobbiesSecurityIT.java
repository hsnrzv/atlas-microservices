package dev.myatlas.hobbies;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractOwnerIsolationIT;

/**
 * Owner isolation of the hobby endpoints (BE-8.19): another owner's hobby, assessment or practice session is
 * {@code 404}, references to another owner's goal are {@code 404}, and collections only show the owner's data. The
 * {@code 401} matrix is in {@code SecurityIT}.
 */
class HobbiesSecurityIT extends AbstractOwnerIsolationIT {

	@Override
	protected String pathPrefix() {
		return "/api/v1/hobbies/";
	}

	@Override
	protected Map<String, String> createOwnerAResources() {
		String goal = createGoal();
		String hobby = read(post("/api/v1/hobbies").body("""
				{ "name": "Owner A hobby", "priority": 1, "goalId": "%s" }""".formatted(goal))
			.exchange()
			.expectStatus().isCreated()).read("$.id");
		String assessment = read(post("/api/v1/hobbies/{h}/assessments", hobby).body("""
				{ "level": 2, "assessedOn": "2026-01-05" }""").exchange().expectStatus().isOk())
			.read("$.assessments[0].id");
		String session = read(post("/api/v1/hobbies/{h}/sessions", hobby).body("""
				{ "occurredOn": "2026-01-05", "durationMinutes": 30 }""").exchange().expectStatus().isCreated())
			.read("$.id");
		return Map.of("goalId", goal, "hobbyId", hobby, "hobbyAssessmentId", assessment, "practiceSessionId",
				session);
	}

	@Override
	protected String stateOfA() {
		return jdbc.queryForObject("""
				select (select version from atlas.hobby where id = ?::uuid)
				  || '|' || (select count(*) from atlas.hobby_level_assessment where hobby_id = ?::uuid)
				  || '|' || (select string_agg(version || ':' || duration_minutes, ',')
				             from atlas.hobby_practice_session where hobby_id = ?::uuid)""",
				String.class, idsA.get("hobbyId"), idsA.get("hobbyId"), idsA.get("hobbyId"));
	}

	@Override
	protected String body(String method, String path) {
		return switch (method + " " + path) {
			case "PUT /api/v1/hobbies/{hobbyId}" -> "{ \"name\": \"Intruder\", \"priority\": 1 }";
			case "POST /api/v1/hobbies/{hobbyId}/assessments" -> "{ \"level\": 1, \"assessedOn\": \"2026-01-05\" }";
			case "POST /api/v1/hobbies/{hobbyId}/sessions",
					"PUT /api/v1/hobbies/{hobbyId}/sessions/{practiceSessionId}" ->
				"{ \"occurredOn\": \"2026-01-05\", \"durationMinutes\": 45 }";
			default -> "{}";
		};
	}

	@Test
	void referencesToAnotherOwnersGoalsAreNotFound() {
		post("/api/v1/hobbies").body("""
				{ "name": "Intruder", "priority": 1, "goalId": "%s" }""".formatted(idsA.get("goalId")))
			.exchange().expectStatus().isNotFound();
		assertThat(getJson("/api/v1/hobbies?goalId=" + idsA.get("goalId")).<List<Object>>read("$.content")).isEmpty();
	}

	@Test
	void collectionsOnlyShowTheOwnersData() {
		assertThat(getJson("/api/v1/hobbies").<List<Object>>read("$.content")).isEmpty();
		assertThat(getJson("/api/v1/hobbies/week?weekOf=2026-01-05").<List<Object>>read("$.entries")).isEmpty();
	}

}
