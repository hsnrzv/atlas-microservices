package dev.myatlas.goals;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.TestJwt;

class GoalsIT extends GoalApiTest {

	private static final String MINIMAL = "{ \"title\": \"A\", \"primaryAreaKey\": \"CAREER\" }";

	@Test
	void createNeedsOnlyATitleAndAPrimaryLifeDimension() {
		var response = post("/api/v1/goals").body("{ \"title\": \"  Run a marathon \", \"primaryAreaKey\": \"HEALTH\" }")
			.exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"");
		DocumentContext goal = read(response);
		String id = goal.read("$.id");
		assertThat(goal.read("$.title", String.class)).isEqualTo("Run a marathon");
		assertThat(goal.read("$.status", String.class)).isEqualTo("DRAFT");
		assertThat(goal.read("$.progressPolicy", String.class)).isEqualTo("DERIVED");
		assertThat(goal.read("$.primaryAreaKey", String.class)).isEqualTo("HEALTH");
		assertThat((Object) goal.read("$.progress")).isNull();
		assertThat((Object) goal.read("$.nextAvailableNode")).isNull();
		assertThat((Object) goal.read("$.reward")).isNull();
		assertThat(goal.read("$.achievedWaypoints", Integer.class)).isZero();
		assertThat(goal.read("$.secondaryAreas", List.class)).isEmpty();
		get("/api/v1/goals/{id}", id).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().jsonPath("$.title").isEqualTo("Run a marathon");
	}

	@Test
	void createReturnsLocation() {
		post("/api/v1/goals").body(MINIMAL).exchange()
			.expectStatus().isCreated()
			.expectHeader().value("Location", location -> assertThat(location).matches(".*/api/v1/goals/[0-9a-f-]{36}"));
	}

	@Test
	void createWithAllFields() {
		DocumentContext goal = read(post("/api/v1/goals").body("""
				{ "title": "Master's degree", "outcome": "MSc", "description": "Part-time",
				  "primaryAreaKey": "CAREER",
				  "secondaryAreas": [ { "areaKey": "FINANCE", "weight": "0.3" }, { "areaKey": "PASSION", "weight": null } ],
				  "priority": "HIGH", "status": "ACTIVE",
				  "startDate": { "date": "2027-01-15", "precision": "MONTH" },
				  "targetDate": { "date": "2029-08-20", "precision": "QUARTER" },
				  "expectedWeeklyEffortMinutes": 600 }""").exchange().expectStatus().isCreated());
		assertThat(goal.read("$.primaryAreaKey", String.class)).isEqualTo("CAREER");
		assertThat(goal.read("$.secondaryAreas[0].areaKey", String.class)).isEqualTo("FINANCE");
		assertThat(goal.read("$.secondaryAreas[0].weight", String.class)).isEqualTo("0.3");
		assertThat((Object) goal.read("$.secondaryAreas[1].weight")).isNull();
		assertThat(goal.read("$.priority", String.class)).isEqualTo("HIGH");
		assertThat(goal.read("$.status", String.class)).isEqualTo("ACTIVE");
		assertThat(goal.read("$.startDate.date", String.class)).isEqualTo("2027-01-01");
		assertThat(goal.read("$.targetDate.date", String.class)).isEqualTo("2029-07-01");
		assertThat(goal.read("$.targetDate.precision", String.class)).isEqualTo("QUARTER");
		assertThat(goal.read("$.expectedWeeklyEffortMinutes", Integer.class)).isEqualTo(600);
	}

	@Test
	void createValidatesInput() {
		post("/api/v1/goals").body("{ \"title\": \" \", \"primaryAreaKey\": \"CAREER\" }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("title");
		post("/api/v1/goals").body("{ \"title\": \"A\" }").exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[0].field").isEqualTo("primaryAreaKey")
			.jsonPath("$.errors[0].code").isEqualTo("NotNull");
		post("/api/v1/goals").body("{ \"title\": \"A\", \"primaryAreaKey\": null }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("primaryAreaKey");
		post("/api/v1/goals").body("""
				{ "title": "A", "primaryAreaKey": "CAREER", "secondaryAreas": [ { "areaKey": "FINANCE", "weight": "1.5" } ] }""").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].code").isEqualTo("Range");
		post("/api/v1/goals").body("""
				{ "title": "A", "primaryAreaKey": "CAREER", "secondaryAreas": [ { "areaKey": "CAREER" } ] }""")
			.exchange()
			.expectStatus().isEqualTo(422);
		post("/api/v1/goals").body("""
				{ "title": "A", "primaryAreaKey": "CAREER", "startDate": { "date": "2028-01-01", "precision": "DAY" },
				  "targetDate": { "date": "2027-01-01", "precision": "DAY" } }""").exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		post("/api/v1/goals").body("{ \"title\": \"A\", \"primaryAreaKey\": \"CAREER\", \"status\": \"COMPLETED\" }")
			.exchange()
			.expectStatus().isBadRequest();
		post("/api/v1/goals").body("""
				{ "title": "A", "primaryAreaKey": "CAREER", "manualProgressPercent": "10" }""").exchange()
			.expectStatus().isEqualTo(422);
	}

	@Test
	void createIsIdempotentPerKey() {
		String key = UUID.randomUUID().toString();
		String first = read(post("/api/v1/goals").header("Idempotency-Key", key).body(MINIMAL)
			.exchange()
			.expectStatus().isCreated()).read("$.id");
		String second = read(post("/api/v1/goals").header("Idempotency-Key", key).body(MINIMAL)
			.exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")).read("$.id");
		assertThat(second).isEqualTo(first);
		assertThat(jdbc.queryForObject("select count(*) from atlas.goal where owner_id = ?", Integer.class,
				ownerId())).isEqualTo(1);
		post("/api/v1/goals").header("Idempotency-Key", key)
			.body("{ \"title\": \"B\", \"primaryAreaKey\": \"CAREER\" }").exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("IDEMPOTENCY_KEY_REUSED");
	}

	@Test
	void aNewOwnerHasNoGoalsWithoutDemoData() {
		assertThat(getJson("/api/v1/goals").read("$.page.totalElements", Integer.class)).isZero();
	}

	@Test
	void listFiltersSortsAndHidesArchivedGoals() {
		createGoal("""
				{ "title": "Marathon", "primaryAreaKey": "HEALTH", "status": "ACTIVE",
				  "targetDate": { "date": "2027-04-01", "precision": "DAY" } }""");
		createGoal("""
				{ "title": "Degree", "primaryAreaKey": "CAREER", "status": "ACTIVE",
				  "targetDate": { "date": "2029-07-01", "precision": "DAY" } }""");
		String archived = createGoal("{ \"title\": \"Old plan\", \"primaryAreaKey\": \"FAMILY\" }");
		post("/api/v1/goals/{id}/archive", archived).exchange().expectStatus().isOk();

		DocumentContext page = getJson("/api/v1/goals");
		assertThat(page.read("$.content[*].title", List.class)).containsExactly("Marathon", "Degree");
		assertThat(page.read("$.page.totalElements", Integer.class)).isEqualTo(2);
		assertThat(page.read("$.content[0].version", Integer.class)).isZero();

		assertThat(getJson("/api/v1/goals?status=ARCHIVED").read("$.content[*].title", List.class))
			.containsExactly("Old plan");
		assertThat(getJson("/api/v1/goals?area=CAREER").read("$.content[*].title", List.class))
			.containsExactly("Degree");
		assertThat(getJson("/api/v1/goals?q=mara").read("$.content[*].title", List.class))
			.containsExactly("Marathon");
		assertThat(getJson("/api/v1/goals?targetFrom=2028-01-01").read("$.content[*].title", List.class))
			.containsExactly("Degree");
		assertThat(getJson("/api/v1/goals?sort=title,asc").read("$.content[*].title", List.class))
			.containsExactly("Degree", "Marathon");
		get("/api/v1/goals?sort=owner,asc").exchange().expectStatus().isBadRequest();
	}

	@Test
	void patchUpdatesFieldsWithOptimisticLocking() {
		String id = createGoal();
		patch("/api/v1/goals/{id}", id).body("{ \"title\": \"New\" }").exchange().expectStatus().isEqualTo(428);
		patch("/api/v1/goals/{id}", id).header(IF_MATCH, ifMatch(5)).body("{ \"title\": \"New\" }").exchange()
			.expectStatus().isEqualTo(412);

		DocumentContext goal = read(patch("/api/v1/goals/{id}", id).header(IF_MATCH, ifMatch(0)).body("""
				{ "title": "MSc", "status": "PAUSED", "priority": "LOW",
				  "targetDate": { "date": "2030-02-10", "precision": "MONTH" },
				  "secondaryAreas": [ { "areaKey": "FINANCE", "weight": "0.5" } ] }""")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\""));
		assertThat(goal.read("$.title", String.class)).isEqualTo("MSc");
		assertThat(goal.read("$.status", String.class)).isEqualTo("PAUSED");
		assertThat(goal.read("$.targetDate.date", String.class)).isEqualTo("2030-02-01");
		assertThat(goal.read("$.secondaryAreas[*].areaKey", List.class)).containsExactly("FINANCE");

		goal = read(patch("/api/v1/goals/{id}", id).header(IF_MATCH, ifMatch(1)).body("""
				{ "primaryAreaKey": "FINANCE", "secondaryAreas": [ { "areaKey": "CAREER" } ], "priority": null }""")
			.exchange()
			.expectStatus().isOk());
		assertThat(goal.read("$.primaryAreaKey", String.class)).isEqualTo("FINANCE");
		assertThat(goal.read("$.secondaryAreas[*].areaKey", List.class)).containsExactly("CAREER");
		assertThat((Object) goal.read("$.priority")).isNull();

		patch("/api/v1/goals/{id}", id).header(IF_MATCH, ifMatch(2)).body("{ \"title\": null }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].code").isEqualTo("NotNull");
		patch("/api/v1/goals/{id}", id).header(IF_MATCH, ifMatch(2)).body("{ \"primaryAreaKey\": null }").exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[0].field").isEqualTo("primaryAreaKey")
			.jsonPath("$.errors[0].code").isEqualTo("NotNull");
		patch("/api/v1/goals/{id}", id).header(IF_MATCH, ifMatch(2)).body("{ \"status\": \"ARCHIVED\" }")
			.exchange()
			.expectStatus().isBadRequest();
	}

	@Test
	void archiveAndRestoreKeepThePreviousStatus() {
		String id = createGoal();
		DocumentContext archived = read(post("/api/v1/goals/{id}/archive", id).header(IF_MATCH, ifMatch(0))
			.exchange()
			.expectStatus().isOk());
		assertThat(archived.read("$.status", String.class)).isEqualTo("ARCHIVED");
		assertThat((Object) archived.read("$.archivedAt")).isNotNull();
		post("/api/v1/goals/{id}/archive", id).exchange().expectStatus().isOk()
			.expectBody().jsonPath("$.version").isEqualTo(1);

		DocumentContext restored = read(post("/api/v1/goals/{id}/restore", id).header(IF_MATCH, ifMatch(1))
			.exchange()
			.expectStatus().isOk());
		assertThat(restored.read("$.status", String.class)).isEqualTo("ACTIVE");
		assertThat((Object) restored.read("$.archivedAt")).isNull();
	}

	@Test
	void deleteIsPermanentAndNeedsIfMatch() {
		String id = createGoal();
		String node = createNode(id, null, "MILESTONE", "Semester 1");
		post("/api/v1/goals/{g}/notes", id).body("{ \"nodeId\": \"" + node + "\", \"body\": \"Hi\" }").exchange()
			.expectStatus().isCreated();
		long version = goalVersion(id);
		delete("/api/v1/goals/{id}", id).exchange().expectStatus().isEqualTo(428);
		delete("/api/v1/goals/{id}", id).header(IF_MATCH, ifMatch(version)).exchange().expectStatus().isNoContent();
		get("/api/v1/goals/{id}", id).exchange().expectStatus().isNotFound();
		assertThat(jdbc.queryForObject("select count(*) from atlas.goal_node where goal_id = ?::uuid", Integer.class,
				id)).isZero();
	}

	@Test
	void goalsOfOtherOwnersAreNotFound() {
		String id = createGoal();
		String other = TestJwt.forSubject("user-" + UUID.randomUUID());
		http.get().uri("/api/v1/goals/{id}", id).headers(h -> h.setBearerAuth(other)).exchange()
			.expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("RESOURCE_NOT_FOUND");
		http.delete().uri("/api/v1/goals/{id}", id).headers(h -> h.setBearerAuth(other))
			.header(IF_MATCH, ifMatch(0)).exchange()
			.expectStatus().isNotFound();
		get("/api/v1/goals/{id}", randomId()).exchange().expectStatus().isNotFound();
	}

	@Test
	void historyListsChangesNewestFirst() {
		String id = createGoal();
		patch("/api/v1/goals/{id}", id).header(IF_MATCH, ifMatch(0)).body("{ \"status\": \"PAUSED\" }").exchange()
			.expectStatus().isOk();
		DocumentContext history = getJson("/api/v1/goals/{id}/history", id);
		assertThat(history.read("$.content[*].changeType", List.class))
			.containsExactly("GOAL_STATUS_CHANGED", "GOAL_CREATED");
		assertThat(history.read("$.content[0].details.from", String.class)).isEqualTo("ACTIVE");
		assertThat(history.read("$.content[0].details.to", String.class)).isEqualTo("PAUSED");
		assertThat(history.read("$.content[0].system", Boolean.class)).isFalse();
	}

	@Test
	void progressExplainsTheCalculation() {
		String id = createGoal();
		String m1 = createNode(id, null, "MILESTONE", "M1");
		createNode(id, m1, "TASK", "S1");
		String s2 = createNode(id, m1, "TASK", "S2");
		post("/api/v1/goals/{g}/nodes/{n}/complete", id, s2).exchange().expectStatus().isOk();

		DocumentContext progress = getJson("/api/v1/goals/{id}/progress", id);
		assertThat(progress.read("$.policy", String.class)).isEqualTo("DERIVED");
		assertThat(progress.read("$.progress.percent", String.class)).isEqualTo("50.0");
		assertThat(progress.read("$.nodes[*].title", List.class)).containsExactly("M1", "S1", "S2");
		assertThat(progress.read("$.nodes[2].percent", String.class)).isEqualTo("100.0");
		assertThat(getJson("/api/v1/goals/{id}", id).read("$.progress.percent", String.class)).isEqualTo("50.0");
	}

}
