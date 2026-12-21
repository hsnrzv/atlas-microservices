package dev.myatlas.finance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jayway.jsonpath.DocumentContext;
import org.junit.jupiter.api.Test;

import dev.myatlas.goals.GoalApiTest;

/** The §7.3 projection with the degree and the move examples (Gate 6). */
class ProjectionIT extends GoalApiTest {

	private static final String URI = "/api/v1/finance/projections";

	private static final String BASELINE = """
			{ "incomeSources": [
			    { "name": "Salary", "kind": "EMPLOYMENT", "money": { "amount": "3000", "currency": "EUR" },
			      "frequency": "MONTHLY", "basis": "NET", "effectiveFrom": "2026-01-01" } ],
			  "expenses": [
			    { "category": "RENT", "money": { "amount": "1100", "currency": "EUR" }, "frequency": "MONTHLY",
			      "effectiveFrom": "2026-01-01" },
			    { "category": "STREAMING", "money": { "amount": "10", "currency": "USD" }, "frequency": "MONTHLY",
			      "effectiveFrom": "2026-01-01" } ],
			  "savingPositions": [
			    { "category": "ETF", "kind": "BALANCE", "money": { "amount": "12000", "currency": "EUR" },
			      "valuationDate": "2026-12-31" },
			    { "category": "ETF", "kind": "CONTRIBUTION", "money": { "amount": "250", "currency": "EUR" },
			      "frequency": "MONTHLY", "effectiveFrom": "2026-01-01" } ] }""";

	private static final String SIDE_JOB = """
			{ "goalId": "%s", "title": "Tutoring", "category": "INCOME", "state": "COMMITTED",
			  "money": { "amount": "200", "currency": "EUR" }, "frequency": "MONTHLY",
			  "effectiveFrom": { "date": "2027-02-01", "precision": "MONTH" } }""";

	private String impact(String body) {
		return read(post(ImpactsIT.URI).header("Idempotency-Key", randomId()).body(body).exchange()
			.expectStatus().isCreated()).read("$.id");
	}

	private DocumentContext project(String query) {
		return read(get(URI + query).exchange().expectStatus().isOk());
	}

	private static Map<String, Object> input(DocumentContext projection, String id) {
		List<Map<String, Object>> found = projection.read("$.inputs[?(@.id == '" + id + "')]");
		assertThat(found).hasSize(1);
		return found.get(0);
	}

	private static String figure(DocumentContext projection, String currency, int month, String figure) {
		return projection.read("$.currencies[?(@.currency == '" + currency + "')].months[" + month + "].figures."
				+ figure + ".amount", List.class).get(0).toString();
	}

	@Test
	void baselineAndCommittedImpactsWithoutAScenario() {
		put("/api/v1/finance/baseline").header(IF_MATCH, ifMatch(0)).body(BASELINE).exchange().expectStatus().isOk();
		String goal = createGoal();
		String degree = impact(ImpactsIT.DEGREE.formatted(goal));
		String move = impact(ImpactsIT.rent(goal));
		String tutoring = impact(SIDE_JOB.formatted(goal));

		DocumentContext projection = project("?from=2027-01&months=12");
		assertThat(projection.read("$.from", String.class)).isEqualTo("2027-01");
		assertThat(projection.read("$.months", Integer.class)).isEqualTo(12);
		assertThat(projection.read("$.scenario", Object.class)).isNull();
		assertThat(projection.read("$.baselineVersion", Integer.class)).isEqualTo(1);
		assertThat(projection.read("$.calculationVersion", String.class)).isEqualTo("1");
		assertThat(projection.read("$.currencies[*].currency", List.class)).containsExactly("EUR", "USD");
		assertThat(projection.read("$.assumptions.length()", Integer.class)).isGreaterThan(3);

		assertThat(figure(projection, "EUR", 0, "income")).isEqualTo("3000.00");
		assertThat(figure(projection, "EUR", 0, "expenses")).isEqualTo("1100.00");
		assertThat(figure(projection, "EUR", 0, "savings")).isEqualTo("250.00");
		assertThat(figure(projection, "EUR", 0, "goalIncome")).isEqualTo("0.00");
		assertThat(figure(projection, "EUR", 0, "net")).isEqualTo("1900.00");
		assertThat(figure(projection, "EUR", 0, "netAfterSavings")).isEqualTo("1650.00");
		assertThat(figure(projection, "EUR", 1, "goalIncome")).isEqualTo("200.00");
		assertThat(figure(projection, "EUR", 1, "net")).isEqualTo("2100.00");
		assertThat(figure(projection, "USD", 0, "net")).isEqualTo("-10.00");
		assertThat(projection.read("$.currencies[0].totals.goalIncome.amount", String.class)).isEqualTo("2200.00");
		assertThat(projection.read("$.currencies[0].totals.net.amount", String.class)).isEqualTo("25000.00");

		assertThat(input(projection, degree)).containsEntry("excludedReason", "NOT_COMMITTED")
			.containsEntry("line", null);
		assertThat(input(projection, move)).containsEntry("excludedReason", "NOT_COMMITTED");
		assertThat(input(projection, tutoring)).containsEntry("line", "GOAL_INCOME")
			.containsEntry("state", "COMMITTED")
			.containsEntry("goalId", goal)
			.containsEntry("version", 0);
		assertThat((List<?>) input(projection, tutoring).get("amounts")).hasSize(11);
		List<Map<String, Object>> balances = projection.read("$.inputs[?(@.category == 'ETF')]");
		assertThat(balances).extracting(balance -> balance.get("excludedReason"))
			.containsExactlyInAnyOrder("NOT_CASH_FLOW", null);
	}

	@Test
	void aScenarioAddsItsSelectedImpacts() {
		put("/api/v1/finance/baseline").header(IF_MATCH, ifMatch(0)).body(BASELINE).exchange().expectStatus().isOk();
		String goal = createGoal();
		String degree = impact(ImpactsIT.DEGREE.formatted(goal));
		String move = impact(ImpactsIT.rent(goal));
		String scenario = read(post("/api/v1/finance/scenarios")
			.body("{ \"name\": \"Study\", \"assumptionNotes\": \"Part-time\", \"impactIds\": [\"" + degree + "\"] }")
			.exchange()
			.expectStatus().isCreated()).read("$.id");

		DocumentContext projection = project("?from=2027-01&months=12&scenarioId=" + scenario);
		assertThat(projection.read("$.scenario.name", String.class)).isEqualTo("Study");
		assertThat(projection.read("$.scenario.assumptionNotes", String.class)).isEqualTo("Part-time");
		assertThat(projection.read("$.scenario.version", Integer.class)).isZero();
		assertThat(figure(projection, "EUR", 2, "goalCosts")).isEqualTo("400.00");
		assertThat(figure(projection, "EUR", 2, "net")).isEqualTo("1500.00");
		assertThat(figure(projection, "EUR", 8, "goalCosts")).isEqualTo("600.00");
		assertThat(projection.read("$.currencies[0].totals.goalCosts.amount", String.class)).isEqualTo("1000.00");
		assertThat(input(projection, degree)).containsEntry("line", "GOAL_COSTS").containsEntry("excludedReason", null);
		assertThat(input(projection, move)).containsEntry("excludedReason", "NOT_IN_SCENARIO");

		// Outside the projected months, the selected impact has nothing to add.
		DocumentContext later = project("?from=2030-01&months=3&scenarioId=" + scenario);
		assertThat(input(later, degree)).containsEntry("excludedReason", "OUTSIDE_PERIOD");

		// Gate 6: modelling the degree and the move leaves the actual baseline unchanged.
		DocumentContext baseline = read(get("/api/v1/finance/baseline").exchange().expectStatus().isOk());
		assertThat(baseline.read("$.version", Integer.class)).isEqualTo(1);
		assertThat(baseline.read("$.expenses[*].category", List.class)).containsExactly("RENT", "STREAMING");
		assertThat(baseline.read("$.expenses[0].money.amount", String.class)).isEqualTo("1100.00");
	}

	@Test
	void realisedImpactsCountOnlyThroughTheirBaselineItem() {
		String goal = createGoal();
		String tutoring = impact(SIDE_JOB.formatted(goal));
		post(ImpactsIT.URI + "/{id}/realize", tutoring).header("Idempotency-Key", randomId())
			.header(IF_MATCH, ifMatch(0))
			.exchange()
			.expectStatus().isOk();

		DocumentContext projection = project("?from=2027-01&months=3");
		assertThat(input(projection, tutoring)).containsEntry("excludedReason", "REALIZED");
		assertThat(figure(projection, "EUR", 1, "income")).isEqualTo("200.00");
		assertThat(figure(projection, "EUR", 1, "goalIncome")).isEqualTo("0.00");
		assertThat(projection.read("$.currencies[0].totals.income.amount", String.class)).isEqualTo("400.00");
	}

	@Test
	void emptyAndInvalidRequests() {
		DocumentContext empty = project("");
		assertThat(empty.read("$.from", String.class)).matches("\\d{4}-\\d{2}");
		assertThat(empty.read("$.months", Integer.class)).isEqualTo(12);
		assertThat(empty.read("$.currencies.length()", Integer.class)).isZero();
		assertThat(empty.read("$.inputs.length()", Integer.class)).isZero();

		get(URI + "?months=0").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("months");
		get(URI + "?months=121").exchange().expectStatus().isBadRequest();
		get(URI + "?from=2027-13").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("from");
		get(URI + "?from=2027-1").exchange().expectStatus().isBadRequest();
		get(URI + "?scenarioId=" + UUID.randomUUID()).exchange().expectStatus().isNotFound();
	}

}
