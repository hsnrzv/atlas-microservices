package dev.myatlas.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

class ConnectionsIT extends GoalApiTest {

	@Test
	void connectionsListTheAssociationsOfNonArchivedGoalsInPlanOrder() {
		assertThat(getJson("/api/v1/connections").read("$", List.class)).isEmpty();
		String fitness = createGoal("{ \"title\": \"Fitness\", \"primaryAreaKey\": \"HEALTH\" }");
		String degree = createGoal("""
				{ "title": "Degree", "primaryAreaKey": "CAREER",
				  "secondaryAreas": [ { "areaKey": "PASSION", "weight": null },
				                      { "areaKey": "FINANCE", "weight": "0.250" } ],
				  "targetDate": { "date": "2028-07-01", "precision": "MONTH" } }""");
		String archived = createGoal("{ \"title\": \"Old\", \"primaryAreaKey\": \"LOVE\" }");
		post("/api/v1/goals/{g}/archive", archived).header(IF_MATCH, ifMatch(goalVersion(archived))).exchange()
			.expectStatus().isOk();

		DocumentContext connections = getJson("/api/v1/connections");
		assertThat(connections.read("$[*].areaKey", List.class)).containsExactly("CAREER", "FINANCE", "PASSION",
				"HEALTH");
		assertThat(connections.read("$[*].goalTitle", List.class)).containsExactly("Degree", "Degree", "Degree",
				"Fitness");
		assertThat(connections.read("$[*].primary", List.class)).containsExactly(true, false, false, true);
		assertThat(connections.read("$[*].kind", List.class)).containsOnly("ASSOCIATION");
		assertThat(connections.read("$[*].verified", List.class)).containsOnly(true);
		assertThat(connections.read("$[0].id", String.class)).isEqualTo(degree + ":CAREER");
		assertThat(connections.read("$[0].goalId", String.class)).isEqualTo(degree);
		assertThat(connections.read("$[0].weight", Object.class)).isNull();
		assertThat(connections.read("$[1].weight", String.class)).isEqualTo("0.25");
		assertThat(connections.read("$[2].weight", Object.class)).isNull();
		assertThat(connections.read("$[3].goalId", String.class)).isEqualTo(fitness);
		assertThat(connections.read("$[0]", Map.class)).containsEntry("impact", null);
	}

	@Test
	void financialImpactsArePossibleImpactsOnFinance() {
		String degree = createGoal("{ \"title\": \"Degree\", \"primaryAreaKey\": \"CAREER\" }");
		String archived = createGoal("{ \"title\": \"Old\", \"primaryAreaKey\": \"LOVE\" }");
		String tuition = impact(degree, "Tuition", "PLANNED", "2027-10-01");
		String rent = impact(degree, "Rent", "COMMITTED", "2027-03-01");
		impact(archived, "Hidden", "COMMITTED", "2027-01-01");
		post("/api/v1/goals/{g}/archive", archived).header(IF_MATCH, ifMatch(goalVersion(archived))).exchange()
			.expectStatus().isOk();

		DocumentContext connections = getJson("/api/v1/connections");
		assertThat(connections.read("$[*].kind", List.class)).containsExactly("ASSOCIATION", "POSSIBLE_IMPACT",
				"POSSIBLE_IMPACT");
		assertThat(connections.read("$[*].id", List.class)).containsExactly(degree + ":CAREER",
				degree + ":IMPACT:" + rent, degree + ":IMPACT:" + tuition);
		assertThat(connections.read("$[1].areaKey", String.class)).isEqualTo("FINANCE");
		assertThat(connections.read("$[*].primary", List.class)).containsExactly(true, false, false);
		assertThat(connections.read("$[*].verified", List.class)).containsExactly(true, true, false);
		assertThat(connections.read("$[1].weight", Object.class)).isNull();
		assertThat(connections.read("$[0].impact", Object.class)).isNull();
		Map<String, Object> impact = connections.read("$[2].impact");
		assertThat(impact).containsEntry("impactId", tuition)
			.containsEntry("goalId", degree)
			.containsEntry("title", "Tuition")
			.containsEntry("category", "ONE_TIME_COST")
			.containsEntry("state", "PLANNED")
			.containsEntry("frequency", "ONE_TIME")
			.containsEntry("effectiveTo", null)
			.containsEntry("notes", "Fees per semester");
		assertThat(connections.read("$[2].impact.money.amount", String.class)).isEqualTo("1200.00");
		assertThat(connections.read("$[2].impact.effectiveFrom.date", String.class)).isEqualTo("2027-10-01");
	}

	private String impact(String goal, String title, String state, String from) {
		return read(post("/api/v1/finance/goal-impacts").header("Idempotency-Key", randomId()).body("""
				{ "goalId": "%s", "title": "%s", "category": "ONE_TIME_COST", "state": "%s",
				  "money": { "amount": "1200", "currency": "EUR" }, "frequency": "ONE_TIME",
				  "effectiveFrom": { "date": "%s", "precision": "MONTH" }, "notes": "Fees per semester" }"""
			.formatted(goal, title, state, from)).exchange().expectStatus().isCreated()).read("$.id");
	}

}
