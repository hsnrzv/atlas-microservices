package dev.myatlas.finance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import dev.myatlas.ApiIntegrationTest;

class BaselineIT extends ApiIntegrationTest {

	private static final String URI = "/api/v1/finance/baseline";

	private static final String FULL = """
			{
			  "incomeSources": [
			    { "name": " Salary ", "kind": "EMPLOYMENT", "money": { "amount": "3200.5", "currency": "EUR" },
			      "frequency": "MONTHLY", "basis": "NET", "effectiveFrom": "2026-01-01" }
			  ],
			  "expenses": [
			    { "category": "RENT", "money": { "amount": "1100", "currency": "EUR" }, "frequency": "MONTHLY",
			      "effectiveFrom": "2026-01-01", "notes": "  " },
			    { "category": "INSURANCE", "name": "Liability", "money": { "amount": "60", "currency": "EUR" },
			      "frequency": "YEARLY", "effectiveFrom": "2026-03-01", "effectiveTo": "2027-02-28" }
			  ],
			  "savingPositions": [
			    { "category": "ETF", "kind": "BALANCE", "money": { "amount": "12000", "currency": "EUR" },
			      "valuationDate": "2026-01-31" },
			    { "category": "ETF", "name": "Monthly plan", "kind": "CONTRIBUTION",
			      "money": { "amount": "250", "currency": "EUR" }, "frequency": "MONTHLY",
			      "effectiveFrom": "2026-02-01" }
			  ]
			}""";

	@Test
	void emptyBeforeTheFirstWrite() {
		get(URI).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody()
			.jsonPath("$.incomeSources.length()").isEqualTo(0)
			.jsonPath("$.expenses.length()").isEqualTo(0)
			.jsonPath("$.savingPositions.length()").isEqualTo(0)
			.jsonPath("$.updatedAt").doesNotExist()
			.jsonPath("$.version").isEqualTo(0);
		assertThat(jdbc.queryForObject("select count(*) from atlas.finance_baseline where owner_id = ?",
				Integer.class, ownerId())).isZero();
	}

	@Test
	void putReplacesTheWholeBaseline() {
		put(URI).header(IF_MATCH, ifMatch(0)).body(FULL).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody()
			.jsonPath("$.version").isEqualTo(1)
			.jsonPath("$.updatedAt").isNotEmpty()
			.jsonPath("$.incomeSources[0].name").isEqualTo("Salary")
			.jsonPath("$.incomeSources[0].money.amount").isEqualTo("3200.50")
			.jsonPath("$.incomeSources[0].basis").isEqualTo("NET")
			.jsonPath("$.incomeSources[0].originImpactId").doesNotExist()
			.jsonPath("$.expenses[0].category").isEqualTo("RENT")
			.jsonPath("$.expenses[0].notes").doesNotExist()
			.jsonPath("$.expenses[1].name").isEqualTo("Liability")
			.jsonPath("$.expenses[1].effectiveTo").isEqualTo("2027-02-28")
			.jsonPath("$.savingPositions[0].kind").isEqualTo("BALANCE")
			.jsonPath("$.savingPositions[0].valuationDate").isEqualTo("2026-01-31")
			.jsonPath("$.savingPositions[1].frequency").isEqualTo("MONTHLY");

		get(URI).exchange()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().jsonPath("$.expenses.length()").isEqualTo(2);
	}

	@Test
	void itemsWithAnIdAreUpdatedOthersAddedAndMissingOnesRemoved() {
		put(URI).header(IF_MATCH, ifMatch(0)).body(FULL).exchange().expectStatus().isOk();
		String rent = jdbc.queryForObject(
				"select id::text from atlas.finance_expense where owner_id = ? and category = 'RENT'", String.class,
				ownerId());

		put(URI).header(IF_MATCH, ifMatch(1)).body("""
				{ "incomeSources": [], "savingPositions": [],
				  "expenses": [
				    { "category": "GYM", "money": { "amount": "30", "currency": "EUR" }, "frequency": "MONTHLY",
				      "effectiveFrom": "2026-01-01" },
				    { "id": "%s", "category": "RENT", "money": { "amount": "1150.00", "currency": "EUR" },
				      "frequency": "MONTHLY", "effectiveFrom": "2026-04-01" }
				  ] }""".formatted(rent))
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"2\"")
			.expectBody()
			.jsonPath("$.incomeSources.length()").isEqualTo(0)
			.jsonPath("$.savingPositions.length()").isEqualTo(0)
			.jsonPath("$.expenses.length()").isEqualTo(2)
			.jsonPath("$.expenses[0].category").isEqualTo("GYM")
			.jsonPath("$.expenses[1].id").isEqualTo(rent)
			.jsonPath("$.expenses[1].money.amount").isEqualTo("1150.00")
			.jsonPath("$.expenses[1].effectiveFrom").isEqualTo("2026-04-01");
		assertThat(jdbc.queryForObject("select count(*) from atlas.finance_expense where owner_id = ?",
				Integer.class, ownerId())).isEqualTo(2);
		assertThat(jdbc.queryForObject("select count(*) from atlas.finance_income_source where owner_id = ?",
				Integer.class, ownerId())).isZero();
	}

	@Test
	void putRequiresTheCurrentVersion() {
		put(URI).body(FULL).exchange().expectStatus().isEqualTo(428);
		put(URI).header(IF_MATCH, ifMatch(3)).body(FULL).exchange()
			.expectStatus().isEqualTo(412)
			.expectHeader().valueEquals("ETag", "\"0\"");
		put(URI).header(IF_MATCH, ifMatch(0)).body(FULL).exchange().expectStatus().isOk();
		put(URI).header(IF_MATCH, ifMatch(0)).body(FULL).exchange().expectStatus().isEqualTo(412);
	}

	@Test
	void unknownAndDuplicateIdsAreRejected() {
		put(URI).header(IF_MATCH, ifMatch(0)).body(FULL).exchange().expectStatus().isOk();
		String rent = jdbc.queryForObject(
				"select id::text from atlas.finance_expense where owner_id = ? and category = 'RENT'", String.class,
				ownerId());
		String expense = """
				{ "id": "%s", "category": "RENT", "money": { "amount": "1", "currency": "EUR" },
				  "frequency": "MONTHLY", "effectiveFrom": "2026-01-01" }""";

		put(URI).header(IF_MATCH, ifMatch(1)).body("""
				{ "incomeSources": [ { "id": "%s", "name": "X", "kind": "OTHER",
				    "money": { "amount": "1", "currency": "EUR" }, "frequency": "MONTHLY", "basis": "GROSS",
				    "effectiveFrom": "2026-01-01" } ],
				  "expenses": [ %s, %s ], "savingPositions": [] }"""
			.formatted(rent, expense.formatted(rent), expense.formatted(rent)))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[?(@.field == 'incomeSources[0].id')].code").isEqualTo("Unknown")
			.jsonPath("$.errors[?(@.field == 'expenses[1].id')].code").isEqualTo("Duplicate");
	}

	@Test
	void invalidItemsAreFieldErrors() {
		put(URI).header(IF_MATCH, ifMatch(0)).body("""
				{ "incomeSources": [ { "name": " ", "kind": "EMPLOYMENT",
				    "money": { "amount": "10.001", "currency": "EUR" }, "frequency": "CUSTOM",
				    "effectiveFrom": "2026-02-01", "effectiveTo": "2026-01-01" } ],
				  "expenses": [ { "category": "RENT", "money": { "amount": "-5", "currency": "EUR" },
				    "frequency": "MONTHLY", "effectiveFrom": "2026-02-01", "effectiveTo": "2026-01-01" } ],
				  "savingPositions": [] }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[?(@.field == 'incomeSources[0].frequency')].code").isEqualTo("InvalidEnum");

		put(URI).header(IF_MATCH, ifMatch(0)).body("""
				{ "incomeSources": [ { "name": " ", "kind": "EMPLOYMENT",
				    "money": { "amount": "10.001", "currency": "EUR" }, "frequency": "MONTHLY",
				    "effectiveFrom": "2026-02-01", "effectiveTo": "2026-01-01" } ],
				  "expenses": [ { "category": "RENT", "money": { "amount": "-5", "currency": "JPY" },
				    "frequency": "MONTHLY", "effectiveFrom": "2026-02-01" },
				    { "category": "RENT", "money": { "amount": "1.5", "currency": "JPY" },
				    "frequency": "MONTHLY", "effectiveFrom": "2026-02-01" } ],
				  "savingPositions": [] }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[?(@.field == 'incomeSources[0].name')].code").isEqualTo("NotBlank")
			.jsonPath("$.errors[?(@.field == 'incomeSources[0].basis')].code").isEqualTo("NotNull");

		put(URI).header(IF_MATCH, ifMatch(0)).body("""
				{ "incomeSources": [ { "name": "Salary", "kind": "EMPLOYMENT", "basis": "UNKNOWN",
				    "money": { "amount": "10.001", "currency": "EUR" }, "frequency": "MONTHLY",
				    "effectiveFrom": "2026-02-01", "effectiveTo": "2026-01-01" } ],
				  "expenses": [ { "category": "RENT", "money": { "amount": "-5", "currency": "JPY" },
				    "frequency": "MONTHLY", "effectiveFrom": "2026-02-01" },
				    { "category": "RENT", "money": { "amount": "1.5", "currency": "JPY" },
				    "frequency": "MONTHLY", "effectiveFrom": "2026-02-01" } ],
				  "savingPositions": [] }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[?(@.field == 'incomeSources[0].money.amount')].code").isEqualTo("Scale")
			.jsonPath("$.errors[?(@.field == 'incomeSources[0].effectiveTo')].code").isEqualTo("Period")
			.jsonPath("$.errors[?(@.field == 'expenses[0].money.amount')].code").isEqualTo("Min")
			.jsonPath("$.errors[?(@.field == 'expenses[1].money.amount')].code").isEqualTo("Scale");
		get(URI).exchange().expectHeader().valueEquals("ETag", "\"0\"");
	}

	@Test
	void savingPositionShapeDependsOnKind() {
		put(URI).header(IF_MATCH, ifMatch(0)).body("""
				{ "incomeSources": [], "expenses": [],
				  "savingPositions": [
				    { "category": "CASH", "kind": "BALANCE", "money": { "amount": "1", "currency": "EUR" },
				      "frequency": "MONTHLY", "effectiveFrom": "2026-01-01", "effectiveTo": "2026-02-01" },
				    { "category": "CASH", "kind": "CONTRIBUTION", "money": { "amount": "1", "currency": "EUR" },
				      "valuationDate": "2026-01-01", "effectiveTo": "2026-02-01" },
				    { "category": "CASH", "kind": "CONTRIBUTION", "money": { "amount": "1", "currency": "EUR" },
				      "frequency": "WEEKLY", "effectiveFrom": "2026-03-01", "effectiveTo": "2026-02-01" }
				  ] }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors.length()").isEqualTo(8)
			.jsonPath("$.errors[?(@.field == 'savingPositions[0].valuationDate')].code").isEqualTo("NotNull")
			.jsonPath("$.errors[?(@.field == 'savingPositions[0].frequency')].code").isEqualTo("Null")
			.jsonPath("$.errors[?(@.field == 'savingPositions[0].effectiveFrom')].code").isEqualTo("Null")
			.jsonPath("$.errors[?(@.field == 'savingPositions[0].effectiveTo')].code").isEqualTo("Null")
			.jsonPath("$.errors[?(@.field == 'savingPositions[1].frequency')].code").isEqualTo("NotNull")
			.jsonPath("$.errors[?(@.field == 'savingPositions[1].effectiveFrom')].code").isEqualTo("NotNull")
			.jsonPath("$.errors[?(@.field == 'savingPositions[1].valuationDate')].code").isEqualTo("Null")
			.jsonPath("$.errors[?(@.field == 'savingPositions[2].effectiveTo')].code").isEqualTo("Period");
	}

	@Test
	void listsAreRequired() {
		put(URI).header(IF_MATCH, ifMatch(0)).body("{}").exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[?(@.field == 'incomeSources')].code").isEqualTo("NotNull")
			.jsonPath("$.errors[?(@.field == 'expenses')].code").isEqualTo("NotNull")
			.jsonPath("$.errors[?(@.field == 'savingPositions')].code").isEqualTo("NotNull");
	}

}
