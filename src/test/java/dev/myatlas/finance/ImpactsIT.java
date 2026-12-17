package dev.myatlas.finance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import com.jayway.jsonpath.DocumentContext;
import org.junit.jupiter.api.Test;

import dev.myatlas.goals.GoalApiTest;

class ImpactsIT extends GoalApiTest {

	static final String URI = "/api/v1/finance/goal-impacts";

	static final String DEGREE = """
			{ "goalId": "%s", "title": "Tuition", "category": "ONE_TIME_COST",
			  "money": { "amount": "1000", "currency": "EUR" }, "frequency": "CUSTOM",
			  "schedule": [
			    { "date": "2027-03-01", "money": { "amount": "400.00", "currency": "EUR" } },
			    { "date": "2027-09-01", "money": { "amount": "600", "currency": "EUR" } } ],
			  "effectiveFrom": { "date": "2027-02-14", "precision": "MONTH" },
			  "effectiveTo": { "date": "2029-07-01", "precision": "MONTH" },
			  "confidence": { "low": { "amount": "900", "currency": "EUR" }, "high": { "amount": "1500", "currency": "EUR" } },
			  "notes": "Part-time master's" }""";

	private String createImpact(String body) {
		return read(post(URI).header("Idempotency-Key", randomId()).body(body).exchange().expectStatus().isCreated())
			.read("$.id");
	}

	static String rent(String goalId) {
		return """
				{ "goalId": "%s", "title": "Rent in Munich", "category": "EXPENSE",
				  "money": { "amount": "1400", "currency": "EUR" }, "frequency": "MONTHLY",
				  "effectiveFrom": { "date": "2027-01-01", "precision": "DAY" }, "state": "SCENARIO",
				  "accountCategory": "RENT" }""".formatted(goalId);
	}

	@Test
	void createsAPlannedImpactWithASchedule() {
		String goal = createGoal();
		String node = createNode(goal, null, "MILESTONE", "Enrol");
		DocumentContext impact = read(post(URI).header("Idempotency-Key", randomId())
			.body(DEGREE.formatted(goal).replace("\"title\": \"Tuition\"",
					"\"title\": \" Tuition \", \"nodeId\": \"" + node + "\""))
			.exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectHeader().value("Location", location -> assertThat(location).contains(URI + "/")));
		assertThat(impact.read("$.goalId", String.class)).isEqualTo(goal);
		assertThat(impact.read("$.nodeId", String.class)).isEqualTo(node);
		assertThat(impact.read("$.title", String.class)).isEqualTo("Tuition");
		assertThat(impact.read("$.money.amount", String.class)).isEqualTo("1000.00");
		assertThat(impact.read("$.confidence.high.amount", String.class)).isEqualTo("1500.00");
		assertThat(impact.read("$.schedule[0].date", String.class)).isEqualTo("2027-03-01");
		assertThat(impact.read("$.schedule[1].money.amount", String.class)).isEqualTo("600.00");
		assertThat(impact.read("$.effectiveFrom.date", String.class)).isEqualTo("2027-02-01");
		assertThat(impact.read("$.state", String.class)).isEqualTo("PLANNED");
		assertThat(impact.read("$.realizedAt", String.class)).isNull();
		assertThat(impact.read("$.baselineItem", String.class)).isNull();

		get(URI + "/{id}", impact.read("$.id", String.class)).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().jsonPath("$.notes").isEqualTo("Part-time master's");
		get("/api/v1/finance/baseline").exchange().expectBody().jsonPath("$.version").isEqualTo(0);
	}

	@Test
	void createRequiresAnIdempotencyKeyAndReplaysIt() {
		String goal = createGoal();
		post(URI).body(rent(goal)).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("Idempotency-Key");
		String key = randomId();
		String first = read(post(URI).header("Idempotency-Key", key).body(rent(goal)).exchange()
			.expectStatus().isCreated()).read("$.id");
		String second = read(post(URI).header("Idempotency-Key", key).body(rent(goal)).exchange()
			.expectStatus().isCreated()).read("$.id");
		assertThat(second).isEqualTo(first);
		post(URI).header("Idempotency-Key", key).body(rent(goal).replace("1400", "1500")).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("IDEMPOTENCY_KEY_REUSED");
	}

	@Test
	void goalAndNodeMustExistAndTheGoalMustNotBeArchived() {
		String goal = createGoal();
		post(URI).header("Idempotency-Key", randomId()).body(rent(randomId())).exchange()
			.expectStatus().isNotFound();
		String otherGoal = createGoal();
		String foreignNode = createNode(otherGoal, null, "MILESTONE", "Elsewhere");
		post(URI).header("Idempotency-Key", randomId())
			.body(rent(goal).replace("\"title\"", "\"nodeId\": \"" + foreignNode + "\", \"title\""))
			.exchange()
			.expectStatus().isNotFound();
		post("/api/v1/goals/{id}/archive", goal).exchange().expectStatus().isOk();
		post(URI).header("Idempotency-Key", randomId()).body(rent(goal)).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
	}

	@Test
	void invalidCombinationsAreFieldErrors() {
		String goal = createGoal();
		post(URI).header("Idempotency-Key", randomId()).body("""
				{ "goalId": "%s", "title": "Car", "category": "ASSET",
				  "money": { "amount": "100.001", "currency": "EUR" }, "frequency": "MONTHLY",
				  "effectiveFrom": { "date": "2027-01-01", "precision": "DAY" } }""".formatted(goal))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[?(@.field == 'money.amount')].code").isEqualTo("Scale");

		post(URI).header("Idempotency-Key", randomId()).body("""
				{ "goalId": "%s", "title": "Car", "category": "ASSET",
				  "money": { "amount": "100", "currency": "EUR" }, "frequency": "MONTHLY",
				  "schedule": [ { "date": "2027-01-01", "money": { "amount": "100", "currency": "EUR" } } ],
				  "confidence": { "low": { "amount": "120", "currency": "EUR" }, "high": { "amount": "150", "currency": "EUR" } },
				  "effectiveFrom": { "date": "2027-02-01", "precision": "DAY" },
				  "effectiveTo": { "date": "2027-01-01", "precision": "DAY" },
				  "accountCategory": "RENT" }""".formatted(goal))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[?(@.field == 'frequency')].code").isEqualTo("Frequency")
			.jsonPath("$.errors[?(@.field == 'schedule')].code").isEqualTo("Null")
			.jsonPath("$.errors[?(@.field == 'confidence')].code").isEqualTo("Range")
			.jsonPath("$.errors[?(@.field == 'effectiveTo')].code").isEqualTo("Period")
			.jsonPath("$.errors[?(@.field == 'accountCategory')].code").isEqualTo("InvalidEnum");

		post(URI).header("Idempotency-Key", randomId()).body("""
				{ "goalId": "%s", "title": "Fees", "category": "ONE_TIME_COST",
				  "money": { "amount": "100", "currency": "EUR" }, "frequency": "CUSTOM",
				  "schedule": [ { "date": "2026-12-31", "money": { "amount": "50", "currency": "EUR" } },
				                { "date": "2027-02-01", "money": { "amount": "30", "currency": "EUR" } },
				                { "date": "2027-02-01", "money": { "amount": "0", "currency": "EUR" } } ],
				  "effectiveFrom": { "date": "2027-01-01", "precision": "YEAR" }, "accountCategory": "OTHER" }"""
			.formatted(goal))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[?(@.field == 'schedule[0].date')].code").isEqualTo("Period")
			.jsonPath("$.errors[?(@.field == 'schedule[2].date')].code").isEqualTo("Duplicate")
			.jsonPath("$.errors[?(@.field == 'schedule[2].money.amount')].code").isEqualTo("Positive")
			.jsonPath("$.errors[?(@.field == 'schedule')].code").isEqualTo("Sum")
			.jsonPath("$.errors[?(@.field == 'accountCategory')].code").isEqualTo("Null");

		post(URI).header("Idempotency-Key", randomId()).body("""
				{ "goalId": "%s", "title": "Fees", "category": "ONE_TIME_COST",
				  "money": { "amount": "100", "currency": "EUR" }, "frequency": "CUSTOM", "schedule": [],
				  "effectiveFrom": { "date": "2027-01-01", "precision": "DAY" } }""".formatted(goal))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[?(@.field == 'schedule')].code").isEqualTo("Size");
	}

	@Test
	void foreignCurrenciesAreACurrencyMismatch() {
		String goal = createGoal();
		post(URI).header("Idempotency-Key", randomId()).body(DEGREE.formatted(goal)
			.replace("{ \"amount\": \"600\", \"currency\": \"EUR\" }", "{ \"amount\": \"600\", \"currency\": \"USD\" }"))
			.exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("CURRENCY_MISMATCH");
	}

	@Test
	void listFiltersByGoalStateAndCategory() {
		String goal = createGoal();
		String other = createGoal();
		createImpact(DEGREE.formatted(goal));
		String rent = createImpact(rent(goal));
		createImpact(rent(other));

		get(URI + "?goalId={g}", goal).exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.page.totalElements").isEqualTo(2)
			.jsonPath("$.content[0].title").isEqualTo("Rent in Munich")
			.jsonPath("$.content[1].title").isEqualTo("Tuition");
		get(URI + "?goalId={g}&state=SCENARIO&category=EXPENSE,INCOME", goal).exchange()
			.expectBody()
			.jsonPath("$.page.totalElements").isEqualTo(1)
			.jsonPath("$.content[0].id").isEqualTo(rent);
		get(URI + "?state=COMMITTED").exchange().expectBody().jsonPath("$.page.totalElements").isEqualTo(0);
		get(URI + "?sort=title,desc").exchange().expectBody().jsonPath("$.content[0].title").isEqualTo("Tuition");
	}

	@Test
	void patchChangesTheImpactAsAWhole() {
		String goal = createGoal();
		String id = createImpact(DEGREE.formatted(goal));

		patch(URI + "/{id}", id).header(IF_MATCH, ifMatch(0)).body("""
				{ "money": { "amount": "1200", "currency": "USD" }, "confidence": null,
				  "schedule": [ { "date": "2027-03-01", "money": { "amount": "1200", "currency": "USD" } } ],
				  "state": "COMMITTED", "notes": " " }""")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody()
			.jsonPath("$.money.currency").isEqualTo("USD")
			.jsonPath("$.confidence").doesNotExist()
			.jsonPath("$.schedule.length()").isEqualTo(1)
			.jsonPath("$.schedule[0].money.currency").isEqualTo("USD")
			.jsonPath("$.state").isEqualTo("COMMITTED")
			.jsonPath("$.notes").doesNotExist();

		patch(URI + "/{id}", id).header(IF_MATCH, ifMatch(1)).body("""
				{ "frequency": "ONE_TIME", "schedule": null, "title": null, "state": "REALIZED" }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("state");
		patch(URI + "/{id}", id).header(IF_MATCH, ifMatch(1)).body("""
				{ "frequency": "ONE_TIME", "schedule": null, "title": null }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[?(@.field == 'title')].code").isEqualTo("NotNull");
		patch(URI + "/{id}", id).header(IF_MATCH, ifMatch(1)).body("""
				{ "frequency": "ONE_TIME", "schedule": null }""")
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.schedule.length()").isEqualTo(0);
		assertThat(jdbc.queryForObject(
				"select count(*) from atlas.finance_goal_impact_schedule_item where impact_id = ?::uuid",
				Integer.class, id)).isZero();

		patch(URI + "/{id}", id).body("{ \"title\": \"X\" }").exchange().expectStatus().isEqualTo(428);
		patch(URI + "/{id}", id).header(IF_MATCH, ifMatch(1)).body("{ \"title\": \"X\" }").exchange()
			.expectStatus().isEqualTo(412);
		patch(URI + "/{id}", id).header(IF_MATCH, ifMatch(2))
			.body("{ \"nodeId\": \"" + randomId() + "\" }").exchange()
			.expectStatus().isNotFound();
	}

	@Test
	void deleteRequiresTheCurrentVersion() {
		String id = createImpact(rent(createGoal()));
		delete(URI + "/{id}", id).exchange().expectStatus().isEqualTo(428);
		delete(URI + "/{id}", id).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isNoContent();
		get(URI + "/{id}", id).exchange().expectStatus().isNotFound();
	}

	@Test
	void deletingTheGoalOrNodeCleansUp() {
		String goal = createGoal();
		String node = createNode(goal, null, "MILESTONE", "Move");
		String impact = createImpact(rent(goal).replace("\"title\"", "\"nodeId\": \"" + node + "\", \"title\""));
		createImpact(DEGREE.formatted(goal));

		delete("/api/v1/goals/{g}/nodes/{n}", goal, node).header(IF_MATCH, ifMatch(nodeVersion(goal, node)))
			.exchange()
			.expectStatus().isNoContent();
		get(URI + "/{id}", impact).exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.nodeId").doesNotExist()
			.jsonPath("$.version").isEqualTo(1);

		delete("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(goalVersion(goal))).exchange()
			.expectStatus().isNoContent();
		assertThat(jdbc.queryForObject("select count(*) from atlas.finance_goal_impact where owner_id = ?",
				Integer.class, ownerId())).isZero();
	}

	@Test
	void unknownImpactsAreNotFound() {
		get(URI + "/{id}", UUID.randomUUID()).exchange().expectStatus().isNotFound();
	}

}
