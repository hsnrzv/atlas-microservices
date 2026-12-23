package dev.myatlas.career;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.AbstractOwnerIsolationIT;

/**
 * Owner isolation of the career endpoints (BE-8.09): another owner's skill, assessment or learning item is
 * {@code 404}, references to another owner's goal or skill are {@code 404}, and collections only show the owner's
 * data. The {@code 401} matrix is in {@code SecurityIT}.
 */
class CareerSecurityIT extends AbstractOwnerIsolationIT {

	@Override
	protected String pathPrefix() {
		return "/api/v1/career/";
	}

	@Override
	protected Map<String, String> createOwnerAResources() {
		String goal = createGoal();
		put("/api/v1/career/profile").header(IF_MATCH, ifMatch(0)).body("""
				{ "currentRole": "Owner A role", "goalId": "%s" }""".formatted(goal)).exchange().expectStatus().isOk();
		String skill = read(post("/api/v1/career/skills").body("""
				{ "name": "Owner A skill", "goalId": "%s" }""".formatted(goal)).exchange().expectStatus().isCreated())
			.read("$.id");
		String assessment = read(post("/api/v1/career/skills/{s}/assessments", skill).body("""
				{ "level": 2, "assessedOn": "2026-01-05" }""").exchange().expectStatus().isOk())
			.read("$.assessments[0].id");
		String item = read(post("/api/v1/career/learning-items").body("""
				{ "kind": "BOOK", "title": "Owner A book", "goalId": "%s", "skillIds": ["%s"] }"""
			.formatted(goal, skill)).exchange().expectStatus().isCreated()).read("$.id");
		return Map.of("goalId", goal, "skillId", skill, "assessmentId", assessment, "itemId", item);
	}

	@Override
	protected String stateOfA() {
		return jdbc.queryForObject("""
				select (select version from atlas.career_skill where id = ?::uuid)
				  || '|' || (select count(*) from atlas.career_skill_assessment where skill_id = ?::uuid)
				  || '|' || (select version from atlas.career_learning_item where id = ?::uuid)""",
				String.class, idsA.get("skillId"), idsA.get("skillId"), idsA.get("itemId"));
	}

	@Override
	protected String body(String method, String path) {
		return switch (method + " " + path) {
			case "PUT /api/v1/career/skills/{skillId}" -> "{ \"name\": \"Intruder\" }";
			case "POST /api/v1/career/skills/{skillId}/assessments" ->
				"{ \"level\": 1, \"assessedOn\": \"2026-01-05\" }";
			case "PUT /api/v1/career/learning-items/{itemId}" -> "{ \"kind\": \"BOOK\", \"title\": \"Intruder\" }";
			default -> "{}";
		};
	}

	@Test
	void referencesToAnotherOwnersResourcesAreNotFound() {
		put("/api/v1/career/profile").header(IF_MATCH, ifMatch(0))
			.body("{ \"goalId\": \"%s\" }".formatted(idsA.get("goalId")))
			.exchange().expectStatus().isNotFound();
		post("/api/v1/career/skills").body("""
				{ "name": "Intruder", "goalId": "%s" }""".formatted(idsA.get("goalId")))
			.exchange().expectStatus().isNotFound();
		post("/api/v1/career/learning-items").body("""
				{ "kind": "BOOK", "title": "Intruder", "skillIds": ["%s"] }""".formatted(idsA.get("skillId")))
			.exchange().expectStatus().isNotFound();
		post("/api/v1/career/learning-items").body("""
				{ "kind": "BOOK", "title": "Intruder", "goalId": "%s" }""".formatted(idsA.get("goalId")))
			.exchange().expectStatus().isNotFound();
		assertThat(getJson("/api/v1/career/learning-items?skillId=" + idsA.get("skillId"))
			.<List<Object>>read("$.content")).isEmpty();
		assertThat(getJson("/api/v1/career/skills?goalId=" + idsA.get("goalId")).<List<Object>>read("$.content"))
			.isEmpty();
	}

	@Test
	void collectionsOnlyShowTheOwnersData() {
		DocumentContext profile = getJson("/api/v1/career/profile");
		assertThat((Object) profile.read("$.currentRole")).isNull();
		assertThat(profile.read("$.version", Integer.class)).isZero();
		assertThat(getJson("/api/v1/career/skills").<List<Object>>read("$.content")).isEmpty();
		assertThat(getJson("/api/v1/career/learning-items").<List<Object>>read("$.content")).isEmpty();
	}

}
