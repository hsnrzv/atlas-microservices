package dev.myatlas.property;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.AbstractOwnerIsolationIT;

/**
 * Owner isolation of the property endpoints (BE-8.49): another owner's candidate is {@code 404}, a reference to
 * another owner's goal is {@code 404}, and collections only show the owner's data. The {@code 401} matrix is in
 * {@code SecurityIT}.
 */
class PropertySecurityIT extends AbstractOwnerIsolationIT {

	@Override
	protected String pathPrefix() {
		return "/api/v1/property/";
	}

	@Override
	protected Map<String, String> createOwnerAResources() {
		String goal = createGoal();
		DocumentContext candidate = read(post("/api/v1/property/candidates").body("""
				{ "title": "Owner A flat", "currency": "EUR", "purchasePrice": "240000", "goalId": "%s",
				  "costItems": [ { "label": "Notary", "kind": "ONE_TIME", "amount": "3600" } ],
				  "financingOptions": [ { "label": "Bank", "principal": "190000", "annualInterestPercent": "3.6",
				    "termMonths": 360, "repayment": "ANNUITY", "selected": true } ] }""".formatted(goal))
			.exchange()
			.expectStatus().isCreated());
		return Map.of("goalId", goal, "propertyCandidateId", candidate.read("$.id"));
	}

	@Override
	protected String stateOfA() {
		return jdbc.queryForObject("""
				select (select version from atlas.property_candidate where id = ?::uuid)
				  || '|' || (select count(*) from atlas.property_cost_item where candidate_id = ?::uuid)
				  || '|' || (select count(*) from atlas.property_financing_option where candidate_id = ?::uuid)""",
				String.class, idsA.get("propertyCandidateId"), idsA.get("propertyCandidateId"),
				idsA.get("propertyCandidateId"));
	}

	@Override
	protected String body(String method, String path) {
		return switch (method + " " + path) {
			case "PUT /api/v1/property/candidates/{propertyCandidateId}" ->
				"{ \"title\": \"Intruder\", \"currency\": \"EUR\" }";
			default -> "{}";
		};
	}

	@Test
	void referencesToAnotherOwnersGoalAreNotFound() {
		post("/api/v1/property/candidates").body("""
				{ "title": "Intruder", "currency": "EUR", "goalId": "%s" }""".formatted(idsA.get("goalId")))
			.exchange().expectStatus().isNotFound();
		assertThat(getJson("/api/v1/property/candidates?goalId=" + idsA.get("goalId")).<List<Object>>read("$.content"))
			.isEmpty();
	}

	@Test
	void collectionsOnlyShowTheOwnersData() {
		assertThat(getJson("/api/v1/property/candidates").<List<Object>>read("$.content")).isEmpty();
	}

}
