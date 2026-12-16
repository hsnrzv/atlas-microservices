package dev.myatlas.goals;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

class ReadModelsIT extends GoalApiTest {

	private String datedNode(String goal, String parent, String type, String title, String due, String precision) {
		String parentId = parent == null ? "null" : "\"" + parent + "\"";
		return createNode(goal, """
				{ "parentId": %s, "nodeType": "%s", "title": "%s",
				  "dueDate": { "date": "%s", "precision": "%s" } }""".formatted(parentId, type, title, due, precision));
	}

	@Test
	void timelineListsDatedItemsInDateOrderThenUndatedItems() {
		String g1 = createGoal("""
				{ "title": "Degree", "primaryAreaKey": "CAREER", "status": "ACTIVE",
				  "targetDate": { "date": "2027-07-01", "precision": "MONTH" } }""");
		String m1 = datedNode(g1, null, "MILESTONE", "Semester 1", "2027-03-15", "DAY");
		String t1 = createNode(g1, m1, "TASK", "Enrol");
		datedNode(g1, null, "CHECKPOINT", "Admission", "2026-12-01", "QUARTER");
		String g2 = createGoal("{ \"title\": \"Marathon\", \"primaryAreaKey\": \"HEALTH\" }");
		createNode(g2, null, "TASK", "Run");
		String archived = createGoal("{ \"title\": \"Old\", \"primaryAreaKey\": \"CAREER\" }");
		post("/api/v1/goals/{g}/archive", archived).header(IF_MATCH, ifMatch(goalVersion(archived))).exchange()
			.expectStatus().isOk();

		DocumentContext all = getJson("/api/v1/timeline");
		assertThat(all.read("$.items[*].title", List.class)).containsExactly("Admission", "Semester 1", "Degree",
				"Enrol", "Marathon", "Run");
		assertThat(all.read("$.items[2].nodeId", String.class)).isNull();
		assertThat(all.read("$.items[2].status", String.class)).isEqualTo("ACTIVE");
		assertThat(all.read("$.items[2].areaKey", String.class)).isEqualTo("CAREER");
		assertThat(all.read("$.items[0].date.date", String.class)).isEqualTo("2026-10-01");
		assertThat(all.read("$.items[3].parentId", String.class)).isEqualTo(m1);
		assertThat(all.read("$.items[3].nodeId", String.class)).isEqualTo(t1);
		assertThat(all.read("$.items[3].status", String.class)).isEqualTo("NOT_STARTED");
		assertThat(all.read("$.items[3].goalTitle", String.class)).isEqualTo("Degree");
		assertThat(all.read("$.items[3].date", Object.class)).isNull();

		assertThat(getJson("/api/v1/timeline?from=2027-01-01&to=2027-06-30").read("$.items[*].title", List.class))
			.containsExactly("Semester 1", "Enrol", "Marathon", "Run");
		assertThat(getJson("/api/v1/timeline?from=2026-12-15&to=2026-12-31").read("$.items[*].title", List.class))
			.containsExactly("Admission", "Enrol", "Marathon", "Run");
		assertThat(getJson("/api/v1/timeline?nodeType=MILESTONE").read("$.items[*].title", List.class))
			.containsExactly("Semester 1");
		assertThat(getJson("/api/v1/timeline?goalId=" + g2).read("$.items[*].title", List.class))
			.containsExactly("Marathon", "Run");
		assertThat(getJson("/api/v1/timeline?goalId=" + archived).read("$.items[*].title", List.class))
			.containsExactly("Old");
		assertThat(getJson("/api/v1/timeline?goalId=" + randomId()).read("$.items", List.class)).isEmpty();
		get("/api/v1/timeline?from=2027-01-02&to=2027-01-01").exchange().expectStatus().isBadRequest();
		get("/api/v1/timeline?nodeType=STEP").exchange().expectStatus().isBadRequest();
	}

	@Test
	void rewardOverviewGroupsRewardsByStatus() {
		assertThat(getJson("/api/v1/rewards").read("$.rewards", List.class)).isEmpty();
		String goal = createGoal();
		String m1 = createNode(goal, null, "MILESTONE", "Semester 1");
		String t1 = createNode(goal, m1, "TASK", "Exams");
		String t2 = createNode(goal, null, "TASK", "Thesis");
		put("/api/v1/goals/{g}/reward", goal).header(IF_MATCH, ifMatch(goalVersion(goal)))
			.body("{ \"description\": \"Party\" }")
			.exchange()
			.expectStatus().isOk();
		put("/api/v1/goals/{g}/nodes/{n}/reward", goal, m1).header(IF_MATCH, ifMatch(nodeVersion(goal, m1)))
			.body("{ \"description\": \"Dinner\" }")
			.exchange()
			.expectStatus().isOk();
		put("/api/v1/goals/{g}/nodes/{n}/reward", goal, t2).header(IF_MATCH, ifMatch(nodeVersion(goal, t2)))
			.body("{ \"description\": \"Book\" }")
			.exchange()
			.expectStatus().isOk();
		post("/api/v1/goals/{g}/nodes/{n}/complete", goal, t1).exchange().expectStatus().isOk();
		post("/api/v1/goals/{g}/nodes/{n}/complete", goal, t2).exchange().expectStatus().isOk();
		post("/api/v1/goals/{g}/nodes/{n}/reward/redeem", goal, t2).exchange().expectStatus().isOk();

		DocumentContext overview = getJson("/api/v1/rewards");
		assertThat(overview.read("$.summary.earned", Integer.class)).isEqualTo(1);
		assertThat(overview.read("$.summary.planned", Integer.class)).isEqualTo(1);
		assertThat(overview.read("$.summary.redeemed", Integer.class)).isEqualTo(1);
		assertThat(overview.read("$.rewards[*].description", List.class)).containsExactly("Dinner", "Party", "Book");
		assertThat(overview.read("$.rewards[0].nodeId", String.class)).isEqualTo(m1);
		assertThat(overview.read("$.rewards[0].sourceTitle", String.class)).isEqualTo("Semester 1");
		assertThat(overview.read("$.rewards[0].earnedAt", String.class)).isNotNull();
		assertThat(overview.read("$.rewards[1].nodeId", String.class)).isNull();
		assertThat(overview.read("$.rewards[1].sourceTitle", String.class)).isEqualTo("Master's degree");
		assertThat(overview.read("$.rewards[1].areaKey", String.class)).isEqualTo("CAREER");
		assertThat(overview.read("$.rewards[2].redeemedAt", String.class)).isNotNull();
		assertThat(overview.read("$.achievedWaypoints[*].nodeId", List.class)).containsExactly(m1);
		assertThat(overview.read("$.achievedWaypoints[0].progress.percent", String.class)).isEqualTo("100.0");
		assertThat(overview.read("$.achievedWaypoints[0].completedAt", String.class)).isNotNull();
	}

}
