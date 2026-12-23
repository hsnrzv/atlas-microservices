package dev.myatlas.career;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

/** Career API (API-CONTRACT §9.10, BE-8.01…BE-8.04). */
class CareerIT extends GoalApiTest {

	private static final String PROFILE = "/api/v1/career/profile";

	private static final String SKILLS = "/api/v1/career/skills";

	private static final String SKILL = "/api/v1/career/skills/{id}";

	private static final String ASSESSMENTS = "/api/v1/career/skills/{id}/assessments";

	private static final String ITEMS = "/api/v1/career/learning-items";

	private static final String ITEM = "/api/v1/career/learning-items/{id}";

	// BE-8.01 profile

	@Test
	void profileIsEmptyWithVersionZeroBeforeTheFirstWrite() {
		get(PROFILE).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("""
					{ "currentRole": null, "targetRole": null, "goalId": null, "notes": null, "version": 0 }""");
	}

	@Test
	void putReplacesTheProfileWithIfMatch() {
		String goal = createGoal();
		String body = """
				{ "currentRole": " Backend developer ", "targetRole": "Solution architect", "goalId": "%s",
				  "notes": " " }""".formatted(goal);
		put(PROFILE).body(body).exchange()
			.expectStatus().isEqualTo(428)
			.expectBody().jsonPath("$.code").isEqualTo("PRECONDITION_REQUIRED");
		put(PROFILE).header(IF_MATCH, ifMatch(0)).body(body).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().json("""
					{ "currentRole": "Backend developer", "targetRole": "Solution architect", "goalId": "%s",
					  "notes": null, "version": 1 }""".formatted(goal));
		put(PROFILE).header(IF_MATCH, ifMatch(0)).body("{}").exchange().expectStatus().isEqualTo(412);
		put(PROFILE).header(IF_MATCH, ifMatch(1)).body("{ \"goalId\": \"%s\" }".formatted(randomId())).exchange()
			.expectStatus().isNotFound();
		put(PROFILE).header(IF_MATCH, ifMatch(1)).body("{}").exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"currentRole\": null, \"goalId\": null, \"version\": 2 }");
	}

	// BE-8.02 skills and assessments

	@Test
	void skillsAreCreatedListedByNameAndUniqueIgnoringCase() {
		String kubernetes = createSkill("{ \"name\": \"Kubernetes\", \"category\": \"Cloud\", \"targetLevel\": 4 }");
		createSkill("{ \"name\": \"Java\" }");
		get(SKILL, kubernetes).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("""
					{ "name": "Kubernetes", "category": "Cloud", "targetLevel": 4, "currentLevel": null,
					  "gap": null, "lastAssessedOn": null, "assessments": [], "version": 0 }""");
		assertThat(getJson(SKILLS).<List<String>>read("$.content[*].name")).containsExactly("Java", "Kubernetes");
		post(SKILLS).body("{ \"name\": \" kubernetes \" }").exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		put(SKILL, kubernetes).header(IF_MATCH, ifMatch(0)).body("{ \"name\": \"java\" }").exchange()
			.expectStatus().isEqualTo(422);
		put(SKILL, kubernetes).header(IF_MATCH, ifMatch(0)).body("{ \"name\": \"KUBERNETES\" }").exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"name\": \"KUBERNETES\", \"category\": null, \"targetLevel\": null, \"version\": 1 }");
	}

	@Test
	void theCurrentLevelIsTheLatestAssessmentAndTheGapIsDerived() {
		String skill = createSkill("{ \"name\": \"System design\", \"targetLevel\": 4 }");
		assess(skill, 3, "2026-03-01").expectHeader().valueEquals("ETag", "\"1\"");
		DocumentContext afterOlder = read(assess(skill, 1, "2025-09-01"));
		assertThat(afterOlder.read("$.currentLevel", Integer.class)).isEqualTo(3);
		assertThat(afterOlder.read("$.gap", Integer.class)).isOne();
		assertThat(afterOlder.read("$.lastAssessedOn", String.class)).isEqualTo("2026-03-01");
		assertThat(afterOlder.<List<Integer>>read("$.assessments[*].level")).containsExactly(3, 1);

		DocumentContext sameDay = read(assess(skill, 5, "2026-03-01"));
		assertThat(sameDay.read("$.currentLevel", Integer.class)).isEqualTo(5);
		assertThat(sameDay.read("$.gap", Integer.class)).isZero();
		assertThat(sameDay.read("$.version", Integer.class)).isEqualTo(3);

		String latest = sameDay.read("$.assessments[0].id");
		delete(SKILL + "/assessments/{a}", skill, latest).exchange().expectStatus().isEqualTo(428);
		delete(SKILL + "/assessments/{a}", skill, latest).header(IF_MATCH, ifMatch(2)).exchange()
			.expectStatus().isEqualTo(412);
		delete(SKILL + "/assessments/{a}", skill, latest).header(IF_MATCH, ifMatch(3)).exchange()
			.expectStatus().isNoContent();
		delete(SKILL + "/assessments/{a}", skill, latest).header(IF_MATCH, ifMatch(4)).exchange()
			.expectStatus().isNotFound();
		DocumentContext after = getJson(SKILL, skill);
		assertThat(after.read("$.currentLevel", Integer.class)).isEqualTo(3);
		assertThat(after.read("$.version", Integer.class)).isEqualTo(4);

		post(ASSESSMENTS, skill).body("{ \"level\": 6, \"assessedOn\": \"2026-03-01\" }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("level");
		post(ASSESSMENTS, randomId()).body("{ \"level\": 2, \"assessedOn\": \"2026-03-01\" }").exchange()
			.expectStatus().isNotFound();
	}

	@Test
	void skillsLinkToTheOwnersGoalsAndNodes() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Certified");
		String otherGoal = createGoal();
		String foreignNode = createNode(otherGoal, null, "MILESTONE", "Elsewhere");
		post(SKILLS).body("{ \"name\": \"A\", \"nodeId\": \"%s\" }".formatted(milestone)).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("goalId");
		post(SKILLS).body("{ \"name\": \"A\", \"goalId\": \"%s\" }".formatted(randomId())).exchange()
			.expectStatus().isNotFound();
		post(SKILLS).body("{ \"name\": \"A\", \"goalId\": \"%s\", \"nodeId\": \"%s\" }".formatted(goal, foreignNode))
			.exchange()
			.expectStatus().isNotFound();
		String skill = createSkill("{ \"name\": \"A\", \"goalId\": \"%s\", \"nodeId\": \"%s\" }".formatted(goal,
				milestone));
		createSkill("{ \"name\": \"B\" }");
		assertThat(getJson(SKILLS + "?goalId={g}", goal).<List<String>>read("$.content[*].id")).containsExactly(skill);

		post("/api/v1/goals/{id}/archive", goal).exchange().expectStatus().isOk();
		put(SKILL, skill).header(IF_MATCH, ifMatch(0))
			.body("{ \"name\": \"A2\", \"goalId\": \"%s\", \"nodeId\": \"%s\" }".formatted(goal, milestone))
			.exchange()
			.expectStatus().isOk();
		post(SKILLS).body("{ \"name\": \"C\", \"goalId\": \"%s\" }".formatted(goal)).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
	}

	// BE-8.03 learning items

	@Test
	void learningItemsKeepWhatTheOwnerEntered() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Certified");
		String skill = createSkill("{ \"name\": \"Kubernetes\" }");
		DocumentContext item = read(post(ITEMS).body("""
				{ "kind": "CERTIFICATION", "title": " CKA ", "provider": "CNCF",
				  "url": "https://training.linuxfoundation.org/certification/cka/", "goalId": "%s", "nodeId": "%s",
				  "targetDate": { "date": "2026-08-17", "precision": "QUARTER" },
				  "cost": { "amount": "445", "currency": "USD" }, "prerequisites": "Linux basics",
				  "skillIds": [ "%s" ] }""".formatted(goal, milestone, skill))
			.exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectHeader().exists("Location"));
		assertThat(item.read("$.title", String.class)).isEqualTo("CKA");
		assertThat(item.read("$.status", String.class)).isEqualTo("PLANNED");
		assertThat(item.read("$.targetDate.date", String.class)).isEqualTo("2026-07-01");
		assertThat(item.read("$.cost.amount", String.class)).isEqualTo("445.00");
		assertThat(item.<List<String>>read("$.skillIds")).containsExactly(skill);
		String id = item.read("$.id");

		put(ITEM, id).header(IF_MATCH, ifMatch(0))
			.body("{ \"kind\": \"CERTIFICATION\", \"title\": \"CKA\", \"status\": \"COMPLETED\", "
					+ "\"completedOn\": \"2026-08-20\" }")
			.exchange()
			.expectStatus().isOk()
			.expectBody().json("""
					{ "status": "COMPLETED", "completedOn": "2026-08-20", "goalId": null, "cost": null,
					  "skillIds": [], "version": 1 }""");
		put(ITEM, id).header(IF_MATCH, ifMatch(0)).body("{ \"kind\": \"BOOK\", \"title\": \"x\" }").exchange()
			.expectStatus().isEqualTo(412);
		delete(ITEM, id).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isNoContent();
		get(ITEM, id).exchange().expectStatus().isNotFound();
	}

	@Test
	void invalidLearningItemsAreRejected() {
		assertFieldError("{ \"kind\": \"BOOK\", \"title\": \"x\", \"url\": \"javascript:alert(1)\" }", "url",
				"Pattern");
		assertFieldError("{ \"kind\": \"BOOK\", \"title\": \"x\", \"status\": \"COMPLETED\" }", "completedOn",
				"NotNull");
		assertFieldError("{ \"kind\": \"BOOK\", \"title\": \"x\", \"completedOn\": \"2026-01-01\" }", "completedOn",
				"Null");
		assertFieldError("{ \"kind\": \"BOOK\", \"title\": \"x\", \"cost\": { \"amount\": \"-1\", \"currency\": \"EUR\" } }",
				"cost.amount", "Min");
		String skill = createSkill("{ \"name\": \"Java\" }");
		assertFieldError("{ \"kind\": \"BOOK\", \"title\": \"x\", \"skillIds\": [ \"%s\", \"%s\" ] }".formatted(skill,
				skill), "skillIds[1]", "Duplicate");
		post(ITEMS).body("{ \"kind\": \"BOOK\", \"title\": \"x\", \"skillIds\": [ \"%s\" ] }".formatted(randomId()))
			.exchange()
			.expectStatus().isNotFound();
	}

	@Test
	void learningItemsAreFilteredAndLoseDeletedSkills() {
		String goal = createGoal();
		String java = createSkill("{ \"name\": \"Java\" }");
		String sql = createSkill("{ \"name\": \"SQL\" }");
		String book = createItem(("{ \"kind\": \"BOOK\", \"title\": \"Effective Java\", \"goalId\": \"%s\", "
				+ "\"skillIds\": [ \"%s\" ] }").formatted(goal, java));
		String course = createItem(("{ \"kind\": \"COURSE\", \"title\": \"SQL course\", \"status\": \"IN_PROGRESS\", "
				+ "\"skillIds\": [ \"%s\", \"%s\" ] }").formatted(java, sql));
		String project = createItem("{ \"kind\": \"PRACTICE_PROJECT\", \"title\": \"Side project\" }");

		assertThat(ids(ITEMS)).containsExactly(book, course, project);
		assertThat(ids(ITEMS + "?goalId=" + goal)).containsExactly(book);
		assertThat(ids(ITEMS + "?kind=COURSE&kind=PRACTICE_PROJECT")).containsExactly(course, project);
		assertThat(ids(ITEMS + "?status=PLANNED")).containsExactly(book, project);
		assertThat(ids(ITEMS + "?skillId=" + java)).containsExactly(book, course);
		assertThat(ids(ITEMS + "?skillId=" + sql + "&status=IN_PROGRESS")).containsExactly(course);

		delete(SKILL, java).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isNoContent();
		assertThat(getJson(ITEM, course).<List<String>>read("$.skillIds")).containsExactly(sql);
		assertThat(ids(ITEMS + "?skillId=" + java)).isEmpty();
	}

	// BE-8.04 goal clean-up

	@Test
	void deletingGoalsAndNodesClearsCareerLinks() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Certified");
		String other = createNode(goal, null, "MILESTONE", "Promoted");
		put(PROFILE).header(IF_MATCH, ifMatch(0)).body("{ \"goalId\": \"%s\" }".formatted(goal)).exchange()
			.expectStatus().isOk();
		String skill = createSkill("{ \"name\": \"Go\", \"goalId\": \"%s\", \"nodeId\": \"%s\" }".formatted(goal,
				milestone));
		String item = createItem(("{ \"kind\": \"COURSE\", \"title\": \"Go course\", \"goalId\": \"%s\", "
				+ "\"nodeId\": \"%s\" }").formatted(goal, other));

		delete("/api/v1/goals/{g}/nodes/{n}", goal, milestone).header(IF_MATCH, ifMatch(nodeVersion(goal, milestone)))
			.exchange()
			.expectStatus().isNoContent();
		get(SKILL, skill).exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"goalId\": \"%s\", \"nodeId\": null, \"version\": 1 }".formatted(goal));
		get(ITEM, item).exchange().expectBody().json("{ \"nodeId\": \"%s\", \"version\": 0 }".formatted(other));

		delete("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(goalVersion(goal)))
			.exchange()
			.expectStatus().isNoContent();
		get(PROFILE).exchange().expectBody().json("{ \"goalId\": null, \"version\": 2 }");
		get(SKILL, skill).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 2 }");
		get(ITEM, item).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 1 }");
	}

	private String createSkill(String body) {
		return read(post(SKILLS).body(body).exchange().expectStatus().isCreated()).read("$.id");
	}

	private String createItem(String body) {
		return read(post(ITEMS).body(body).exchange().expectStatus().isCreated()).read("$.id");
	}

	private org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec assess(String skill, int level,
			String on) {
		return post(ASSESSMENTS, skill).body("{ \"level\": %d, \"assessedOn\": \"%s\" }".formatted(level, on))
			.exchange()
			.expectStatus().isOk();
	}

	private List<String> ids(String uri) {
		return getJson(uri).read("$.content[*].id");
	}

	private void assertFieldError(String body, String field, String code) {
		post(ITEMS).body(body).exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

}
