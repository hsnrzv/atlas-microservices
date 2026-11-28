package dev.myatlas.goals;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.TimeZone;

import com.jayway.jsonpath.DocumentContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Stored data gives the same results as in memory: progress of a reloaded three-level tree (same tree as
 * {@code GoalTreeTest#threeLevelTreeWithWeightsExclusionsAndManualNodes}) and date-only values under non-UTC JVM
 * default timezones (PLAN-DATABASE §10).
 */
class GoalPersistenceIT extends GoalApiTest {

	@Test
	void storedThreeLevelTreeGivesTheDomainResult() {
		String goal = createGoal();
		String m1 = createNode(goal, """
				{ "nodeType": "MILESTONE", "title": "M1", "progressWeight": "2" }""");
		String c1 = createNode(goal, m1, "CHECKPOINT", "C1");
		String t1 = createNode(goal, c1, "TASK", "t1");
		createNode(goal, c1, "TASK", "t2");
		String t3 = createNode(goal, c1, "TASK", "t3");
		createNode(goal, """
				{ "parentId": "%s", "nodeType": "CHECKPOINT", "title": "C2", "progressPolicy": "MANUAL",
				  "manualProgressPercent": "40" }""".formatted(m1));
		String t4 = createNode(goal, m1, "TASK", "t4");
		String m2 = createNode(goal, null, "MILESTONE", "M2");
		String t5 = createNode(goal, """
				{ "parentId": "%s", "nodeType": "TASK", "title": "t5", "progressWeight": "3" }""".formatted(m2));
		createNode(goal, m2, "TASK", "t6");
		String m3 = createNode(goal, null, "MILESTONE", "M3");
		String t7 = createNode(goal, m3, "TASK", "t7");
		complete(goal, t1);
		complete(goal, t5);
		status(goal, t3, "SKIPPED");
		status(goal, t4, "CANCELLED");
		status(goal, t7, "CANCELLED");

		DocumentContext progress = getJson("/api/v1/goals/{g}/progress", goal);
		DocumentContext detail = getJson("/api/v1/goals/{g}", goal);

		assertThat(detail.read("$.progress.percent", String.class)).isEqualTo("55.0");
		assertThat(progress.read("$.progress.percent", String.class)).isEqualTo("55.0");
		assertThat(new java.math.BigDecimal(progress.read("$.progress.countedWeight", String.class)))
			.isEqualByComparingTo("1.65");
		assertThat(progress.read("$.progress.excludedNodes[*].title", List.class)).containsExactly("t3", "t4", "t7");
		assertThat(getJson("/api/v1/goals/{g}/nodes/{n}", goal, c1).read("$.progress.percent", String.class))
			.isEqualTo("50.0");
		assertThat(getJson("/api/v1/goals/{g}/nodes/{n}", goal, m1).read("$.progress.percent", String.class))
			.isEqualTo("45.0");
		assertThat(getJson("/api/v1/goals/{g}/nodes/{n}", goal, m2).read("$.progress.percent", String.class))
			.isEqualTo("75.0");
	}

	@ParameterizedTest
	@ValueSource(strings = { "Pacific/Kiritimati", "America/Los_Angeles", "Europe/Berlin" })
	void dateOnlyValuesRoundTripUnderAnyJvmTimezone(String zone) {
		TimeZone original = TimeZone.getDefault();
		TimeZone.setDefault(TimeZone.getTimeZone(zone));
		try {
			String goal = createGoal("""
					{ "title": "Move abroad", "primaryAreaKey": "CAREER", "status": "ACTIVE",
					  "startDate": { "date": "2027-03-28", "precision": "DAY" },
					  "targetDate": { "date": "2027-10-31", "precision": "DAY" } }""");
			String node = createNode(goal, """
					{ "nodeType": "TASK", "title": "Visa", "dueDate": { "date": "2028-02-29", "precision": "DAY" } }""");

			DocumentContext detail = getJson("/api/v1/goals/{g}", goal);

			assertThat(detail.read("$.startDate.date", String.class)).isEqualTo("2027-03-28");
			assertThat(detail.read("$.targetDate.date", String.class)).isEqualTo("2027-10-31");
			assertThat(getJson("/api/v1/goals/{g}/nodes/{n}", goal, node).read("$.dueDate.date", String.class))
				.isEqualTo("2028-02-29");
			assertThat(jdbc.queryForObject("select target_date::text from atlas.goal where id = ?::uuid", String.class,
					goal)).isEqualTo("2027-10-31");
			assertThat(jdbc.queryForObject("select due_date::text from atlas.goal_node where id = ?::uuid",
					String.class, node)).isEqualTo("2028-02-29");
		}
		finally {
			TimeZone.setDefault(original);
		}
	}

	private void complete(String goal, String node) {
		post("/api/v1/goals/{g}/nodes/{n}/complete", goal, node).exchange().expectStatus().isOk();
	}

	private void status(String goal, String node, String status) {
		patch("/api/v1/goals/{g}/nodes/{n}", goal, node).header(IF_MATCH, ifMatch(nodeVersion(goal, node)))
			.body("{ \"status\": \"%s\" }".formatted(status))
			.exchange()
			.expectStatus().isOk();
	}

}
