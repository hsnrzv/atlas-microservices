package dev.myatlas.property;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

/** Property API (API-CONTRACT §9.14, BE-8.41…BE-8.44). */
class PropertyIT extends GoalApiTest {

	private static final String CANDIDATES = "/api/v1/property/candidates";

	private static final String CANDIDATE = "/api/v1/property/candidates/{id}";

	private static final String EVALUATION = "/api/v1/property/candidates/{id}/evaluation";

	private static final String FULL = """
			{ "title": " Two-room flat ", "locationLabel": "Leipzig", "listingUrl": "https://example.org/listing/1",
			  "stage": "VIEWED", "currency": "EUR", "purchasePrice": "240000", "livingAreaSqm": "62.5",
			  "expectedMonthlyRent": "850", "vacancyPercent": "4", "estimateDate": "2026-12-01",
			  "notes": "South-facing balcony",
			  "costItems": [
			    { "label": "Transfer tax", "kind": "ONE_TIME", "amount": "13200" },
			    { "label": "Notary", "kind": "ONE_TIME", "amount": "2400" },
			    { "label": "Service charges", "kind": "MONTHLY", "amount": "120" },
			    { "label": "Insurance", "kind": "YEARLY", "amount": "600" } ],
			  "financingOptions": [
			    { "label": "Bank A", "principal": "190000", "annualInterestPercent": "3.6", "termMonths": 360,
			      "repayment": "ANNUITY", "selected": true },
			    { "label": "Bank B", "principal": "190000", "annualInterestPercent": "3.6", "termMonths": 120,
			      "repayment": "INTEREST_ONLY" } ] }""";

	// BE-8.41 candidates

	@Test
	void candidatesKeepWhatTheOwnerEntered() {
		DocumentContext created = read(post(CANDIDATES).body(FULL).exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectHeader().exists("Location"));
		assertThat(created.read("$.title", String.class)).isEqualTo("Two-room flat");
		assertThat(created.read("$.purchasePrice", String.class)).isEqualTo("240000.00");
		assertThat(created.read("$.livingAreaSqm", String.class)).isEqualTo("62.50");
		assertThat(created.read("$.vacancyPercent", String.class)).isEqualTo("4.00");
		assertThat(created.<List<String>>read("$.costItems[*].label")).containsExactly("Transfer tax", "Notary",
				"Service charges", "Insurance");
		assertThat(created.read("$.costItems[0].amount", String.class)).isEqualTo("13200.00");
		assertThat(created.read("$.financingOptions[0].annualInterestPercent", String.class)).isEqualTo("3.600");
		assertThat(created.<List<Boolean>>read("$.financingOptions[*].selected")).containsExactly(true, false);
		String id = created.read("$.id");

		get(CANDIDATE, id).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("""
					{ "stage": "VIEWED", "currency": "EUR", "estimateDate": "2026-12-01", "goalId": null,
					  "version": 0 }""");
		put(CANDIDATE, id).body("{ \"title\": \"x\", \"currency\": \"EUR\" }").exchange()
			.expectStatus().isEqualTo(428);
		put(CANDIDATE, id).header(IF_MATCH, ifMatch(0)).body("{ \"title\": \"Minimal\", \"currency\": \"JPY\" }")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().json("""
					{ "title": "Minimal", "stage": "IDEA", "currency": "JPY", "purchasePrice": null,
					  "costItems": [], "financingOptions": [], "notes": null, "version": 1 }""");
		put(CANDIDATE, id).header(IF_MATCH, ifMatch(0)).body("{ \"title\": \"x\", \"currency\": \"EUR\" }")
			.exchange()
			.expectStatus().isEqualTo(412);
		delete(CANDIDATE, id).exchange().expectStatus().isEqualTo(428);
		delete(CANDIDATE, id).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isNoContent();
		get(CANDIDATE, id).exchange().expectStatus().isNotFound();
		assertThat(jdbc.queryForObject("select count(*) from atlas.property_cost_item where candidate_id = ?::uuid",
				Integer.class, id)).isZero();
	}

	@Test
	void candidatesAreListedByLastChangeAndFiltered() {
		String goal = createGoal();
		String idea = createCandidate("{ \"title\": \"A\", \"currency\": \"EUR\" }");
		String viewed = createCandidate("""
				{ "title": "B", "currency": "EUR", "stage": "VIEWED", "goalId": "%s" }""".formatted(goal));
		String rejected = createCandidate("{ \"title\": \"C\", \"currency\": \"EUR\", \"stage\": \"REJECTED\" }");

		assertThat(ids(CANDIDATES)).containsExactly(rejected, viewed, idea);
		put(CANDIDATE, idea).header(IF_MATCH, ifMatch(0))
			.body("{ \"title\": \"A\", \"currency\": \"EUR\", \"stage\": \"PURCHASED\" }")
			.exchange()
			.expectStatus().isOk();
		assertThat(ids(CANDIDATES)).containsExactly(idea, rejected, viewed);
		assertThat(ids(CANDIDATES + "?stage=VIEWED&stage=REJECTED")).containsExactly(rejected, viewed);
		assertThat(ids(CANDIDATES + "?goalId=" + goal)).containsExactly(viewed);
		assertThat(ids(CANDIDATES + "?sort=title,asc")).containsExactly(idea, viewed, rejected);
		assertThat(jdbc.queryForObject("select count(*) from atlas.finance_goal_impact where owner_id = ?",
				Integer.class, ownerId())).isZero();
	}

	@Test
	void candidatesLinkToTheOwnersGoalsAndNodes() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Keys handed over");
		String otherGoal = createGoal();
		String foreignNode = createNode(otherGoal, null, "MILESTONE", "Elsewhere");
		post(CANDIDATES).body("{ \"title\": \"A\", \"currency\": \"EUR\", \"nodeId\": \"%s\" }".formatted(milestone))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("goalId");
		post(CANDIDATES).body("{ \"title\": \"A\", \"currency\": \"EUR\", \"goalId\": \"%s\" }".formatted(randomId()))
			.exchange()
			.expectStatus().isNotFound();
		post(CANDIDATES).body("""
				{ "title": "A", "currency": "EUR", "goalId": "%s", "nodeId": "%s" }""".formatted(goal, foreignNode))
			.exchange()
			.expectStatus().isNotFound();
		String candidate = createCandidate("""
				{ "title": "A", "currency": "EUR", "goalId": "%s", "nodeId": "%s" }""".formatted(goal, milestone));

		post("/api/v1/goals/{id}/archive", goal).exchange().expectStatus().isOk();
		put(CANDIDATE, candidate).header(IF_MATCH, ifMatch(0)).body("""
				{ "title": "A2", "currency": "EUR", "goalId": "%s", "nodeId": "%s" }""".formatted(goal, milestone))
			.exchange()
			.expectStatus().isOk();
		post(CANDIDATES).body("{ \"title\": \"B\", \"currency\": \"EUR\", \"goalId\": \"%s\" }".formatted(goal))
			.exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
	}

	@Test
	void invalidCandidatesAreRejectedWithFieldPaths() {
		assertFieldError("{ \"title\": \" \", \"currency\": \"EUR\" }", "title", "NotBlank");
		assertFieldError("{ \"title\": \"x\", \"currency\": \"XYZ\" }", "currency", "IsoCurrency");
		assertFieldError("{ \"title\": \"x\", \"currency\": \"EUR\", \"listingUrl\": \"javascript:alert(1)\" }",
				"listingUrl", "Pattern");
		assertFieldError("{ \"title\": \"x\", \"currency\": \"EUR\", \"purchasePrice\": \"-1\" }", "purchasePrice",
				"DecimalMin");
		assertFieldError("{ \"title\": \"x\", \"currency\": \"EUR\", \"purchasePrice\": \"1.005\" }", "purchasePrice",
				"Scale");
		assertFieldError("{ \"title\": \"x\", \"currency\": \"JPY\", \"expectedMonthlyRent\": \"1.5\" }",
				"expectedMonthlyRent", "Scale");
		assertFieldError("{ \"title\": \"x\", \"currency\": \"EUR\", \"livingAreaSqm\": \"0\" }", "livingAreaSqm",
				"DecimalMin");
		assertFieldError("{ \"title\": \"x\", \"currency\": \"EUR\", \"vacancyPercent\": \"100.01\" }",
				"vacancyPercent", "DecimalMax");
		assertFieldError("""
				{ "title": "x", "currency": "EUR", "costItems": [
				  { "label": "a", "kind": "ONE_TIME", "amount": "1" },
				  { "label": "b", "kind": "MONTHLY", "amount": "1" },
				  { "label": "c", "kind": "YEARLY", "amount": "-1" } ] }""", "costItems[2].amount", "DecimalMin");
		assertFieldError("""
				{ "title": "x", "currency": "EUR", "costItems": [
				  { "label": "a", "kind": "ONE_TIME", "amount": "0.001" } ] }""", "costItems[0].amount", "Scale");
		assertFieldError("""
				{ "title": "x", "currency": "EUR", "financingOptions": [
				  { "label": "a", "principal": "1", "annualInterestPercent": "30.5", "termMonths": 12,
				    "repayment": "ANNUITY" } ] }""", "financingOptions[0].annualInterestPercent", "DecimalMax");
		assertFieldError("""
				{ "title": "x", "currency": "EUR", "financingOptions": [
				  { "label": "a", "principal": "1", "annualInterestPercent": "1", "termMonths": 601,
				    "repayment": "ANNUITY" } ] }""", "financingOptions[0].termMonths", "Max");
		assertFieldError("""
				{ "title": "x", "currency": "EUR", "financingOptions": [
				  { "label": "a", "principal": "1", "annualInterestPercent": "1", "termMonths": 12,
				    "repayment": "ANNUITY", "selected": true },
				  { "label": "b", "principal": "1", "annualInterestPercent": "1", "termMonths": 12,
				    "repayment": "ANNUITY", "selected": true } ] }""", "financingOptions[1].selected",
				"SingleSelection");
		assertFieldError("""
				{ "title": "x", "currency": "EUR", "costItems": [
				  { "id": "%s", "label": "a", "kind": "ONE_TIME", "amount": "1" } ] }""".formatted(randomId()),
				"costItems[0].id", "Unknown");
	}

	@Test
	void theLimitsOfCostItemsAndFinancingOptionsAreBusinessRules() {
		String item = "{ \"label\": \"c\", \"kind\": \"MONTHLY\", \"amount\": \"1\" }";
		String option = """
				{ "label": "o", "principal": "1", "annualInterestPercent": "1", "termMonths": 12, "repayment": "ANNUITY" }""";
		createCandidate("{ \"title\": \"x\", \"currency\": \"EUR\", \"costItems\": [%s] }"
			.formatted(String.join(",", Collections.nCopies(50, item))));
		post(CANDIDATES).body("{ \"title\": \"x\", \"currency\": \"EUR\", \"costItems\": [%s] }"
			.formatted(String.join(",", Collections.nCopies(51, item))))
			.exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		post(CANDIDATES).body("{ \"title\": \"x\", \"currency\": \"EUR\", \"financingOptions\": [%s] }"
			.formatted(String.join(",", Collections.nCopies(11, option))))
			.exchange()
			.expectStatus().isEqualTo(422);
	}

	// BE-8.42 embedded cost items and financing options

	@Test
	void costItemsAndFinancingOptionsAreReplacedWithTheCandidate() {
		DocumentContext created = read(post(CANDIDATES).body(FULL).exchange().expectStatus().isCreated());
		String id = created.read("$.id");
		String notary = created.read("$.costItems[1].id");
		String bankA = created.read("$.financingOptions[0].id");
		String bankB = created.read("$.financingOptions[1].id");

		DocumentContext replaced = read(put(CANDIDATE, id).header(IF_MATCH, ifMatch(0)).body("""
				{ "title": "Flat", "currency": "EUR",
				  "costItems": [
				    { "label": "Agent", "kind": "ONE_TIME", "amount": "8000" },
				    { "id": "%s", "label": "Notary (revised)", "kind": "ONE_TIME", "amount": "2600" } ],
				  "financingOptions": [
				    { "id": "%s", "label": "Bank B", "principal": "180000", "annualInterestPercent": "3.2",
				      "termMonths": 120, "repayment": "INTEREST_ONLY", "selected": true },
				    { "id": "%s", "label": "Bank A", "principal": "190000", "annualInterestPercent": "3.6",
				      "termMonths": 360, "repayment": "ANNUITY" } ] }""".formatted(notary, bankB, bankA))
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\""));
		assertThat(replaced.<List<String>>read("$.costItems[*].label")).containsExactly("Agent", "Notary (revised)");
		assertThat(replaced.read("$.costItems[1].id", String.class)).isEqualTo(notary);
		assertThat(replaced.<List<String>>read("$.financingOptions[*].id")).containsExactly(bankB, bankA);
		assertThat(replaced.<List<Boolean>>read("$.financingOptions[*].selected")).containsExactly(true, false);
		assertThat(replaced.read("$.version", Integer.class)).isOne();

		put(CANDIDATE, id).header(IF_MATCH, ifMatch(1)).body("""
				{ "title": "Flat", "currency": "EUR", "financingOptions": [
				  { "label": "Bank C", "principal": "150000", "annualInterestPercent": "2.9", "termMonths": 300,
				    "repayment": "ANNUITY", "selected": true } ] }""")
			.exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"costItems\": [], \"financingOptions\": [ { \"label\": \"Bank C\" } ], "
					+ "\"version\": 2 }");
		assertThat(jdbc.queryForObject(
				"select count(*) from atlas.property_financing_option where candidate_id = ?::uuid", Integer.class,
				id)).isOne();
	}

	// BE-8.43 evaluation

	@Test
	void theEvaluationIsTransparentAndCreatesNoFinanceData() {
		DocumentContext created = read(post(CANDIDATES).body(FULL).exchange().expectStatus().isCreated());
		String id = created.read("$.id");
		String bankB = created.read("$.financingOptions[1].id");

		get(EVALUATION, id).exchange()
			.expectStatus().isOk()
			.expectBody().json("""
					{ "candidateId": "%s", "currency": "EUR",
					  "inputs": { "purchasePrice": "240000.00", "expectedMonthlyRent": "850.00", "vacancyPercent": "4.00",
					    "oneTimeCosts": "15600.00", "monthlyCosts": "120.00", "yearlyCosts": "600.00",
					    "financingOption": { "label": "Bank A", "selected": true } },
					  "acquisitionCost": "255600.00", "equity": "65600.00", "monthlyPayment": "863.83",
					  "monthlyOperatingCost": "170.00", "effectiveMonthlyRent": "816.00",
					  "monthlyCashFlowBeforeTax": "-217.83", "grossYieldPercent": "4.25",
					  "netYieldBeforeFinancingPercent": "3.03", "estimateDate": "2026-12-01", "missingInputs": [],
					  "calculationVersion": "1" }""".formatted(id))
			.jsonPath("$.disclaimer").value(text -> assertThat((String) text).contains("not financial, tax or legal advice"));
		get(EVALUATION + "?financingOptionId={o}", id, bankB).exchange()
			.expectStatus().isOk()
			.expectBody().json("""
					{ "inputs": { "financingOption": { "id": "%s" } }, "monthlyPayment": "570.00",
					  "monthlyCashFlowBeforeTax": "76.00" }""".formatted(bankB));
		get(EVALUATION + "?financingOptionId={o}", id, randomId()).exchange().expectStatus().isNotFound();
		get(EVALUATION, randomId()).exchange().expectStatus().isNotFound();
		assertThat(jdbc.queryForObject("select count(*) from atlas.finance_goal_impact where owner_id = ?",
				Integer.class, ownerId())).isZero();
	}

	@Test
	void missingInputsAreNamedAndWithoutASelectedOptionThereIsNoFinancing() {
		String id = createCandidate("""
				{ "title": "Early idea", "currency": "EUR", "financingOptions": [
				  { "label": "Bank A", "principal": "100000", "annualInterestPercent": "0", "termMonths": 240,
				    "repayment": "ANNUITY" } ] }""");
		get(EVALUATION, id).exchange()
			.expectStatus().isOk()
			.expectBody().json("""
					{ "inputs": { "purchasePrice": null, "oneTimeCosts": "0.00", "financingOption": null },
					  "acquisitionCost": null, "equity": null, "monthlyPayment": "0.00", "monthlyOperatingCost": "0.00",
					  "effectiveMonthlyRent": null, "monthlyCashFlowBeforeTax": null, "grossYieldPercent": null,
					  "netYieldBeforeFinancingPercent": null, "estimateDate": null,
					  "missingInputs": [ "purchasePrice", "expectedMonthlyRent", "vacancyPercent" ] }""");
	}

	// BE-8.44 goal clean-up

	@Test
	void deletingGoalsAndNodesClearsCandidateLinks() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Purchase");
		String other = createNode(goal, null, "MILESTONE", "Rented out");
		String a = createCandidate("""
				{ "title": "A", "currency": "EUR", "goalId": "%s", "nodeId": "%s" }""".formatted(goal, milestone));
		String b = createCandidate("""
				{ "title": "B", "currency": "EUR", "goalId": "%s", "nodeId": "%s" }""".formatted(goal, other));

		delete("/api/v1/goals/{g}/nodes/{n}", goal, milestone).header(IF_MATCH, ifMatch(nodeVersion(goal, milestone)))
			.exchange()
			.expectStatus().isNoContent();
		get(CANDIDATE, a).exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"goalId\": \"%s\", \"nodeId\": null, \"version\": 1 }".formatted(goal));
		get(CANDIDATE, b).exchange().expectBody().json("{ \"nodeId\": \"%s\", \"version\": 0 }".formatted(other));

		delete("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(goalVersion(goal)))
			.exchange()
			.expectStatus().isNoContent();
		get(CANDIDATE, a).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 2 }");
		get(CANDIDATE, b).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 1 }");
	}

	private String createCandidate(String body) {
		return read(post(CANDIDATES).body(body).exchange().expectStatus().isCreated()).read("$.id");
	}

	private List<String> ids(String uri) {
		return getJson(uri).read("$.content[*].id");
	}

	private void assertFieldError(String body, String field, String code) {
		post(CANDIDATES).body(body).exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

}
