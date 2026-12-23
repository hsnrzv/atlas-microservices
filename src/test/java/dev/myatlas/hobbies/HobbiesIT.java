package dev.myatlas.hobbies;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

/** Hobbies API (API-CONTRACT §9.11, BE-8.11…BE-8.15). */
class HobbiesIT extends GoalApiTest {

	private static final String HOBBIES = "/api/v1/hobbies";

	private static final String HOBBY = "/api/v1/hobbies/{id}";

	private static final String ASSESSMENTS = "/api/v1/hobbies/{id}/assessments";

	private static final String SESSIONS = "/api/v1/hobbies/{id}/sessions";

	private static final String SESSION = "/api/v1/hobbies/{id}/sessions/{s}";

	private static final String WEEK = "/api/v1/hobbies/week";

	// BE-8.11 hobbies

	@Test
	void hobbiesAreCreatedWithDefaultsAndListedByPriorityThenName() {
		DocumentContext guitar = read(post(HOBBIES).body("""
				{ "name": " Guitar ", "priority": 2, "desiredOutcome": "Play at a party", "targetLevel": 4,
				  "targetSessionsPerWeek": 3, "timeWindows": "Weekday evenings", "notes": " " }""")
			.exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectHeader().exists("Location"));
		assertThat(guitar.read("$.name", String.class)).isEqualTo("Guitar");
		assertThat(guitar.read("$.status", String.class)).isEqualTo("ACTIVE");
		assertThat((Object) guitar.read("$.notes")).isNull();
		assertThat((Object) guitar.read("$.currentLevel")).isNull();
		assertThat((Object) guitar.read("$.levelGap")).isNull();
		assertThat(guitar.<List<Object>>read("$.assessments")).isEmpty();
		String chess = createHobby("{ \"name\": \"chess\", \"priority\": 2, \"status\": \"PAUSED\" }");
		String photo = createHobby("{ \"name\": \"Photography\", \"priority\": 1 }");
		String guitarId = guitar.read("$.id");

		assertThat(ids(HOBBIES)).containsExactly(photo, chess, guitarId);
		assertThat(ids(HOBBIES + "?status=PAUSED")).containsExactly(chess);
		assertThat(ids(HOBBIES + "?status=ACTIVE&status=PAUSED&sort=createdAt,desc")).containsExactly(photo, chess,
				guitarId);
		get(HOBBY, guitarId).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("""
					{ "name": "Guitar", "priority": 2, "desiredOutcome": "Play at a party", "targetLevel": 4,
					  "targetSessionsPerWeek": 3, "timeWindows": "Weekday evenings", "goalId": null, "version": 0 }""");
	}

	@Test
	void namesAreUniqueIgnoringCaseAndPutReplacesWithIfMatch() {
		String guitar = createHobby("{ \"name\": \"Guitar\", \"priority\": 3, \"targetLevel\": 4 }");
		createHobby("{ \"name\": \"Chess\", \"priority\": 3 }");
		post(HOBBIES).body("{ \"name\": \" GUITAR \", \"priority\": 1 }").exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		String body = "{ \"name\": \"guitar\", \"priority\": 1, \"status\": \"STOPPED\" }";
		put(HOBBY, guitar).body(body).exchange().expectStatus().isEqualTo(428);
		put(HOBBY, guitar).header(IF_MATCH, ifMatch(0)).body("{ \"name\": \"chess\", \"priority\": 1 }").exchange()
			.expectStatus().isEqualTo(422);
		put(HOBBY, guitar).header(IF_MATCH, ifMatch(0)).body(body).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().json("""
					{ "name": "guitar", "priority": 1, "status": "STOPPED", "targetLevel": null, "version": 1 }""");
		put(HOBBY, guitar).header(IF_MATCH, ifMatch(0)).body(body).exchange().expectStatus().isEqualTo(412);
		delete(HOBBY, guitar).exchange().expectStatus().isEqualTo(428);
		delete(HOBBY, guitar).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isNoContent();
		get(HOBBY, guitar).exchange().expectStatus().isNotFound();
	}

	@Test
	void invalidHobbiesAreRejected() {
		assertFieldError("{ \"name\": \" \", \"priority\": 1 }", "name", "NotBlank");
		assertFieldError("{ \"name\": \"x\" }", "priority", "NotNull");
		assertFieldError("{ \"name\": \"x\", \"priority\": 6 }", "priority", "Max");
		assertFieldError("{ \"name\": \"x\", \"priority\": 1, \"targetLevel\": 0 }", "targetLevel", "Min");
		assertFieldError("{ \"name\": \"x\", \"priority\": 1, \"targetSessionsPerWeek\": 15 }",
				"targetSessionsPerWeek", "Max");
		assertFieldError("{ \"name\": \"%s\", \"priority\": 1 }".formatted("x".repeat(121)), "name", "Size");
		post(HOBBIES).body("{ \"name\": \"x\", \"priority\": 1, \"status\": \"DONE\" }").exchange()
			.expectStatus().isBadRequest();
	}

	@Test
	void hobbiesLinkToTheOwnersGoalsAndNodes() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Concert");
		String foreignNode = createNode(createGoal(), null, "MILESTONE", "Elsewhere");
		post(HOBBIES).body("{ \"name\": \"A\", \"priority\": 1, \"nodeId\": \"%s\" }".formatted(milestone)).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("goalId");
		post(HOBBIES).body("{ \"name\": \"A\", \"priority\": 1, \"goalId\": \"%s\" }".formatted(randomId())).exchange()
			.expectStatus().isNotFound();
		post(HOBBIES).body("{ \"name\": \"A\", \"priority\": 1, \"goalId\": \"%s\", \"nodeId\": \"%s\" }"
			.formatted(goal, foreignNode)).exchange()
			.expectStatus().isNotFound();
		String hobby = createHobby("{ \"name\": \"A\", \"priority\": 1, \"goalId\": \"%s\", \"nodeId\": \"%s\" }"
			.formatted(goal, milestone));
		createHobby("{ \"name\": \"B\", \"priority\": 1 }");
		assertThat(ids(HOBBIES + "?goalId=" + goal)).containsExactly(hobby);

		post("/api/v1/goals/{id}/archive", goal).exchange().expectStatus().isOk();
		put(HOBBY, hobby).header(IF_MATCH, ifMatch(0))
			.body("{ \"name\": \"A2\", \"priority\": 1, \"goalId\": \"%s\", \"nodeId\": \"%s\" }".formatted(goal,
					milestone))
			.exchange()
			.expectStatus().isOk();
		post(HOBBIES).body("{ \"name\": \"C\", \"priority\": 1, \"goalId\": \"%s\" }".formatted(goal)).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
	}

	// BE-8.12 assessments

	@Test
	void theCurrentLevelIsTheLatestAssessmentAndTheGapIsDerived() {
		String hobby = createHobby("{ \"name\": \"Chess\", \"priority\": 1, \"targetLevel\": 4 }");
		assess(hobby, 2, "2026-03-01").expectHeader().valueEquals("ETag", "\"1\"");
		DocumentContext afterOlder = read(assess(hobby, 1, "2025-09-01"));
		assertThat(afterOlder.read("$.currentLevel", Integer.class)).isEqualTo(2);
		assertThat(afterOlder.read("$.levelGap", Integer.class)).isEqualTo(2);
		assertThat(afterOlder.read("$.lastAssessedOn", String.class)).isEqualTo("2026-03-01");
		assertThat(afterOlder.<List<Integer>>read("$.assessments[*].level")).containsExactly(2, 1);

		DocumentContext sameDay = read(post(ASSESSMENTS, hobby)
			.body("{ \"level\": 5, \"assessedOn\": \"2026-03-01\", \"note\": \" Won a club game \" }")
			.exchange()
			.expectStatus().isOk());
		assertThat(sameDay.read("$.currentLevel", Integer.class)).isEqualTo(5);
		assertThat(sameDay.read("$.levelGap", Integer.class)).isEqualTo(-1);
		assertThat(sameDay.read("$.assessments[0].note", String.class)).isEqualTo("Won a club game");
		assertThat(sameDay.read("$.version", Integer.class)).isEqualTo(3);

		String latest = sameDay.read("$.assessments[0].id");
		String assessment = ASSESSMENTS + "/{a}";
		delete(assessment, hobby, latest).exchange().expectStatus().isEqualTo(428);
		delete(assessment, hobby, latest).header(IF_MATCH, ifMatch(2)).exchange().expectStatus().isEqualTo(412);
		delete(assessment, hobby, latest).header(IF_MATCH, ifMatch(3)).exchange().expectStatus().isNoContent();
		delete(assessment, hobby, latest).header(IF_MATCH, ifMatch(4)).exchange().expectStatus().isNotFound();
		DocumentContext after = getJson(HOBBY, hobby);
		assertThat(after.read("$.currentLevel", Integer.class)).isEqualTo(2);
		assertThat(after.read("$.version", Integer.class)).isEqualTo(4);

		put(HOBBY, hobby).header(IF_MATCH, ifMatch(4)).body("{ \"name\": \"Chess\", \"priority\": 1 }").exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"targetLevel\": null, \"currentLevel\": 2, \"levelGap\": null }");
	}

	@Test
	void invalidAssessmentsAreRejected() {
		String hobby = createHobby("{ \"name\": \"Chess\", \"priority\": 1 }");
		post(ASSESSMENTS, hobby).body("{ \"level\": 6, \"assessedOn\": \"2026-03-01\" }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("level");
		post(ASSESSMENTS, hobby).body("{ \"level\": 3, \"assessedOn\": \"%s\" }".formatted(dayAfterTomorrow()))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[0].field").isEqualTo("assessedOn")
			.jsonPath("$.errors[0].code").isEqualTo("PastOrPresent");
		post(ASSESSMENTS, hobby).body("{ \"level\": 3, \"assessedOn\": \"%s\" }".formatted(todayUtc())).exchange()
			.expectStatus().isOk();
		post(ASSESSMENTS, randomId()).body("{ \"level\": 2, \"assessedOn\": \"2026-03-01\" }").exchange()
			.expectStatus().isNotFound();
	}

	@Test
	void aHobbyKeepsAtMost200Assessments() {
		String hobby = createHobby("{ \"name\": \"Chess\", \"priority\": 1 }");
		jdbc.update("""
				insert into atlas.hobby_level_assessment (id, owner_id, hobby_id, assessed_on, level, created_at,
				  updated_at)
				select gen_random_uuid(), owner_id, id, date '2026-01-01' - n, 2, now(), now()
				from atlas.hobby cross join generate_series(1, 200) n where id = ?::uuid""", hobby);
		post(ASSESSMENTS, hobby).body("{ \"level\": 3, \"assessedOn\": \"2026-03-01\" }").exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
	}

	// BE-8.13 practice sessions

	@Test
	void sessionsAreLoggedListedNewestFirstAndReplacedWithTheirOwnIfMatch() {
		String hobby = createHobby("{ \"name\": \"Guitar\", \"priority\": 1 }");
		DocumentContext first = read(post(SESSIONS, hobby)
			.body("{ \"occurredOn\": \"2026-03-02\", \"durationMinutes\": 30, \"note\": \" Scales \" }")
			.exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectHeader().exists("Location"));
		assertThat(first.read("$.note", String.class)).isEqualTo("Scales");
		assertThat(first.read("$.hobbyId", String.class)).isEqualTo(hobby);
		String older = first.read("$.id");
		String newer = createSession(hobby, "2026-03-05", 45);
		String middle = createSession(hobby, "2026-03-03", 60);

		assertThat(ids(SESSIONS, hobby)).containsExactly(newer, middle, older);
		assertThat(ids(SESSIONS + "?from=2026-03-03&to=2026-03-04", hobby)).containsExactly(middle);
		assertThat(ids(SESSIONS + "?from=2026-03-03&sort=occurredOn,asc", hobby)).containsExactly(middle, newer);
		get(SESSIONS + "?from=2026-03-05&to=2026-03-04", hobby).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].code").isEqualTo("InvalidRange");
		get(SESSION, hobby, older).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"");

		String body = "{ \"occurredOn\": \"2026-03-01\", \"durationMinutes\": 90 }";
		put(SESSION, hobby, older).body(body).exchange().expectStatus().isEqualTo(428);
		put(SESSION, hobby, older).header(IF_MATCH, ifMatch(0)).body(body).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().json("{ \"occurredOn\": \"2026-03-01\", \"durationMinutes\": 90, \"note\": null }");
		put(SESSION, hobby, older).header(IF_MATCH, ifMatch(0)).body(body).exchange().expectStatus().isEqualTo(412);
		assertThat(getJson(HOBBY, hobby).read("$.version", Integer.class)).isZero();

		String otherHobby = createHobby("{ \"name\": \"Chess\", \"priority\": 1 }");
		get(SESSION, otherHobby, older).exchange().expectStatus().isNotFound();
		delete(SESSION, hobby, older).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isNoContent();
		get(SESSION, hobby, older).exchange().expectStatus().isNotFound();
	}

	@Test
	void invalidSessionsAreRejected() {
		String hobby = createHobby("{ \"name\": \"Guitar\", \"priority\": 1 }");
		assertSessionError(hobby, "{ \"occurredOn\": \"2026-03-01\", \"durationMinutes\": 0 }", "durationMinutes",
				"Min");
		assertSessionError(hobby, "{ \"occurredOn\": \"2026-03-01\", \"durationMinutes\": 1441 }", "durationMinutes",
				"Max");
		assertSessionError(hobby, "{ \"durationMinutes\": 30 }", "occurredOn", "NotNull");
		assertSessionError(hobby, "{ \"occurredOn\": \"%s\", \"durationMinutes\": 30 }".formatted(dayAfterTomorrow()),
				"occurredOn", "PastOrPresent");
		createSession(hobby, todayUtc().toString(), 1440);
		post(SESSIONS, randomId()).body("{ \"occurredOn\": \"2026-03-01\", \"durationMinutes\": 30 }").exchange()
			.expectStatus().isNotFound();
		get(SESSIONS, randomId()).exchange().expectStatus().isNotFound();
	}

	@Test
	void onlyActiveAndPausedHobbiesTakeNewSessionsAndDeletingAHobbyRemovesItsHistory() {
		String hobby = createHobby("{ \"name\": \"Guitar\", \"priority\": 1, \"status\": \"PAUSED\" }");
		String session = createSession(hobby, "2026-03-02", 30);
		post(ASSESSMENTS, hobby).body("{ \"level\": 2, \"assessedOn\": \"2026-03-01\" }").exchange()
			.expectStatus().isOk();
		put(HOBBY, hobby).header(IF_MATCH, ifMatch(1)).body("{ \"name\": \"Guitar\", \"priority\": 1, "
				+ "\"status\": \"STOPPED\" }").exchange().expectStatus().isOk();
		post(SESSIONS, hobby).body("{ \"occurredOn\": \"2026-03-03\", \"durationMinutes\": 30 }").exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		put(SESSION, hobby, session).header(IF_MATCH, ifMatch(0))
			.body("{ \"occurredOn\": \"2026-03-02\", \"durationMinutes\": 40 }").exchange()
			.expectStatus().isOk();
		assertThat(ids(SESSIONS, hobby)).containsExactly(session);
		assertThat(getJson(HOBBY, hobby).read("$.currentLevel", Integer.class)).isEqualTo(2);

		delete(HOBBY, hobby).header(IF_MATCH, ifMatch(2)).exchange().expectStatus().isNoContent();
		get(SESSIONS, hobby).exchange().expectStatus().isNotFound();
		assertThat(jdbc.queryForObject("""
				select (select count(*) from atlas.hobby_practice_session where hobby_id = ?::uuid)
				  + (select count(*) from atlas.hobby_level_assessment where hobby_id = ?::uuid)""", Integer.class,
				hobby, hobby)).isZero();
	}

	// BE-8.14 goal clean-up

	@Test
	void deletingGoalsAndNodesClearsHobbyLinksAndKeepsTheHobbies() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Concert");
		String other = createNode(goal, null, "MILESTONE", "Recording");
		String guitar = createHobby("{ \"name\": \"Guitar\", \"priority\": 1, \"goalId\": \"%s\", \"nodeId\": \"%s\" }"
			.formatted(goal, milestone));
		String piano = createHobby("{ \"name\": \"Piano\", \"priority\": 1, \"goalId\": \"%s\", \"nodeId\": \"%s\" }"
			.formatted(goal, other));
		createSession(guitar, "2026-03-02", 30);

		delete("/api/v1/goals/{g}/nodes/{n}", goal, milestone).header(IF_MATCH, ifMatch(nodeVersion(goal, milestone)))
			.exchange()
			.expectStatus().isNoContent();
		get(HOBBY, guitar).exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"goalId\": \"%s\", \"nodeId\": null, \"version\": 1 }".formatted(goal));
		get(HOBBY, piano).exchange().expectBody().json("{ \"nodeId\": \"%s\", \"version\": 0 }".formatted(other));

		delete("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(goalVersion(goal))).exchange()
			.expectStatus().isNoContent();
		get(HOBBY, guitar).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 2 }");
		get(HOBBY, piano).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 1 }");
		assertThat(ids(SESSIONS, guitar)).hasSize(1);
	}

	// BE-8.15 week

	@Test
	void theWeekComparesSessionsWithTheCadenceAndShowsTheCapacityPlanOfTheGoal() {
		String goal = createGoal();
		String node = createNode(goal, null, "MILESTONE", "Concert");
		put("/api/v1/capacity/plans/{g}", goal).header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [ { "minutesPerWeek": 120, "periodFrom": "2026-01-05" },
				  { "nodeId": "%s", "minutesPerWeek": 60, "periodFrom": "2026-03-02", "periodTo": "2026-03-08" } ] }"""
			.formatted(node)).exchange().expectStatus().isOk();
		String guitar = createHobby("{ \"name\": \"Guitar\", \"priority\": 2, \"targetSessionsPerWeek\": 3, "
				+ "\"goalId\": \"%s\" }".formatted(goal));
		String chess = createHobby("{ \"name\": \"Chess\", \"priority\": 1 }");
		String paused = createHobby("{ \"name\": \"Piano\", \"priority\": 1, \"status\": \"PAUSED\" }");
		createSession(guitar, "2026-03-02", 30);
		createSession(guitar, "2026-03-08", 45);
		createSession(guitar, "2026-03-09", 60);
		createSession(guitar, "2026-03-01", 60);
		createSession(paused, "2026-03-04", 60);
		String state = hobbyState();

		DocumentContext week = getJson(WEEK + "?weekOf=2026-03-04");
		assertThat(week.read("$.weekStart", String.class)).isEqualTo("2026-03-02");
		assertThat(week.read("$.weekEnd", String.class)).isEqualTo("2026-03-08");
		assertThat(week.<List<String>>read("$.entries[*].hobbyId")).containsExactly(chess, guitar);
		get(WEEK + "?weekOf=2026-03-08").exchange().expectStatus().isOk().expectBody().json("""
				{ "weekStart": "2026-03-02",
				  "entries": [
				    { "name": "Chess", "targetSessionsPerWeek": null, "sessionsThisWeek": 0, "minutesThisWeek": 0,
				      "plannedMinutes": null },
				    { "name": "Guitar", "targetSessionsPerWeek": 3, "sessionsThisWeek": 2, "minutesThisWeek": 75,
				      "plannedMinutes": 180 } ],
				  "capacityConflicts": [ "NO_AVAILABILITY" ] }""");
		get(WEEK + "?weekOf=2026-03-09").exchange().expectStatus().isOk().expectBody().json("""
				{ "entries": [ { "name": "Chess" },
				  { "name": "Guitar", "sessionsThisWeek": 1, "minutesThisWeek": 60, "plannedMinutes": 120 } ] }""");
		get(WEEK).exchange().expectStatus().isOk().expectBody().jsonPath("$.entries.length()").isEqualTo(2);
		assertThat(hobbyState()).isEqualTo(state);
	}

	private String hobbyState() {
		return jdbc.queryForObject("""
				select string_agg(h.id || ':' || h.version || ':' || h.updated_at, ',' order by h.id)
				  || '|' || (select string_agg(s.id || ':' || s.version, ',' order by s.id)
				             from atlas.hobby_practice_session s where s.owner_id = ?)
				from atlas.hobby h where h.owner_id = ?""", String.class, ownerId(), ownerId());
	}

	private String createHobby(String body) {
		return read(post(HOBBIES).body(body).exchange().expectStatus().isCreated()).read("$.id");
	}

	private String createSession(String hobby, String on, int minutes) {
		return read(post(SESSIONS, hobby)
			.body("{ \"occurredOn\": \"%s\", \"durationMinutes\": %d }".formatted(on, minutes))
			.exchange()
			.expectStatus().isCreated()).read("$.id");
	}

	private RestTestClient.ResponseSpec assess(String hobby, int level, String on) {
		return post(ASSESSMENTS, hobby).body("{ \"level\": %d, \"assessedOn\": \"%s\" }".formatted(level, on))
			.exchange()
			.expectStatus().isOk();
	}

	private List<String> ids(String uri, Object... vars) {
		return getJson(uri, vars).read("$.content[*].id");
	}

	private void assertFieldError(String body, String field, String code) {
		post(HOBBIES).body(body).exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

	private void assertSessionError(String hobby, String body, String field, String code) {
		post(SESSIONS, hobby).body(body).exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

	private static LocalDate todayUtc() {
		return LocalDate.now(ZoneOffset.UTC);
	}

	/** After today everywhere on earth (UTC+14 is at most one day ahead of UTC). */
	private static LocalDate dayAfterTomorrow() {
		return todayUtc().plusDays(2);
	}

}
