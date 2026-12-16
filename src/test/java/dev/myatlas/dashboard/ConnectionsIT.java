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

}
