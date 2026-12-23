package dev.myatlas.fitness;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.AbstractOwnerIsolationIT;

/**
 * Owner isolation of the fitness endpoints (BE-8.29): another owner's metric, entry, training session or product
 * note is {@code 404}, references to another owner's goal are {@code 404}, and collections and the week only show
 * the owner's data. The {@code 401} matrix is in {@code SecurityIT}.
 */
class FitnessSecurityIT extends AbstractOwnerIsolationIT {

	private static final String METRIC = """
			{ "name": "Intruder", "kind": "BODY", "unit": "KG", "direction": "DECREASE" }""";

	@Override
	protected String pathPrefix() {
		return "/api/v1/fitness/";
	}

	@Override
	protected Map<String, String> createOwnerAResources() {
		String goal = createGoal();
		put("/api/v1/fitness/profile").header(IF_MATCH, ifMatch(0)).body("""
				{ "targetSessionsPerWeek": 3, "goalId": "%s" }""".formatted(goal)).exchange().expectStatus().isOk();
		String metric = read(post("/api/v1/fitness/metrics").body("""
				{ "name": "Owner A weight", "kind": "BODY", "unit": "KG", "direction": "DECREASE", "goalId": "%s" }"""
			.formatted(goal)).exchange().expectStatus().isCreated()).read("$.id");
		post("/api/v1/fitness/metrics/{m}/entries", metric).body("""
				{ "measuredOn": "2026-01-05", "value": "80" }""").exchange().expectStatus().isOk();
		String entry = getJson("/api/v1/fitness/metrics/{m}/entries", metric).read("$.content[0].id");
		String session = read(post("/api/v1/fitness/sessions").body("""
				{ "occurredOn": "2026-01-05", "kind": "CARDIO", "title": "Owner A run", "durationMinutes": 30 }""")
			.exchange().expectStatus().isCreated()).read("$.id");
		String product = read(post("/api/v1/fitness/products").body("""
				{ "name": "Owner A product", "kind": "SUPPLEMENT" }""").exchange().expectStatus().isCreated())
			.read("$.id");
		return Map.of("goalId", goal, "fitnessMetricId", metric, "metricEntryId", entry, "trainingSessionId",
				session, "productNoteId", product);
	}

	@Override
	protected String stateOfA() {
		return jdbc.queryForObject("""
				select (select version from atlas.fitness_metric where id = ?::uuid)
				  || '|' || (select count(*) from atlas.fitness_metric_entry where metric_id = ?::uuid)
				  || '|' || (select version from atlas.fitness_training_session where id = ?::uuid)
				  || '|' || (select version from atlas.fitness_product_note where id = ?::uuid)""",
				String.class, idsA.get("fitnessMetricId"), idsA.get("fitnessMetricId"),
				idsA.get("trainingSessionId"), idsA.get("productNoteId"));
	}

	@Override
	protected String body(String method, String path) {
		return switch (method + " " + path) {
			case "PUT /api/v1/fitness/metrics/{fitnessMetricId}" -> METRIC;
			case "POST /api/v1/fitness/metrics/{fitnessMetricId}/entries" ->
				"{ \"measuredOn\": \"2026-01-05\", \"value\": \"1\" }";
			case "PUT /api/v1/fitness/sessions/{trainingSessionId}" ->
				"{ \"occurredOn\": \"2026-01-05\", \"kind\": \"OTHER\", \"title\": \"Intruder\", \"durationMinutes\": 1 }";
			case "PUT /api/v1/fitness/products/{productNoteId}" -> "{ \"name\": \"Intruder\", \"kind\": \"OTHER\" }";
			default -> "{}";
		};
	}

	@Test
	void referencesToAnotherOwnersGoalAreNotFound() {
		put("/api/v1/fitness/profile").header(IF_MATCH, ifMatch(0))
			.body("{ \"goalId\": \"%s\" }".formatted(idsA.get("goalId")))
			.exchange().expectStatus().isNotFound();
		post("/api/v1/fitness/metrics").body(METRIC.replace(" }", ", \"goalId\": \"%s\" }"
			.formatted(idsA.get("goalId")))).exchange().expectStatus().isNotFound();
		assertThat(getJson("/api/v1/fitness/metrics?goalId=" + idsA.get("goalId")).<List<Object>>read("$.content"))
			.isEmpty();
	}

	@Test
	void collectionsAndTheWeekOnlyShowTheOwnersData() {
		DocumentContext profile = getJson("/api/v1/fitness/profile");
		assertThat((Object) profile.read("$.targetSessionsPerWeek")).isNull();
		assertThat(profile.read("$.version", Integer.class)).isZero();
		assertThat(getJson("/api/v1/fitness/metrics").<List<Object>>read("$.content")).isEmpty();
		assertThat(getJson("/api/v1/fitness/sessions").<List<Object>>read("$.content")).isEmpty();
		assertThat(getJson("/api/v1/fitness/products").<List<Object>>read("$.content")).isEmpty();
		DocumentContext week = getJson("/api/v1/fitness/week?weekOf=2026-01-05");
		assertThat(week.read("$.sessionCount", Integer.class)).isZero();
		assertThat((Object) week.read("$.goalId")).isNull();
	}

}
