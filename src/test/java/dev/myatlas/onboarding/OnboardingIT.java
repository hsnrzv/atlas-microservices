package dev.myatlas.onboarding;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.myatlas.ApiIntegrationTest;

class OnboardingIT extends ApiIntegrationTest {

	@Test
	void newOwnerHasNotStarted() {
		get("/api/v1/onboarding").exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.status").isEqualTo("NOT_STARTED")
			.jsonPath("$.completedAt").isEmpty()
			.jsonPath("$.steps.length()").isEqualTo(4)
			.jsonPath("$.steps[0].key").isEqualTo("areas")
			.jsonPath("$.steps[0].status").isEqualTo("NOT_STARTED")
			.jsonPath("$.steps[3].key").isEqualTo("financial-baseline");
	}

	@Test
	void areasStepSetsTheFocusLifeDimensions() {
		put("/api/v1/onboarding/steps/areas").body("""
				{ "status": "COMPLETED", "payload": { "areaKeys": ["CAREER", "HEALTH", "HEALTH"] } }""")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.status").isEqualTo("IN_PROGRESS")
			.jsonPath("$.steps[0].status").isEqualTo("COMPLETED");
		assertThat(focused()).containsExactlyInAnyOrder("CAREER", "HEALTH");

		put("/api/v1/onboarding/steps/areas").body("""
				{ "status": "COMPLETED", "payload": { "areaKeys": ["FAMILY"] } }""").exchange().expectStatus().isOk();
		assertThat(focused()).containsExactly("FAMILY");
	}

	@Test
	void skippedStepLeavesTheDataUnchanged() {
		put("/api/v1/onboarding/steps/preferences").body("""
				{ "status": "SKIPPED", "payload": { "locale": "de-DE" } }""")
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.steps[1].status").isEqualTo("SKIPPED");
		get("/api/v1/profile").exchange().expectBody().jsonPath("$.preferences.locale").isEqualTo("en");
	}

	@Test
	void preferencesAndPersonalContextStepsUpdateTheProfile() {
		put("/api/v1/onboarding/steps/preferences").body("""
				{ "status": "COMPLETED", "payload": { "locale": "de-DE", "timezone": "Europe/Berlin",
				  "currency": "EUR", "weekStart": "MONDAY", "measurementSystem": "METRIC", "theme": "LIGHT" } }""")
			.exchange().expectStatus().isOk();
		put("/api/v1/onboarding/steps/personal-context").body("""
				{ "status": "COMPLETED", "payload": { "height": null, "weight": { "value": "70.5", "unit": "KG" },
				  "relationshipStatus": null } }""")
			.exchange().expectStatus().isOk();
		get("/api/v1/profile").exchange()
			.expectBody()
			.jsonPath("$.preferences.locale").isEqualTo("de-DE")
			.jsonPath("$.preferences.theme").isEqualTo("LIGHT")
			.jsonPath("$.personalContext.weight.value").isEqualTo("70.5");
	}

	@Test
	void invalidPayloadsAreFieldErrorsUnderPayload() {
		put("/api/v1/onboarding/steps/preferences").body("""
				{ "status": "COMPLETED", "payload": { "locale": "en", "timezone": "Nowhere/City", "currency": "EUR",
				  "weekStart": "MONDAY", "measurementSystem": "METRIC" } }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[?(@.field == 'payload.theme')].code").isEqualTo("NotNull")
			.jsonPath("$.errors[?(@.field == 'payload.timezone')].code").isEqualTo("TimeZoneId");
		put("/api/v1/onboarding/steps/areas").body("""
				{ "status": "COMPLETED", "payload": { "areaKeys": ["SPORT"] } }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[0].field").isEqualTo("payload.areaKeys[0]")
			.jsonPath("$.errors[0].code").isEqualTo("InvalidEnum");
		put("/api/v1/onboarding/steps/areas").body("""
				{ "status": "COMPLETED", "payload": { "keys": [] } }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].code").isEqualTo("Unknown");
		put("/api/v1/onboarding/steps/areas").body("""
				{ "status": "NOT_STARTED", "payload": null }""")
			.exchange()
			.expectStatus().isBadRequest();
	}

	@Test
	void financialBaselineStepReplacesTheBaseline() {
		put("/api/v1/onboarding/steps/financial-baseline").body("""
				{ "status": "COMPLETED", "payload": {
				    "incomeSources": [
				      { "name": "Salary", "kind": "EMPLOYMENT", "money": { "amount": "3000", "currency": "EUR" },
				        "frequency": "MONTHLY", "basis": "NET", "effectiveFrom": "2026-01-01" } ],
				    "expenses": [], "savingPositions": [] } }""")
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.steps[3].status").isEqualTo("COMPLETED");
		get("/api/v1/finance/baseline").exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody()
			.jsonPath("$.incomeSources[0].name").isEqualTo("Salary");

		// Confirming without a payload and skipping leave the baseline unchanged.
		put("/api/v1/onboarding/steps/financial-baseline").body("""
				{ "status": "COMPLETED", "payload": null }""").exchange().expectStatus().isOk();
		put("/api/v1/onboarding/steps/financial-baseline").body("""
				{ "status": "SKIPPED", "payload": { "incomeSources": [], "expenses": [], "savingPositions": [] } }""")
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.steps[3].status").isEqualTo("SKIPPED");
		get("/api/v1/finance/baseline").exchange()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody()
			.jsonPath("$.incomeSources.length()").isEqualTo(1);
	}

	@Test
	void financialBaselineErrorsPointIntoThePayload() {
		put("/api/v1/onboarding/steps/financial-baseline").body("""
				{ "status": "COMPLETED", "payload": { "incomeSources": [], "savingPositions": [] } }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("payload.expenses");
		put("/api/v1/onboarding/steps/financial-baseline").body("""
				{ "status": "COMPLETED", "payload": {
				    "incomeSources": [
				      { "name": "Salary", "kind": "EMPLOYMENT", "money": { "amount": "3000", "currency": "EUR" },
				        "frequency": "MONTHLY", "basis": "NET", "effectiveFrom": "2026-02-01",
				        "effectiveTo": "2026-01-01" } ],
				    "expenses": [], "savingPositions": [] } }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[0].field").isEqualTo("payload.incomeSources[0].effectiveTo")
			.jsonPath("$.errors[0].code").isEqualTo("Period");
		get("/api/v1/onboarding").exchange()
			.expectBody().jsonPath("$.steps[3].status").isEqualTo("NOT_STARTED");
	}

	@Test
	void unknownStepIsNotFound() {
		put("/api/v1/onboarding/steps/hobbies").body("""
				{ "status": "SKIPPED", "payload": null }""")
			.exchange()
			.expectStatus().isNotFound();
	}

	@Test
	void completeSkipsOpenStepsCapturesABaselineAndIsIdempotent() {
		put("/api/v1/onboarding/steps/areas").body("""
				{ "status": "COMPLETED", "payload": { "areaKeys": ["LOVE"] } }""").exchange().expectStatus().isOk();
		post("/api/v1/onboarding/complete").exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.status").isEqualTo("COMPLETED")
			.jsonPath("$.completedAt").isNotEmpty()
			.jsonPath("$.steps[0].status").isEqualTo("COMPLETED")
			.jsonPath("$.steps[1].status").isEqualTo("SKIPPED")
			.jsonPath("$.steps[3].status").isEqualTo("SKIPPED");
		post("/api/v1/onboarding/complete").exchange().expectStatus().isOk();
		Integer snapshots = jdbc.queryForObject(
				"select count(*) from atlas.profile_baseline_snapshot where owner_id = ? and reason = 'ONBOARDING_COMPLETED'",
				Integer.class, ownerId());
		assertThat(snapshots).isEqualTo(1);

		post("/api/v1/onboarding/reopen").exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.status").isEqualTo("IN_PROGRESS")
			.jsonPath("$.completedAt").isEmpty()
			.jsonPath("$.steps[0].status").isEqualTo("COMPLETED");
		put("/api/v1/onboarding/steps/areas").body("""
				{ "status": "SKIPPED", "payload": null }""")
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.status").isEqualTo("IN_PROGRESS");
	}

	private List<String> focused() {
		return jdbc.queryForList("select area_key from atlas.ikigai_area where owner_id = ? and focused", String.class,
				ownerId());
	}

}
