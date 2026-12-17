package dev.myatlas.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

class DashboardIT extends GoalApiTest {

	@Test
	void anEmptyAtlasHasAnEmptyDashboard() {
		DocumentContext dashboard = getJson("/api/v1/dashboard");
		assertThat(dashboard.read("$.today", String.class)).isNotNull();
		assertThat((Object) dashboard.read("$.focus")).isNull();
		assertThat(dashboard.read("$.summary.activeGoals", Integer.class)).isZero();
		assertThat(dashboard.read("$.activeGoals", List.class)).isEmpty();
		assertThat(dashboard.read("$.lifeBalance[*].areaKey", List.class)).containsExactly("CAREER", "FINANCE",
				"HEALTH", "LOVE", "PASSION", "FRIENDSHIP", "FAMILY");
		assertThat(dashboard.read("$.lifeBalance[0].label", String.class)).isEqualTo("Career / Profession");
		assertThat((Object) dashboard.read("$.lifeBalance[0].progress")).isNull();
		assertThat((Object) dashboard.read("$.moneySnapshot")).isNull();
		assertThat((Object) dashboard.read("$.timeCapacity")).isNull();
		assertThat(dashboard.read("$", java.util.Map.class)).containsKeys("moneySnapshot", "timeCapacity");
		get("/api/v1/dashboard?horizonDays=0").exchange().expectStatus().isBadRequest();
	}

	@Test
	void dashboardSummarisesActiveGoals() {
		LocalDate today = LocalDate.now(ZoneOffset.UTC);
		String degree = createGoal("""
				{ "title": "Degree", "primaryAreaKey": "CAREER", "status": "ACTIVE",
				  "secondaryAreas": [ { "areaKey": "FINANCE", "weight": "0.5" } ],
				  "targetDate": { "date": "2030-07-01", "precision": "MONTH" } }""");
		String admission = createNode(degree, """
				{ "nodeType": "MILESTONE", "title": "Admission",
				  "dueDate": { "date": "%s", "precision": "DAY" } }""".formatted(today.plusDays(5)));
		String apply = createNode(degree, admission, "TASK", "Apply");
		String visa = createNode(degree, admission, "TASK", "Visa");
		String semester = createNode(degree, """
				{ "nodeType": "CHECKPOINT", "title": "Semester",
				  "dueDate": { "date": "%s", "precision": "DAY" } }""".formatted(today.plusDays(60)));
		createNode(degree, semester, "TASK", "Exams");
		post("/api/v1/goals/{g}/nodes/{n}/complete", degree, apply).exchange().expectStatus().isOk();
		patch("/api/v1/goals/{g}/nodes/{n}", degree, visa).header(IF_MATCH, ifMatch(nodeVersion(degree, visa)))
			.body("{ \"status\": \"IN_PROGRESS\" }")
			.exchange()
			.expectStatus().isOk();
		createGoal("{ \"title\": \"Someday\", \"primaryAreaKey\": \"CAREER\" }");
		String fitness = createGoal("""
				{ "title": "Fitness", "primaryAreaKey": "HEALTH", "status": "ACTIVE" }""");
		String run = createNode(fitness, null, "TASK", "Run");
		post("/api/v1/goals/{g}/nodes/{n}/complete", fitness, run).exchange().expectStatus().isOk();

		DocumentContext dashboard = getJson("/api/v1/dashboard");
		assertThat(dashboard.read("$.summary.activeGoals", Integer.class)).isEqualTo(2);
		assertThat(dashboard.read("$.summary.achievedWaypoints", Integer.class)).isZero();
		assertThat(dashboard.read("$.activeGoals[*].title", List.class)).containsExactly("Degree", "Fitness");
		assertThat(dashboard.read("$.focus.nodeId", String.class)).isEqualTo(admission);
		assertThat(dashboard.read("$.focus.reason", String.class)).isEqualTo("NEXT_AVAILABLE_NODE");
		assertThat(dashboard.read("$.activeGoals[0].progress.percent", String.class)).isEqualTo("25.0");
		assertThat(dashboard.read("$.activeGoals[0].nextNode.id", String.class)).isEqualTo(admission);
		assertThat(dashboard.read("$.activeGoals[0].nextNode.status", String.class)).isEqualTo("IN_PROGRESS");
		assertThat(dashboard.read("$.activeGoals[0].nextNode.availability.state", String.class))
			.isEqualTo("AVAILABLE");
		assertThat(dashboard.read("$.activeGoals[0].nextNode.progress.percent", String.class)).isEqualTo("50.0");
		assertThat(dashboard.read("$.activeGoals[0].keyDates[*].title", List.class))
			.containsExactly("Admission", "Semester");
		assertThat(dashboard.read("$.activeGoals[0].targetDate.date", String.class)).isEqualTo("2030-07-01");
		assertThat(dashboard.read("$.activeGoals[1].progress.percent", String.class)).isEqualTo("100.0");
		assertThat((Object) dashboard.read("$.activeGoals[1].nextNode")).isNull();

		assertThat(dashboard.read("$.lifeBalance[0].activeGoals", Integer.class)).isEqualTo(1);
		assertThat(dashboard.read("$.lifeBalance[0].progress.percent", String.class)).isEqualTo("25.0");
		assertThat(dashboard.read("$.lifeBalance[1].areaKey", String.class)).isEqualTo("FINANCE");
		assertThat(dashboard.read("$.lifeBalance[1].activeGoals", Integer.class)).isEqualTo(1);
		assertThat(dashboard.read("$.lifeBalance[2].progress.percent", String.class)).isEqualTo("100.0");

		assertThat(dashboard.read("$.upcomingDeadlines[*].nodeId", List.class)).containsExactly(admission);
		assertThat(getJson("/api/v1/dashboard?horizonDays=90").read("$.upcomingDeadlines[*].title", List.class))
			.containsExactly("Admission", "Semester");
		assertThat(dashboard.read("$.inProgress[*].nodeId", List.class)).containsExactly(visa);
		assertThat(dashboard.read("$.recentAchievements[*].nodeId", List.class)).containsExactly(run, apply);
		assertThat(dashboard.read("$.recentAchievements[0].nodeType", String.class)).isEqualTo("TASK");
	}

	@Test
	void moneyAndTimeTilesShowTheCurrentMonthAndWeek() {
		put("/api/v1/finance/baseline").header(IF_MATCH, ifMatch(0)).body("""
				{ "incomeSources": [
				    { "name": "Salary", "kind": "EMPLOYMENT", "money": { "amount": "3000", "currency": "EUR" },
				      "frequency": "MONTHLY", "basis": "NET", "effectiveFrom": "2026-01-01" } ],
				  "expenses": [
				    { "category": "RENT", "money": { "amount": "1000", "currency": "EUR" }, "frequency": "MONTHLY",
				      "effectiveFrom": "2026-01-01" } ],
				  "savingPositions": [] }""").exchange().expectStatus().isOk();
		String goal = createGoal("""
				{ "title": "Fitness", "primaryAreaKey": "HEALTH", "status": "ACTIVE" }""");
		impact(goal, "Gym", "EXPENSE", "50", "COMMITTED");
		impact(goal, "Coach", "EXPENSE", "120", "PLANNED");
		impact(goal, "Prize", "INCOME", "30", "SCENARIO");

		DocumentContext dashboard = getJson("/api/v1/dashboard");
		LocalDate today = LocalDate.parse(dashboard.read("$.today", String.class));
		assertThat(dashboard.read("$.moneySnapshot.month", String.class)).isEqualTo(YearMonth.from(today).toString());
		assertThat(dashboard.read("$.moneySnapshot.baselineVersion", Integer.class)).isEqualTo(1);
		assertThat(dashboard.read("$.moneySnapshot.currencies[*].currency", List.class)).containsExactly("EUR");
		assertThat(dashboard.read("$.moneySnapshot.currencies[0].income.amount", String.class)).isEqualTo("3000.00");
		assertThat(dashboard.read("$.moneySnapshot.currencies[0].expenses.amount", String.class)).isEqualTo("1000.00");
		assertThat(dashboard.read("$.moneySnapshot.currencies[0].goalCosts.amount", String.class)).isEqualTo("50.00");
		assertThat(dashboard.read("$.moneySnapshot.currencies[0].net.amount", String.class)).isEqualTo("1950.00");
		assertThat(dashboard.read("$.moneySnapshot.currencies[0].planned.goalCosts.amount", String.class))
			.isEqualTo("120.00");
		assertThat(dashboard.read("$.moneySnapshot.currencies[0].planned.goalIncome.amount", String.class))
			.isEqualTo("30.00");
		assertThat(dashboard.read("$.moneySnapshot.currencies[0].planned.savings.amount", String.class))
			.isEqualTo("0.00");
		assertThat((Object) dashboard.read("$.timeCapacity")).isNull();

		LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		put("/api/v1/capacity/availability").header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [ { "effectiveFrom": "%s", "mode": "WEEKLY_TOTAL", "totalMinutes": 300 } ] }"""
			.formatted(monday.minusWeeks(1))).exchange().expectStatus().isOk();
		post("/api/v1/capacity/commitments").body("""
				{ "title": "Office", "recurrence": "WEEKLY", "dayOfWeek": "MONDAY", "minutes": 480,
				  "effectiveFrom": "%s" }""".formatted(monday.minusWeeks(1))).exchange().expectStatus().isCreated();

		DocumentContext week = getJson("/api/v1/dashboard");
		assertThat(week.read("$.timeCapacity.weekStart", String.class)).isEqualTo(monday.toString());
		assertThat(week.read("$.timeCapacity.weekEnd", String.class)).isEqualTo(monday.plusDays(6).toString());
		assertThat(week.read("$.timeCapacity.availableMinutes", Integer.class)).isEqualTo(300);
		assertThat(week.read("$.timeCapacity.committedMinutes", Integer.class)).isEqualTo(480);
		assertThat(week.read("$.timeCapacity.freeMinutes", Integer.class)).isEqualTo(-180);
		assertThat(week.read("$.timeCapacity.plannedMinutes", Integer.class)).isZero();
		assertThat(week.read("$.timeCapacity.unplannedEstimateMinutes", Integer.class)).isZero();
		assertThat(week.read("$.timeCapacity.conflicts[*].type", List.class))
			.contains("COMMITMENTS_EXCEED_AVAILABILITY");
	}

	private void impact(String goal, String title, String category, String amount, String state) {
		post("/api/v1/finance/goal-impacts").header("Idempotency-Key", randomId()).body("""
				{ "goalId": "%s", "title": "%s", "category": "%s", "state": "%s",
				  "money": { "amount": "%s", "currency": "EUR" }, "frequency": "MONTHLY",
				  "effectiveFrom": { "date": "2026-01-01", "precision": "MONTH" } }"""
			.formatted(goal, title, category, state, amount)).exchange().expectStatus().isCreated();
	}

}
