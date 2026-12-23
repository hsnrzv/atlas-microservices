package dev.myatlas.export;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

class ExportsIT extends GoalApiTest {

	@Test
	void roadmapShowsKeyMilestonesAndLeavesPrivateDetailsOutByDefault() {
		String degree = createGoal("""
				{ "title": "Degree", "primaryAreaKey": "CAREER", "status": "ACTIVE",
				  "secondaryAreas": [ { "areaKey": "FINANCE", "weight": "0.5" } ],
				  "targetDate": { "date": "2028-07-01", "precision": "MONTH" } }""");
		String semester = createNode(degree, dated(null, "MILESTONE", "Semester 1", "2027-03-31", "DAY"));
		String enrol = createNode(degree, semester, "TASK", "Enrol");
		String exam = createNode(degree, enrol, "CHECKPOINT", "Entrance exam");
		String dropped = createNode(degree, null, "MILESTONE", "Dropped");
		patch("/api/v1/goals/{g}/nodes/{n}", degree, dropped).header(IF_MATCH, ifMatch(nodeVersion(degree, dropped)))
			.body("{ \"status\": \"CANCELLED\" }").exchange().expectStatus().isOk();
		put("/api/v1/goals/{g}/reward", degree).header(IF_MATCH, ifMatch(goalVersion(degree)))
			.body("{ \"description\": \"Trip\" }").exchange().expectStatus().isOk();
		note(degree, null, "Private goal note");
		impact(degree, "Tuition");
		String archived = createGoal("{ \"title\": \"Old\", \"primaryAreaKey\": \"LOVE\" }");
		post("/api/v1/goals/{g}/archive", archived).header(IF_MATCH, ifMatch(goalVersion(archived))).exchange()
			.expectStatus().isOk();

		DocumentContext export = getJson("/api/v1/exports/roadmap");
		assertThat(export.read("$.detailLevel", String.class)).isEqualTo("KEY_MILESTONES");
		assertThat(export.read("$.includeRewards", Boolean.class)).isFalse();
		assertThat(export.read("$.includeNotes", Boolean.class)).isFalse();
		assertThat(export.read("$.includeFinancialImpacts", Boolean.class)).isFalse();
		assertThat(export.read("$.goals[*].id", List.class)).containsExactly(degree);
		Map<String, Object> goal = export.read("$.goals[0]");
		assertThat(goal).containsEntry("reward", null).containsEntry("notes", null).containsEntry("financialImpacts",
				null);
		assertThat(export.read("$.goals[0].secondaryAreaKeys", List.class)).containsExactly("FINANCE");
		assertThat(export.read("$.goals[0].nodes[*].id", List.class)).containsExactly(semester, exam);
		assertThat(export.read("$.goals[0].nodes[1].parentId", String.class)).as("re-parented past the task")
			.isEqualTo(semester);
		assertThat(export.read("$.goals[0].nodes[1].depth", Integer.class)).isEqualTo(2);
		assertThat(export.read("$.goals[0].omittedNodeCount", Integer.class)).isEqualTo(2);
		assertThat(export.read("$.dateSpan.from", String.class)).isEqualTo("2027-03-31");
		assertThat(export.read("$.dateSpan.to", String.class)).isEqualTo("2028-07-31");
		assertThat(export.read("$.context.timezone", String.class)).isEqualTo("UTC");
		assertThat(export.read("$.context.areas[*].key", List.class)).containsExactlyInAnyOrder("CAREER", "FINANCE");
		assertThat(export.read("$.context.areas[0].colorToken", String.class)).isNotBlank();
		assertThat(export.jsonString()).doesNotContain("Private goal note", "Tuition", "Trip");
	}

	@Test
	void privateDetailsAreIncludedOnlyWhenRequested() {
		String goal = createGoal("{ \"title\": \"Move\", \"primaryAreaKey\": \"FAMILY\" }");
		String milestone = createNode(goal, null, "MILESTONE", "Find a flat");
		String task = createNode(goal, milestone, "TASK", "Call agent");
		put("/api/v1/goals/{g}/nodes/{n}/reward", goal, milestone)
			.header(IF_MATCH, ifMatch(nodeVersion(goal, milestone)))
			.body("{ \"description\": \"Housewarming\" }").exchange().expectStatus().isOk();
		note(goal, null, "Goal note");
		note(goal, milestone, "Milestone note");
		note(goal, task, "Task note");
		impact(goal, "Deposit");

		DocumentContext rewards = getJson("/api/v1/exports/roadmap?includeRewards=true");
		assertThat(rewards.read("$.goals[0].nodes[0].reward.description", String.class)).isEqualTo("Housewarming");
		assertThat(rewards.read("$.goals[0].notes", Object.class)).isNull();

		DocumentContext finance = getJson("/api/v1/exports/roadmap?includeFinancialImpacts=true");
		assertThat(finance.read("$.goals[0].financialImpacts[*].title", List.class)).containsExactly("Deposit");
		assertThat(finance.read("$.goals[0].financialImpacts[0].money.amount", String.class)).isEqualTo("1200.00");
		assertThat(finance.read("$.goals[0].financialImpacts[0]", Map.class)).containsEntry("notes", null);
		assertThat(finance.read("$.goals[0].notes", Object.class)).isNull();
		assertThat(finance.read("$.goals[0].nodes[0].reward", Object.class)).isNull();

		DocumentContext all = getJson(
				"/api/v1/exports/roadmap?includeNotes=true&includeFinancialImpacts=true&includeRewards=true");
		assertThat(all.read("$.goals[0].notes[*].body", List.class)).as("the task is not exported")
			.containsExactly("Goal note", "Milestone note");
		assertThat(all.read("$.goals[0].notes[1].nodeId", String.class)).isEqualTo(milestone);
		assertThat(all.read("$.goals[0].notes[0].format", String.class)).isEqualTo("PLAIN");
		assertThat(all.read("$.goals[0].financialImpacts[0].notes", String.class)).isEqualTo("Private assumption");

		DocumentContext detailed = getJson("/api/v1/exports/roadmap?includeNotes=true&detailLevel=DETAILED");
		assertThat(detailed.read("$.goals[0].notes[*].body", List.class)).containsExactly("Goal note",
				"Milestone note", "Task note");
		assertThat(detailed.read("$.goals[0].financialImpacts", Object.class)).isNull();
	}

	@Test
	void roadmapSelectionDetailLevelAndDateRange() {
		String degree = createGoal("""
				{ "title": "Degree", "primaryAreaKey": "CAREER",
				  "targetDate": { "date": "2030-01-01", "precision": "YEAR" } }""");
		createNode(degree, dated(null, "MILESTONE", "Thesis", "2027-06-15", "DAY"));
		createNode(degree, dated(null, "TASK", "Read", "2027-05-01", "MONTH"));
		createNode(degree, dated(null, "MILESTONE", "Graduation", "2029-09-01", "DAY"));
		createNode(degree, null, "MILESTONE", "Undated");
		String fitness = createGoal("""
				{ "title": "Fitness", "primaryAreaKey": "HEALTH",
				  "secondaryAreas": [ { "areaKey": "PASSION", "weight": null } ],
				  "targetDate": { "date": "2026-12-31", "precision": "DAY" } }""");
		String old = createGoal("{ \"title\": \"Old\", \"primaryAreaKey\": \"LOVE\" }");
		post("/api/v1/goals/{g}/archive", old).header(IF_MATCH, ifMatch(goalVersion(old))).exchange()
			.expectStatus().isOk();

		DocumentContext overview = getJson("/api/v1/exports/roadmap?detailLevel=OVERVIEW");
		assertThat(overview.read("$.goals[*].title", List.class)).containsExactly("Fitness", "Degree");
		assertThat(overview.read("$.goals[1].nodes", List.class)).isEmpty();
		assertThat(overview.read("$.goals[1].omittedNodeCount", Integer.class)).isEqualTo(4);

		DocumentContext in2027 = getJson("/api/v1/exports/roadmap?from=2027-01-01&to=2027-12-31&detailLevel=DETAILED");
		assertThat(in2027.read("$.goals[*].title", List.class)).as("Fitness ends before the range")
			.containsExactly("Degree");
		assertThat(in2027.read("$.goals[0].nodes[*].title", List.class)).containsExactly("Thesis", "Read", "Undated");
		assertThat(in2027.read("$.dateSpan.from", String.class)).isEqualTo("2027-05-01");
		assertThat(in2027.read("$.dateSpan.to", String.class)).isEqualTo("2030-12-31");
		assertThat(getJson("/api/v1/exports/roadmap?from=2027-01-01&to=2027-12-31&detailLevel=OVERVIEW")
			.read("$.goals[*].title", List.class)).as("kept by its nodes at any detail level")
			.containsExactly("Degree");

		assertThat(getJson("/api/v1/exports/roadmap?areaKey=PASSION").read("$.goals[*].id", List.class))
			.containsExactly(fitness);
		assertThat(getJson("/api/v1/exports/roadmap?goalId={a}&goalId={b}", old, degree).read("$.goals[*].id",
				List.class)).as("explicitly selected archived goal").containsExactly(degree, old);
		assertThat(getJson("/api/v1/exports/roadmap?goalId={a}&areaKey=HEALTH", degree).read("$.goals", List.class))
			.isEmpty();
		assertThat(getJson("/api/v1/exports/roadmap?goalId={a}", randomId()).read("$.dateSpan", Object.class))
			.isNull();

		get("/api/v1/exports/roadmap?from=2027-02-01&to=2027-01-01").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("to")
			.jsonPath("$.errors[0].code").isEqualTo("InvalidRange");
		get("/api/v1/exports/roadmap?detailLevel=EVERYTHING").exchange().expectStatus().isBadRequest();
	}

	@Test
	void calendarHasOnePagePerMonthWithKeyDeadlinesOnly() {
		String degree = createGoal("""
				{ "title": "Degree", "primaryAreaKey": "CAREER",
				  "targetDate": { "date": "2027-03-01", "precision": "QUARTER" } }""");
		String thesis = createNode(degree, dated(null, "MILESTONE", "Thesis", "2027-02-20", "DAY"));
		createNode(degree, dated(null, "CHECKPOINT", "Review", "2027-02-03", "APPROXIMATE"));
		createNode(degree, dated(null, "MILESTONE", "Draft", "2027-02-01", "MONTH"));
		createNode(degree, dated(null, "TASK", "Write", "2027-02-10", "DAY"));
		createNode(degree, dated(null, "MILESTONE", "Later", "2027-06-01", "DAY"));
		String cancelled = createNode(degree, dated(null, "MILESTONE", "Cancelled", "2027-02-05", "DAY"));
		patch("/api/v1/goals/{g}/nodes/{n}", degree, cancelled)
			.header(IF_MATCH, ifMatch(nodeVersion(degree, cancelled)))
			.body("{ \"status\": \"CANCELLED\" }").exchange().expectStatus().isOk();
		put("/api/v1/goals/{g}/nodes/{n}/reward", degree, thesis)
			.header(IF_MATCH, ifMatch(nodeVersion(degree, thesis)))
			.body("{ \"description\": \"Dinner\" }").exchange().expectStatus().isOk();

		DocumentContext calendar = getJson("/api/v1/exports/calendar?from=2027-01-15&to=2027-03-31");
		assertThat(calendar.read("$.from", String.class)).isEqualTo("2027-01-15");
		assertThat(calendar.read("$.to", String.class)).isEqualTo("2027-03-31");
		assertThat(calendar.read("$.nodeTypes", List.class)).containsExactly("MILESTONE", "CHECKPOINT");
		assertThat(calendar.read("$.months[*].month", List.class)).containsExactly("2027-01", "2027-02", "2027-03");
		assertThat(calendar.read("$.months[0].entries", List.class)).isEmpty();
		assertThat(calendar.read("$.months[1].entries[*].title", List.class)).as("by day, month-level last")
			.containsExactly("Review", "Thesis", "Draft");
		assertThat(calendar.read("$.months[1].entries[*].day", List.class)).containsExactly(3, 20, null);
		assertThat(calendar.read("$.months[1].entries[1].reward", Object.class)).isNull();
		assertThat(calendar.read("$.months[2].entries[*].title", List.class)).as("the quarter ends in March")
			.containsExactly("Degree");
		assertThat(calendar.read("$.months[2].entries[0]", Map.class)).containsEntry("nodeId", null)
			.containsEntry("nodeType", null)
			.containsEntry("status", "DRAFT")
			.containsEntry("areaKey", "CAREER")
			.containsEntry("day", null);
		assertThat(calendar.read("$.context.areas[*].key", List.class)).containsExactly("CAREER");

		DocumentContext tasks = getJson(
				"/api/v1/exports/calendar?from=2027-02-01&to=2027-02-28&nodeType=TASK&nodeType=MILESTONE&includeRewards=true");
		assertThat(tasks.read("$.nodeTypes", List.class)).containsExactly("MILESTONE", "TASK");
		assertThat(tasks.read("$.months[0].entries[*].title", List.class)).containsExactly("Write", "Thesis",
				"Draft");
		assertThat(tasks.read("$.months[0].entries[1].reward.description", String.class)).isEqualTo("Dinner");
	}

	@Test
	void calendarRangeDefaultsAndLimits() {
		YearMonth current = YearMonth.from(LocalDate.now(ZoneOffset.UTC));
		DocumentContext defaults = getJson("/api/v1/exports/calendar");
		assertThat(defaults.read("$.from", String.class)).isEqualTo(current.atDay(1).toString());
		assertThat(defaults.read("$.to", String.class)).isEqualTo(current.plusMonths(11).atEndOfMonth().toString());
		assertThat(defaults.read("$.months", List.class)).hasSize(12);

		DocumentContext fromOnly = getJson("/api/v1/exports/calendar?from=2027-05-10");
		assertThat(fromOnly.read("$.to", String.class)).isEqualTo("2028-04-30");
		DocumentContext toOnly = getJson("/api/v1/exports/calendar?to=2027-05-10");
		assertThat(toOnly.read("$.from", String.class)).isEqualTo("2026-06-01");
		assertThat(getJson("/api/v1/exports/calendar?from=2027-01-01&to=2031-12-31").read("$.months", List.class))
			.hasSize(60);

		get("/api/v1/exports/calendar?from=2027-01-01&to=2032-01-01").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("to")
			.jsonPath("$.errors[0].code").isEqualTo("InvalidRange");
		get("/api/v1/exports/calendar?from=2027-02-01&to=2027-01-01").exchange().expectStatus().isBadRequest();
	}

	private static String dated(String parentId, String type, String title, String date, String precision) {
		String parent = parentId == null ? "null" : "\"" + parentId + "\"";
		return """
				{ "parentId": %s, "nodeType": "%s", "title": "%s", "dueDate": { "date": "%s", "precision": "%s" } }"""
			.formatted(parent, type, title, date, precision);
	}

	private void note(String goal, String node, String body) {
		String nodeId = node == null ? "null" : "\"" + node + "\"";
		post("/api/v1/goals/{g}/notes", goal).body("{ \"nodeId\": %s, \"body\": \"%s\" }".formatted(nodeId, body))
			.exchange().expectStatus().isCreated();
	}

	private void impact(String goal, String title) {
		post("/api/v1/finance/goal-impacts").header("Idempotency-Key", randomId()).body("""
				{ "goalId": "%s", "title": "%s", "category": "ONE_TIME_COST", "state": "PLANNED",
				  "money": { "amount": "1200", "currency": "EUR" }, "frequency": "ONE_TIME",
				  "effectiveFrom": { "date": "2027-10-01", "precision": "MONTH" }, "notes": "Private assumption" }"""
			.formatted(goal, title)).exchange().expectStatus().isCreated();
	}

}
