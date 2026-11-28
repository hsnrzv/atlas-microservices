package dev.myatlas.profile;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.myatlas.ApiIntegrationTest;

class ProfileIT extends ApiIntegrationTest {

	private static final String PREFERENCES = """
			{ "locale": "de-DE", "timezone": "Europe/Berlin", "currency": "EUR",
			  "weekStart": "MONDAY", "measurementSystem": "METRIC", "theme": "DARK" }""";

	@Test
	void firstRequestCreatesTheOwnerWithDefaultPreferences() {
		get("/api/v1/profile").exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody()
			.jsonPath("$.displayName").isEmpty()
			.jsonPath("$.preferences.locale").isEqualTo("en")
			.jsonPath("$.preferences.timezone").isEqualTo("UTC")
			.jsonPath("$.preferences.currency").isEqualTo("EUR")
			.jsonPath("$.preferences.weekStart").isEqualTo("MONDAY")
			.jsonPath("$.preferences.measurementSystem").isEqualTo("METRIC")
			.jsonPath("$.preferences.theme").isEqualTo("SYSTEM")
			.jsonPath("$.personalContext.height").isEmpty()
			.jsonPath("$.personalContext.relationshipStatus").isEmpty()
			.jsonPath("$.version").isEqualTo(0);
	}

	@Test
	void repeatedRequestsReuseTheOwner() {
		get("/api/v1/profile").exchange().expectStatus().isOk();
		get("/api/v1/profile").exchange().expectStatus().isOk();
		Integer owners = jdbc.queryForObject("select count(*) from atlas.profile_app_user where subject = ?",
				Integer.class, subject);
		assertThat(owners).isEqualTo(1);
	}

	@Test
	void putReplacesTheProfileAndCapturesASnapshot() {
		get("/api/v1/profile").exchange().expectStatus().isOk();
		put("/api/v1/profile").header(IF_MATCH, ifMatch(0)).body("""
				{ "displayName": "  Ada ", "preferences": %s,
				  "personalContext": { "height": { "value": "180.0", "unit": "CM" }, "weight": null,
				                       "relationshipStatus": "IN_RELATIONSHIP" } }""".formatted(PREFERENCES))
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody()
			.jsonPath("$.displayName").isEqualTo("Ada")
			.jsonPath("$.preferences.locale").isEqualTo("de-DE")
			.jsonPath("$.preferences.theme").isEqualTo("DARK")
			.jsonPath("$.personalContext.height.value").isEqualTo("180")
			.jsonPath("$.personalContext.height.unit").isEqualTo("CM")
			.jsonPath("$.personalContext.relationshipStatus").isEqualTo("IN_RELATIONSHIP")
			.jsonPath("$.version").isEqualTo(1);

		List<String> reasons = jdbc.queryForList(
				"select reason from atlas.profile_baseline_snapshot where owner_id = ?", String.class, ownerId());
		assertThat(reasons).containsExactly("PROFILE_CHANGED");
		String payload = jdbc.queryForObject(
				"select payload::text from atlas.profile_baseline_snapshot where owner_id = ?", String.class, ownerId());
		assertThat(payload).contains("\"locale\": \"de-DE\"").contains("IN_RELATIONSHIP");
	}

	@Test
	void putWithoutIfMatchIsPreconditionRequired() {
		put("/api/v1/profile").body("""
				{ "preferences": %s }""".formatted(PREFERENCES))
			.exchange()
			.expectStatus().isEqualTo(428)
			.expectBody().jsonPath("$.code").isEqualTo("PRECONDITION_REQUIRED");
	}

	@Test
	void putWithStaleIfMatchIsAVersionConflict() {
		put("/api/v1/profile").header(IF_MATCH, ifMatch(0)).body("""
				{ "preferences": %s }""".formatted(PREFERENCES)).exchange().expectStatus().isOk();
		put("/api/v1/profile").header(IF_MATCH, ifMatch(0)).body("""
				{ "preferences": %s }""".formatted(PREFERENCES))
			.exchange()
			.expectStatus().isEqualTo(412)
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().jsonPath("$.code").isEqualTo("VERSION_CONFLICT");
	}

	@Test
	void invalidPreferencesAreFieldErrors() {
		put("/api/v1/profile").header(IF_MATCH, ifMatch(0)).body("""
				{ "displayName": "%s",
				  "preferences": { "locale": "not a tag", "timezone": "Mars/Base", "currency": "XYZ",
				                   "weekStart": "MONDAY", "measurementSystem": "METRIC", "theme": "SYSTEM" },
				  "personalContext": { "height": { "value": "-1", "unit": "CM" } } }""".formatted("x".repeat(101)))
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[?(@.field == 'displayName')].code").isEqualTo("Size")
			.jsonPath("$.errors[?(@.field == 'preferences.locale')].code").isEqualTo("LanguageTag")
			.jsonPath("$.errors[?(@.field == 'preferences.timezone')].code").isEqualTo("TimeZoneId")
			.jsonPath("$.errors[?(@.field == 'preferences.currency')].code").isEqualTo("IsoCurrency")
			.jsonPath("$.errors[?(@.field == 'personalContext.height.value')].code").isEqualTo("Range");
	}

	@Test
	void unknownEnumValueIsAValidationError() {
		put("/api/v1/profile").header(IF_MATCH, ifMatch(0)).body("""
				{ "preferences": { "locale": "en", "timezone": "UTC", "currency": "EUR",
				                   "weekStart": "MONDAY", "measurementSystem": "METRIC", "theme": "NEON" } }""")
			.exchange()
			.expectStatus().isBadRequest();
	}

	@Test
	void clearingPersonalContextDeletesTheRow() {
		put("/api/v1/profile").header(IF_MATCH, ifMatch(0)).body("""
				{ "preferences": %s, "personalContext": { "relationshipStatus": "SINGLE" } }""".formatted(PREFERENCES))
			.exchange().expectStatus().isOk();
		put("/api/v1/profile").header(IF_MATCH, ifMatch(1)).body("""
				{ "preferences": %s, "personalContext": null }""".formatted(PREFERENCES))
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.personalContext.relationshipStatus").isEmpty();
	}

}
