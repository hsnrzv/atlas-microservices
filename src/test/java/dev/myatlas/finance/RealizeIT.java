package dev.myatlas.finance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import com.jayway.jsonpath.DocumentContext;
import org.junit.jupiter.api.Test;

import dev.myatlas.goals.GoalApiTest;

class RealizeIT extends GoalApiTest {

	private static final String URI = ImpactsIT.URI;

	private static final String BASELINE = "/api/v1/finance/baseline";

	private String impact(String body) {
		return read(post(URI).header("Idempotency-Key", randomId()).body(body).exchange().expectStatus().isCreated())
			.read("$.id");
	}

	private static String impactBody(String goal, String category, String frequency, String currency) {
		return """
				{ "goalId": "%s", "title": "Planned %s", "category": "%s",
				  "money": { "amount": "250", "currency": "%s" }, "frequency": "%s",
				  "effectiveFrom": { "date": "2027-04-01", "precision": "MONTH" },
				  "effectiveTo": { "date": "2027-10-01", "precision": "QUARTER" }, "notes": "from the goal" }"""
			.formatted(goal, category, category, currency, frequency);
	}

	private DocumentContext realize(String impact, long version, String body) {
		var request = post(URI + "/{id}/realize", impact).header("Idempotency-Key", randomId())
			.header(IF_MATCH, ifMatch(version));
		if (body != null) {
			request.body(body);
		}
		return read(request.exchange().expectStatus().isOk());
	}

	private DocumentContext baseline() {
		return read(get(BASELINE).exchange().expectStatus().isOk());
	}

	@Test
	void anExpenseBecomesAnActualExpenseOnce() {
		String goal = createGoal();
		String impact = impact(ImpactsIT.rent(goal));

		DocumentContext realized = read(post(URI + "/{id}/realize", impact).header("Idempotency-Key", randomId())
			.header(IF_MATCH, ifMatch(0))
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\""));
		assertThat(realized.read("$.state", String.class)).isEqualTo("REALIZED");
		assertThat(realized.read("$.realizedAt", String.class)).isNotNull();
		assertThat(realized.read("$.baselineItem.type", String.class)).isEqualTo("EXPENSE");
		String item = realized.read("$.baselineItem.id");

		DocumentContext actual = baseline();
		assertThat(actual.read("$.version", Integer.class)).isEqualTo(1);
		assertThat(actual.read("$.expenses.length()", Integer.class)).isOne();
		assertThat(actual.read("$.expenses[0].id", String.class)).isEqualTo(item);
		assertThat(actual.read("$.expenses[0].originImpactId", String.class)).isEqualTo(impact);
		assertThat(actual.read("$.expenses[0].category", String.class)).isEqualTo("RENT");
		assertThat(actual.read("$.expenses[0].name", String.class)).isEqualTo("Rent in Munich");
		assertThat(actual.read("$.expenses[0].money.amount", String.class)).isEqualTo("1400.00");
		assertThat(actual.read("$.expenses[0].frequency", String.class)).isEqualTo("MONTHLY");
		assertThat(actual.read("$.expenses[0].effectiveFrom", String.class)).isEqualTo("2027-01-01");

		get(URI + "/{id}", impact).exchange()
			.expectBody().jsonPath("$.baselineItem.id").isEqualTo(item);
		get(URI + "?state=REALIZED").exchange()
			.expectBody().jsonPath("$.content[0].baselineItem.type").isEqualTo("EXPENSE");

		post(URI + "/{id}/realize", impact).header("Idempotency-Key", randomId()).header(IF_MATCH, ifMatch(1))
			.exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		patch(URI + "/{id}", impact).header(IF_MATCH, ifMatch(1)).body("{ \"title\": \"Other\" }").exchange()
			.expectStatus().isEqualTo(422);
		assertThat(baseline().read("$.expenses.length()", Integer.class)).isOne();
	}

	@Test
	void requiresAKeyAndTheCurrentVersionAndReplays() {
		String impact = impact(ImpactsIT.rent(createGoal()));
		post(URI + "/{id}/realize", impact).header(IF_MATCH, ifMatch(0)).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("Idempotency-Key");
		post(URI + "/{id}/realize", impact).header("Idempotency-Key", randomId()).exchange()
			.expectStatus().isEqualTo(428);
		post(URI + "/{id}/realize", impact).header("Idempotency-Key", randomId()).header(IF_MATCH, ifMatch(3))
			.exchange()
			.expectStatus().isEqualTo(412);
		post(URI + "/{id}/realize", UUID.randomUUID()).header("Idempotency-Key", randomId())
			.header(IF_MATCH, ifMatch(0))
			.exchange()
			.expectStatus().isNotFound();

		String key = randomId();
		String first = read(post(URI + "/{id}/realize", impact).header("Idempotency-Key", key)
			.header(IF_MATCH, ifMatch(0))
			.exchange()
			.expectStatus().isOk()).read("$.baselineItem.id");
		String replay = read(post(URI + "/{id}/realize", impact).header("Idempotency-Key", key)
			.header(IF_MATCH, ifMatch(0))
			.exchange()
			.expectStatus().isOk()).read("$.baselineItem.id");
		assertThat(replay).isEqualTo(first);
		assertThat(baseline().read("$.expenses.length()", Integer.class)).isOne();
	}

	@Test
	void eachCategoryRealisesIntoItsList() {
		String goal = createGoal();
		DocumentContext income = realize(impact(impactBody(goal, "INCOME", "ONE_TIME", "EUR")), 0, null);
		assertThat(income.read("$.baselineItem.type", String.class)).isEqualTo("INCOME_SOURCE");
		DocumentContext debt = realize(impact(impactBody(goal, "DEBT_SERVICE", "MONTHLY", "EUR")), 0, null);
		assertThat(debt.read("$.baselineItem.type", String.class)).isEqualTo("EXPENSE");
		DocumentContext saving = realize(impact(impactBody(goal, "SAVINGS", "MONTHLY", "EUR")), 0, null);
		assertThat(saving.read("$.baselineItem.type", String.class)).isEqualTo("SAVING_POSITION");
		DocumentContext asset = realize(impact(impactBody(goal, "ASSET", "ONE_TIME", "EUR")), 0, "{}");
		assertThat(asset.read("$.baselineItem.type", String.class)).isEqualTo("SAVING_POSITION");
		DocumentContext cost = realize(impact(impactBody(goal, "ONE_TIME_COST", "ONE_TIME", "EUR")), 0, null);
		assertThat(cost.read("$.state", String.class)).isEqualTo("REALIZED");
		assertThat(cost.read("$.baselineItem", String.class)).isNull();

		DocumentContext actual = baseline();
		assertThat(actual.read("$.version", Integer.class)).isEqualTo(4);
		assertThat(actual.read("$.incomeSources[0].kind", String.class)).isEqualTo("OTHER");
		assertThat(actual.read("$.incomeSources[0].basis", String.class)).isEqualTo("UNKNOWN");
		assertThat(actual.read("$.incomeSources[0].frequency", String.class)).isEqualTo("ONE_TIME");
		assertThat(actual.read("$.incomeSources[0].effectiveFrom", String.class)).isEqualTo("2027-04-01");
		assertThat(actual.read("$.incomeSources[0].effectiveTo", String.class)).isEqualTo("2027-12-31");
		assertThat(actual.read("$.incomeSources[0].notes", String.class)).isEqualTo("from the goal");
		assertThat(actual.read("$.expenses[0].category", String.class)).isEqualTo("DEBT_SERVICE");
		assertThat(actual.read("$.savingPositions[0].kind", String.class)).isEqualTo("CONTRIBUTION");
		assertThat(actual.read("$.savingPositions[0].category", String.class)).isEqualTo("OTHER");
		assertThat(actual.read("$.savingPositions[1].kind", String.class)).isEqualTo("BALANCE");
		assertThat(actual.read("$.savingPositions[1].valuationDate", String.class)).isEqualTo("2027-04-01");
		assertThat(actual.read("$.savingPositions[1].frequency", String.class)).isNull();
		assertThat(actual.read("$.savingPositions[1].effectiveFrom", String.class)).isNull();
	}

	@Test
	void linksAnExistingBaselineItem() {
		put(BASELINE).header(IF_MATCH, ifMatch(0)).body("""
				{ "incomeSources": [], "savingPositions": [],
				  "expenses": [
				    { "category": "RENT", "money": { "amount": "1100", "currency": "EUR" }, "frequency": "MONTHLY",
				      "effectiveFrom": "2026-01-01" },
				    { "category": "GYM", "money": { "amount": "30", "currency": "USD" }, "frequency": "MONTHLY",
				      "effectiveFrom": "2026-01-01" } ] }""").exchange().expectStatus().isOk();
		DocumentContext actual = baseline();
		String rent = actual.read("$.expenses[0].id");
		String gym = actual.read("$.expenses[1].id");
		String goal = createGoal();
		String impact = impact(ImpactsIT.rent(goal));

		post(URI + "/{id}/realize", impact).header("Idempotency-Key", randomId()).header(IF_MATCH, ifMatch(0))
			.body("{ \"baselineItemId\": \"" + randomId() + "\" }")
			.exchange()
			.expectStatus().isNotFound();
		post(URI + "/{id}/realize", impact).header("Idempotency-Key", randomId()).header(IF_MATCH, ifMatch(0))
			.body("{ \"baselineItemId\": \"" + gym + "\" }")
			.exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("CURRENCY_MISMATCH");

		DocumentContext realized = realize(impact, 0, "{ \"baselineItemId\": \"" + rent + "\" }");
		assertThat(realized.read("$.baselineItem.id", String.class)).isEqualTo(rent);
		actual = baseline();
		assertThat(actual.read("$.version", Integer.class)).isEqualTo(2);
		assertThat(actual.read("$.expenses.length()", Integer.class)).isEqualTo(2);
		assertThat(actual.read("$.expenses[0].originImpactId", String.class)).isEqualTo(impact);
		assertThat(actual.read("$.expenses[0].money.amount", String.class)).isEqualTo("1100.00");

		String second = impact(ImpactsIT.rent(goal));
		post(URI + "/{id}/realize", second).header("Idempotency-Key", randomId()).header(IF_MATCH, ifMatch(0))
			.body("{ \"baselineItemId\": \"" + rent + "\" }")
			.exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");

		// Replacing the baseline keeps the link of an item that stays.
		put(BASELINE).header(IF_MATCH, ifMatch(2)).body("""
				{ "incomeSources": [], "savingPositions": [],
				  "expenses": [
				    { "id": "%s", "category": "RENT", "money": { "amount": "1150", "currency": "EUR" },
				      "frequency": "MONTHLY", "effectiveFrom": "2026-01-01" } ] }""".formatted(rent))
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.expenses[0].originImpactId").isEqualTo(impact);
	}

	@Test
	void customImpactsAndCategoriesWithoutItemsAreRules() {
		String goal = createGoal();
		post(URI + "/{id}/realize", impact(ImpactsIT.DEGREE.formatted(goal).replace("ONE_TIME_COST", "EXPENSE")))
			.header("Idempotency-Key", randomId())
			.header(IF_MATCH, ifMatch(0))
			.exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		post(URI + "/{id}/realize", impact(impactBody(goal, "LIABILITY", "ONE_TIME", "EUR")))
			.header("Idempotency-Key", randomId())
			.header(IF_MATCH, ifMatch(0))
			.body("{ \"baselineItemId\": \"" + randomId() + "\" }")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("baselineItemId");
		assertThat(baseline().read("$.version", Integer.class)).isZero();
	}

	@Test
	void removingARealisedImpactKeepsTheActualItem() {
		String goal = createGoal();
		String deleted = impact(ImpactsIT.rent(goal));
		realize(deleted, 0, null);
		String other = createGoal();
		realize(impact(ImpactsIT.rent(other)), 0, null);

		delete(URI + "/{id}", deleted).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isNoContent();
		delete("/api/v1/goals/{g}", other).header(IF_MATCH, ifMatch(goalVersion(other))).exchange()
			.expectStatus().isNoContent();

		DocumentContext actual = baseline();
		assertThat(actual.read("$.version", Integer.class)).isEqualTo(4);
		assertThat(actual.read("$.expenses.length()", Integer.class)).isEqualTo(2);
		assertThat(actual.read("$.expenses[0].originImpactId", String.class)).isNull();
		assertThat(actual.read("$.expenses[1].originImpactId", String.class)).isNull();
	}

}
