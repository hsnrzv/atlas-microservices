package dev.myatlas.relationship;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

/** Relationship API (API-CONTRACT §9.15, BE-8.51…BE-8.52). */
class RelationshipIT extends GoalApiTest {

	private static final String PLANS = "/api/v1/relationship/living-plans";

	private static final String PLAN = "/api/v1/relationship/living-plans/{id}";

	private static final String MOVE = """
			{ "title": " Move in together ", "currentArrangement": "LIVING_ALONE",
			  "targetArrangement": "WITH_PARTNER" }""";

	// BE-8.51 living plans with requirements

	@Test
	void plansKeepWhatTheOwnerEnteredWithTheirRequirementsInOrder() {
		DocumentContext plan = read(post(PLANS).body("""
				{ "title": " Move in together ", "currentArrangement": "LIVING_ALONE",
				  "targetArrangement": "WITH_PARTNER", "targetDate": { "date": "2027-08-17", "precision": "QUARTER" },
				  "notes": "  ", "requirements": [
				    { "text": " Flat with two rooms ", "category": "HOUSING" },
				    { "text": "Notice period agreed", "category": "AGREEMENT", "met": true },
				    { "text": "Budget for deposit", "category": "FINANCIAL", "met": false } ] }""")
			.exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectHeader().exists("Location"));
		assertThat(plan.read("$.title", String.class)).isEqualTo("Move in together");
		assertThat(plan.read("$.status", String.class)).isEqualTo("EXPLORING");
		assertThat(plan.read("$.targetDate.date", String.class)).isEqualTo("2027-07-01");
		assertThat((Object) plan.read("$.notes")).isNull();
		assertThat(plan.<List<String>>read("$.requirements[*].text")).containsExactly("Flat with two rooms",
				"Notice period agreed", "Budget for deposit");
		assertThat(plan.<List<Boolean>>read("$.requirements[*].met")).containsExactly(false, true, false);
		assertThat(plan.read("$.requirementsMet", Integer.class)).isOne();
		assertThat(plan.read("$.requirementsTotal", Integer.class)).isEqualTo(3);
		String id = plan.read("$.id");
		get(PLAN, id).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("{ \"requirementsMet\": 1, \"requirementsTotal\": 3 }");

		DocumentContext replaced = read(put(PLAN, id).header(IF_MATCH, ifMatch(0)).body("""
				{ "title": "Move in together", "currentArrangement": "LIVING_ALONE",
				  "targetArrangement": "WITH_PARTNER", "status": "IN_PROGRESS", "notes": "Near both jobs",
				  "requirements": [
				    { "text": "Budget for deposit", "category": "FINANCIAL", "met": true },
				    { "text": "Flat with two rooms", "category": "HOUSING", "met": true } ] }""")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\""));
		assertThat(replaced.read("$.status", String.class)).isEqualTo("IN_PROGRESS");
		assertThat((Object) replaced.read("$.targetDate")).isNull();
		assertThat(replaced.read("$.notes", String.class)).isEqualTo("Near both jobs");
		assertThat(replaced.<List<String>>read("$.requirements[*].text")).containsExactly("Budget for deposit",
				"Flat with two rooms");
		assertThat(replaced.<List<String>>read("$.requirements[*].category")).containsExactly("FINANCIAL", "HOUSING");
		assertThat(replaced.read("$.requirementsMet", Integer.class)).isEqualTo(2);
		assertThat(replaced.read("$.requirementsTotal", Integer.class)).isEqualTo(2);
		assertThat(getJson(PLAN, id).<List<String>>read("$.requirements[*].text")).containsExactly(
				"Budget for deposit", "Flat with two rooms");
		put(PLAN, id).header(IF_MATCH, ifMatch(1)).body(MOVE).exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"requirements\": [], \"requirementsMet\": 0, \"requirementsTotal\": 0, "
					+ "\"version\": 2 }");
		assertThat(count(id)).isZero();

		put(PLAN, id).header(IF_MATCH, ifMatch(0)).body(MOVE).exchange().expectStatus().isEqualTo(412);
		put(PLAN, id).body(MOVE).exchange().expectStatus().isEqualTo(428);
		delete(PLAN, id).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isEqualTo(412);
		delete(PLAN, id).header(IF_MATCH, ifMatch(2)).exchange().expectStatus().isNoContent();
		get(PLAN, id).exchange().expectStatus().isNotFound();
	}

	@Test
	void invalidPlansAreRejectedWithFieldPaths() {
		assertFieldError("""
				{ "title": "Stay", "currentArrangement": "SHARED_FLAT", "targetArrangement": "SHARED_FLAT" }""",
				"targetArrangement", "Different");
		assertFieldError("""
				{ "title": " ", "currentArrangement": "LIVING_ALONE", "targetArrangement": "WITH_PARTNER" }""",
				"title", "NotBlank");
		assertFieldError("""
				{ "title": "Move", "currentArrangement": "LIVING_ALONE", "targetArrangement": "WITH_PARTNER",
				  "targetDate": { "date": "2027-06-01", "precision": "APPROXIMATE" } }""", "targetDate.precision",
				"InvalidEnum");
		assertFieldError("""
				{ "title": "Move", "currentArrangement": "LIVING_ALONE", "targetArrangement": "WITH_PARTNER",
				  "requirements": [ { "text": "Flat", "category": "HOUSING" }, { "text": " ", "category": "OTHER" } ] }""",
				"requirements[1].text", "NotBlank");
		assertFieldError("""
				{ "title": "Move", "currentArrangement": "LIVING_ALONE", "targetArrangement": "WITH_PARTNER",
				  "requirements": [ { "text": "Flat" } ] }""", "requirements[0].category", "NotNull");
		assertFieldError("""
				{ "title": "Move", "currentArrangement": "LIVING_ALONE", "targetArrangement": "WITH_PARTNER",
				  "requirements": [ { "text": "%s", "category": "OTHER" } ] }""".formatted("x".repeat(301)),
				"requirements[0].text", "Size");
		post(PLANS).body("""
				{ "title": "Rethink", "currentArrangement": "OTHER", "targetArrangement": "OTHER" }""")
			.exchange()
			.expectStatus().isCreated();
	}

	@Test
	void aPlanHasAtMostFiftyRequirements() {
		post(PLANS).body(withRequirements(51)).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		String id = read(post(PLANS).body(withRequirements(50)).exchange().expectStatus().isCreated()).read("$.id");
		assertThat(count(id)).isEqualTo(50);
		put(PLAN, id).header(IF_MATCH, ifMatch(0)).body(withRequirements(51)).exchange().expectStatus().isEqualTo(422);
		assertThat(getJson(PLAN, id).<List<String>>read("$.requirements[*].text")).hasSize(50).startsWith("R0", "R1");
	}

	@Test
	void plansAreListedByLastUpdateAndFiltered() {
		String goal = createGoal();
		String exploring = createPlan(MOVE);
		String planned = createPlan(MOVE.replace("}", ", \"status\": \"PLANNED\", \"goalId\": \"%s\" }".formatted(goal)));
		String done = createPlan(MOVE.replace("}", ", \"status\": \"DONE\" }"));
		assertThat(ids(PLANS)).containsExactly(done, planned, exploring);
		put(PLAN, exploring).header(IF_MATCH, ifMatch(0)).body(MOVE).exchange().expectStatus().isOk();
		assertThat(ids(PLANS)).containsExactly(exploring, done, planned);
		assertThat(ids(PLANS + "?status=PLANNED&status=DONE")).containsExactly(done, planned);
		assertThat(ids(PLANS + "?goalId=" + goal)).containsExactly(planned);
		assertThat(ids(PLANS + "?goalId=" + goal + "&status=DONE")).isEmpty();
		assertThat(ids(PLANS + "?sort=title,asc&sort=createdAt,asc")).containsExactly(exploring, planned, done);
	}

	@Test
	void plansLinkToTheOwnersGoalsAndNodes() {
		String goal = createGoal();
		String step = createNode(goal, null, "MILESTONE", "Signed lease");
		String foreignNode = createNode(createGoal(), null, "MILESTONE", "Elsewhere");
		post(PLANS).body(link(null, step)).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("goalId");
		post(PLANS).body(link(randomId(), null)).exchange().expectStatus().isNotFound();
		post(PLANS).body(link(goal, foreignNode)).exchange().expectStatus().isNotFound();
		String plan = createPlan(link(goal, step));
		get(PLAN, plan).exchange().expectBody().json("{ \"goalId\": \"%s\", \"nodeId\": \"%s\" }".formatted(goal, step));

		post("/api/v1/goals/{id}/archive", goal).exchange().expectStatus().isOk();
		put(PLAN, plan).header(IF_MATCH, ifMatch(0)).body(link(goal, step)).exchange().expectStatus().isOk();
		post(PLANS).body(link(goal, null)).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
	}

	// BE-8.52 impacts and goal clean-up

	@Test
	void impactsAreTheFinanceImpactsOfThePlansGoalReadOnly() {
		String goal = createGoal();
		String otherGoal = createGoal();
		String plan = createPlan(link(goal, null));
		String unlinked = createPlan(MOVE);
		String rent = createImpact(goal, "New rent", "EXPENSE", "1400", "MONTHLY", "2027-09-01", "PLANNED");
		String deposit = createImpact(goal, "Deposit", "ONE_TIME_COST", "4200", "ONE_TIME", "2027-08-01", "COMMITTED");
		createImpact(otherGoal, "Elsewhere", "EXPENSE", "10", "MONTHLY", "2027-01-01", "PLANNED");

		DocumentContext impacts = getJson(PLAN + "/impacts", plan);
		assertThat(impacts.<List<String>>read("$[*].impactId")).containsExactly(deposit, rent);
		assertThat(impacts.<List<String>>read("$[*].state")).containsExactly("COMMITTED", "PLANNED");
		assertThat(impacts.read("$[1].money.amount", String.class)).isEqualTo("1400.00");
		assertThat(impacts.read("$[1].category", String.class)).isEqualTo("EXPENSE");
		assertThat(getJson(PLAN + "/impacts", unlinked).<List<Object>>read("$")).isEmpty();
		get(PLAN + "/impacts", randomId()).exchange().expectStatus().isNotFound();
		assertThat(getJson(PLAN, plan).read("$.version", Integer.class)).isZero();
	}

	@Test
	void deletingGoalsAndNodesClearsPlanLinks() {
		String goal = createGoal();
		String lease = createNode(goal, null, "MILESTONE", "Signed lease");
		String keys = createNode(goal, null, "MILESTONE", "Keys");
		String plan = createPlan(link(goal, lease).replace("}", ", \"requirements\": [ { \"text\": \"Flat\", "
				+ "\"category\": \"HOUSING\", \"met\": true } ] }"));
		String other = createPlan(link(goal, keys));

		delete("/api/v1/goals/{g}/nodes/{n}", goal, lease).header(IF_MATCH, ifMatch(nodeVersion(goal, lease)))
			.exchange()
			.expectStatus().isNoContent();
		get(PLAN, plan).exchange()
			.expectBody().json("{ \"goalId\": \"%s\", \"nodeId\": null, \"version\": 1 }".formatted(goal));
		get(PLAN, other).exchange().expectBody().json("{ \"nodeId\": \"%s\", \"version\": 0 }".formatted(keys));

		delete("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(goalVersion(goal)))
			.exchange()
			.expectStatus().isNoContent();
		get(PLAN, plan).exchange()
			.expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 2, \"requirementsMet\": 1 }");
		get(PLAN, other).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 1 }");
		assertThat(getJson(PLAN + "/impacts", plan).<List<Object>>read("$")).isEmpty();
	}

	private String createImpact(String goal, String title, String category, String amount, String frequency,
			String from, String state) {
		return read(post("/api/v1/finance/goal-impacts").header("Idempotency-Key", randomId()).body("""
				{ "goalId": "%s", "title": "%s", "category": "%s", "money": { "amount": "%s", "currency": "EUR" },
				  "frequency": "%s", "effectiveFrom": { "date": "%s", "precision": "DAY" }, "state": "%s" }"""
			.formatted(goal, title, category, amount, frequency, from, state))
			.exchange()
			.expectStatus().isCreated()).read("$.id");
	}

	private String createPlan(String body) {
		return read(post(PLANS).body(body).exchange().expectStatus().isCreated()).read("$.id");
	}

	private static String link(String goalId, String nodeId) {
		return """
				{ "title": "Move", "currentArrangement": "WITH_FAMILY", "targetArrangement": "LIVING_ALONE",
				  "goalId": %s, "nodeId": %s }""".formatted(json(goalId), json(nodeId));
	}

	private static String json(String id) {
		return id == null ? "null" : "\"" + id + "\"";
	}

	private static String withRequirements(int count) {
		String requirements = IntStream.range(0, count)
			.mapToObj(i -> "{ \"text\": \"R%d\", \"category\": \"PRACTICAL\" }".formatted(i))
			.collect(Collectors.joining(", "));
		return MOVE.replace("}", ", \"requirements\": [ " + requirements + " ] }");
	}

	private int count(String planId) {
		Integer count = jdbc.queryForObject(
				"select count(*) from atlas.relationship_plan_requirement where plan_id = ?::uuid", Integer.class,
				planId);
		return count == null ? 0 : count;
	}

	private List<String> ids(String uri) {
		return getJson(uri).read("$.content[*].id");
	}

	private void assertFieldError(String body, String field, String code) {
		post(PLANS).body(body).exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

}
