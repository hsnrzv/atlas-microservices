package dev.myatlas.capacity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

/** Capacity API (API-CONTRACT §9.9, BE-6.10…BE-6.13). */
class CapacityIT extends GoalApiTest {

	private static final String AVAILABILITY = "/api/v1/capacity/availability";

	private static final String COMMITMENTS = "/api/v1/capacity/commitments";

	private static final String PLAN = "/api/v1/capacity/plans/{goalId}";

	private static final String SUMMARY = "/api/v1/capacity/summary";

	private static final String WEEKDAYS = """
			{ "MONDAY": 120, "TUESDAY": 120, "WEDNESDAY": 60, "THURSDAY": 120, "FRIDAY": 0, "SATURDAY": 240,
			  "SUNDAY": 0 }""";

	// BE-6.10 availability

	@Test
	void availabilityIsEmptyWithVersionZeroBeforeTheFirstWrite() {
		get(AVAILABILITY).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("{ \"entries\": [], \"version\": 0 }");
	}

	@Test
	void putReplacesAllEntries() {
		DocumentContext first = read(put(AVAILABILITY).header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [
				  { "effectiveFrom": "2027-01-04", "mode": "WEEKLY_TOTAL", "totalMinutes": 600 },
				  { "effectiveFrom": "2026-11-02", "mode": "PER_WEEKDAY", "weekdayMinutes": %s } ] }"""
			.formatted(WEEKDAYS)).exchange().expectStatus().isOk().expectHeader().valueEquals("ETag", "\"1\""));
		assertThat(first.read("$.version", Integer.class)).isOne();
		assertThat(first.<List<String>>read("$.entries[*].effectiveFrom")).containsExactly("2026-11-02",
				"2027-01-04");
		assertThat(first.<Map<String, Integer>>read("$.entries[0].weekdayMinutes")).containsEntry("MONDAY", 120)
			.containsEntry("SATURDAY", 240)
			.hasSize(7);
		assertThat((Object) first.read("$.entries[0].totalMinutes")).isNull();
		assertThat(first.read("$.entries[1].totalMinutes", Integer.class)).isEqualTo(600);
		assertThat((Object) first.read("$.entries[1].weekdayMinutes")).isNull();

		put(AVAILABILITY).header(IF_MATCH, ifMatch(1)).body("""
				{ "entries": [ { "effectiveFrom": "2026-11-02", "mode": "WEEKLY_TOTAL", "totalMinutes": 300 } ] }""")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"2\"");
		DocumentContext replaced = getJson(AVAILABILITY);
		assertThat(replaced.<List<String>>read("$.entries[*].effectiveFrom")).containsExactly("2026-11-02");
		assertThat(replaced.read("$.entries[0].totalMinutes", Integer.class)).isEqualTo(300);
		assertThat(replaced.read("$.version", Integer.class)).isEqualTo(2);

		put(AVAILABILITY).header(IF_MATCH, ifMatch(2)).body("{ \"entries\": [] }").exchange().expectStatus().isOk();
		assertThat(getJson(AVAILABILITY).<List<Object>>read("$.entries")).isEmpty();
	}

	@Test
	void putRequiresTheCurrentVersion() {
		String body = "{ \"entries\": [] }";
		put(AVAILABILITY).body(body).exchange()
			.expectStatus().isEqualTo(428)
			.expectBody().jsonPath("$.code").isEqualTo("PRECONDITION_REQUIRED");
		put(AVAILABILITY).header(IF_MATCH, ifMatch(3)).body(body).exchange()
			.expectStatus().isEqualTo(412)
			.expectHeader().valueEquals("ETag", "\"0\"");
		put(AVAILABILITY).header(IF_MATCH, ifMatch(0)).body(body).exchange().expectStatus().isOk();
		put(AVAILABILITY).header(IF_MATCH, ifMatch(0)).body(body).exchange()
			.expectStatus().isEqualTo(412)
			.expectHeader().valueEquals("ETag", "\"1\"");
	}

	@Test
	void putValidatesEntries() {
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "WEEKLY_TOTAL", "totalMinutes": 600 },
				  { "effectiveFrom": "2026-11-02", "mode": "WEEKLY_TOTAL", "totalMinutes": 300 } ]""",
				"entries[1].effectiveFrom", "Unique");
		assertAvailabilityRejected("[ { \"effectiveFrom\": \"2026-11-02\", \"mode\": \"WEEKLY_TOTAL\" } ]",
				"entries[0].totalMinutes", "NotNull");
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "WEEKLY_TOTAL", "totalMinutes": 10081 } ]""",
				"entries[0].totalMinutes", "Max");
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "WEEKLY_TOTAL", "totalMinutes": 60,
				    "weekdayMinutes": %s } ]""".formatted(WEEKDAYS), "entries[0].weekdayMinutes", "Null");
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "PER_WEEKDAY", "totalMinutes": 60, "weekdayMinutes": %s } ]"""
			.formatted(WEEKDAYS), "entries[0].totalMinutes", "Null");
		assertAvailabilityRejected("[ { \"effectiveFrom\": \"2026-11-02\", \"mode\": \"PER_WEEKDAY\" } ]",
				"entries[0].weekdayMinutes", "NotNull");
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "PER_WEEKDAY", "weekdayMinutes": { "MONDAY": 60 } } ]""",
				"entries[0].weekdayMinutes.TUESDAY", "NotNull");
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "PER_WEEKDAY", "weekdayMinutes": %s } ]"""
			.formatted(WEEKDAYS.replace("\"SUNDAY\": 0", "\"SUNDAY\": 1441")), "entries[0].weekdayMinutes.SUNDAY",
				"Range");
		assertAvailabilityRejected("[ { \"mode\": \"WEEKLY_TOTAL\", \"totalMinutes\": 60 } ]",
				"entries[0].effectiveFrom", "NotNull");
		String tooMany = String.join(",", IntStream.range(0, 51)
			.mapToObj(i -> "{ \"effectiveFrom\": \"%s\", \"mode\": \"WEEKLY_TOTAL\", \"totalMinutes\": 60 }"
				.formatted(LocalDate.of(2026, 1, 5).plusWeeks(i)))
			.toList());
		assertAvailabilityRejected("[" + tooMany + "]", "entries", "Size");
		put(AVAILABILITY).header(IF_MATCH, ifMatch(0)).body("{}").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("entries");
		assertThat(getJson(AVAILABILITY).read("$.version", Integer.class)).isZero();
	}

	private void assertAvailabilityRejected(String entries, String field, String code) {
		put(AVAILABILITY).header(IF_MATCH, ifMatch(0)).body("{ \"entries\": " + entries + " }").exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

	// BE-6.11 time commitments

	@Test
	void commitmentLifecycle() {
		var created = post(COMMITMENTS).body("""
				{ "title": "Office", "recurrence": "WEEKLY", "dayOfWeek": "MONDAY", "minutes": 480,
				  "effectiveFrom": "2026-11-02", "effectiveTo": "2027-06-30", "notes": "Hybrid" }""")
			.exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"");
		DocumentContext office = read(created);
		String id = office.read("$.id");
		created.expectHeader().value("Location", location -> assertThat(location).endsWith(COMMITMENTS + "/" + id));
		assertThat(office.read("$.recurrence", String.class)).isEqualTo("WEEKLY");
		assertThat(office.read("$.dayOfWeek", String.class)).isEqualTo("MONDAY");
		assertThat(office.read("$.effectiveTo", String.class)).isEqualTo("2027-06-30");

		String dentist = createCommitment("""
				{ "title": "Dentist", "recurrence": "ONE_TIME", "minutes": 90, "effectiveFrom": "2026-10-15" }""");
		createCommitment("""
				{ "title": "Choir", "recurrence": "WEEKLY", "minutes": 120, "effectiveFrom": "2026-12-01" }""");
		assertThat(getJson(COMMITMENTS).<List<String>>read("$.content[*].title")).containsExactly("Dentist",
				"Office", "Choir");
		assertThat(getJson(COMMITMENTS + "?sort=title,desc").<List<String>>read("$.content[*].title"))
			.containsExactly("Office", "Dentist", "Choir");
		get(COMMITMENTS + "?sort=minutes").exchange().expectStatus().isBadRequest();

		get(COMMITMENTS + "/{id}", id).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().jsonPath("$.notes").isEqualTo("Hybrid");

		DocumentContext patched = read(patch(COMMITMENTS + "/{id}", id).header(IF_MATCH, ifMatch(0)).body("""
				{ "minutes": 1200, "dayOfWeek": null, "effectiveTo": null, "notes": null }""")
			.exchange().expectStatus().isOk().expectHeader().valueEquals("ETag", "\"1\""));
		assertThat(patched.read("$.minutes", Integer.class)).isEqualTo(1200);
		assertThat((Object) patched.read("$.dayOfWeek")).isNull();
		assertThat((Object) patched.read("$.effectiveTo")).isNull();
		assertThat((Object) patched.read("$.notes")).isNull();
		assertThat(patched.read("$.title", String.class)).isEqualTo("Office");

		patch(COMMITMENTS + "/{id}", id).body("{ \"minutes\": 60 }").exchange().expectStatus().isEqualTo(428);
		patch(COMMITMENTS + "/{id}", id).header(IF_MATCH, ifMatch(0)).body("{ \"minutes\": 60 }").exchange()
			.expectStatus().isEqualTo(412)
			.expectHeader().valueEquals("ETag", "\"1\"");
		delete(COMMITMENTS + "/{id}", dentist).exchange().expectStatus().isEqualTo(428);
		delete(COMMITMENTS + "/{id}", dentist).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isEqualTo(412);
		delete(COMMITMENTS + "/{id}", dentist).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isNoContent();
		get(COMMITMENTS + "/{id}", dentist).exchange()
			.expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("RESOURCE_NOT_FOUND");
		get(COMMITMENTS + "/{id}", randomId()).exchange().expectStatus().isNotFound();
		assertThat(getJson(COMMITMENTS).<List<String>>read("$.content[*].title")).containsExactly("Office", "Choir");
	}

	@Test
	void commitmentRulesAreValidated() {
		assertCommitmentRejected("""
				{ "title": " ", "recurrence": "WEEKLY", "minutes": 60, "effectiveFrom": "2026-11-02" }""", "title",
				"NotBlank");
		assertCommitmentRejected("""
				{ "title": "Work", "recurrence": "WEEKLY", "minutes": 0, "effectiveFrom": "2026-11-02" }""", "minutes",
				"Min");
		assertCommitmentRejected("""
				{ "title": "Work", "recurrence": "WEEKLY", "minutes": 10081, "effectiveFrom": "2026-11-02" }""",
				"minutes", "Max");
		assertCommitmentRejected("""
				{ "title": "Work", "recurrence": "WEEKLY", "dayOfWeek": "MONDAY", "minutes": 1441,
				  "effectiveFrom": "2026-11-02" }""", "minutes", "Max");
		assertCommitmentRejected("""
				{ "title": "Trip", "recurrence": "ONE_TIME", "minutes": 1441, "effectiveFrom": "2026-11-02" }""",
				"minutes", "Max");
		assertCommitmentRejected("""
				{ "title": "Trip", "recurrence": "ONE_TIME", "dayOfWeek": "MONDAY", "minutes": 60,
				  "effectiveFrom": "2026-11-02" }""", "dayOfWeek", "Null");
		assertCommitmentRejected("""
				{ "title": "Trip", "recurrence": "ONE_TIME", "minutes": 60, "effectiveFrom": "2026-11-02",
				  "effectiveTo": "2026-11-03" }""", "effectiveTo", "Null");
		assertCommitmentRejected("""
				{ "title": "Work", "recurrence": "WEEKLY", "minutes": 60, "effectiveFrom": "2026-11-02",
				  "effectiveTo": "2026-11-01" }""", "effectiveTo", "InvalidRange");
		assertCommitmentRejected("{ \"title\": \"Work\", \"recurrence\": \"WEEKLY\", \"minutes\": 60 }",
				"effectiveFrom", "NotNull");

		String id = createCommitment("""
				{ "title": "Work", "recurrence": "WEEKLY", "minutes": 2400, "effectiveFrom": "2026-11-02",
				  "effectiveTo": "2027-06-30" }""");
		assertCommitmentPatchRejected(id, "{ \"title\": null }", "title", "NotNull");
		assertCommitmentPatchRejected(id, "{ \"minutes\": null }", "minutes", "NotNull");
		assertCommitmentPatchRejected(id, "{ \"dayOfWeek\": \"FRIDAY\" }", "minutes", "Max");
		assertCommitmentPatchRejected(id, "{ \"recurrence\": \"ONE_TIME\", \"minutes\": 60 }", "effectiveTo",
				"Null");
		assertCommitmentPatchRejected(id, "{ \"effectiveFrom\": \"2027-07-01\" }", "effectiveTo",
				"InvalidRange");
		patch(COMMITMENTS + "/{id}", id).header(IF_MATCH, ifMatch(0)).body("{ \"colour\": \"red\" }").exchange()
			.expectStatus().isBadRequest();
		assertThat(getJson(COMMITMENTS + "/{id}", id).read("$.version", Integer.class)).isZero();
	}

	// BE-6.12 time plans

	@Test
	void planIsEmptyBeforeTheFirstWriteAndPutReplacesAllEntries() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Thesis");
		get(PLAN, goal).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("{ \"goalId\": \"%s\", \"entries\": [], \"version\": 0 }".formatted(goal));

		DocumentContext plan = read(put(PLAN, goal).header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [
				  { "nodeId": "%s", "minutesPerWeek": 300, "periodFrom": "2026-11-02", "periodTo": "2027-01-31",
				    "notes": "Writing" },
				  { "minutesPerWeek": 120, "periodFrom": "2027-02-01" } ] }""".formatted(milestone))
			.exchange().expectStatus().isOk().expectHeader().valueEquals("ETag", "\"1\""));
		assertThat(plan.read("$.goalId", String.class)).isEqualTo(goal);
		assertThat(plan.read("$.version", Integer.class)).isOne();
		assertThat((Object) plan.read("$.entries[0].nodeId")).isNull();
		assertThat(plan.read("$.entries[0].minutesPerWeek", Integer.class)).isEqualTo(120);
		assertThat(plan.read("$.entries[1].nodeId", String.class)).isEqualTo(milestone);
		assertThat(plan.read("$.entries[1].periodTo", String.class)).isEqualTo("2027-01-31");
		assertThat(plan.read("$.entries[1].notes", String.class)).isEqualTo("Writing");

		put(PLAN, goal).body("{ \"entries\": [] }").exchange().expectStatus().isEqualTo(428);
		put(PLAN, goal).header(IF_MATCH, ifMatch(0)).body("{ \"entries\": [] }").exchange()
			.expectStatus().isEqualTo(412)
			.expectHeader().valueEquals("ETag", "\"1\"");
		put(PLAN, goal).header(IF_MATCH, ifMatch(1)).body("""
				{ "entries": [ { "minutesPerWeek": 60, "periodFrom": "2026-11-02" } ] }""")
			.exchange().expectStatus().isOk();
		DocumentContext replaced = getJson(PLAN, goal);
		assertThat(replaced.<List<Integer>>read("$.entries[*].minutesPerWeek")).containsExactly(60);
		assertThat(replaced.read("$.version", Integer.class)).isEqualTo(2);
	}

	@Test
	void planNeedsAnOwnGoalAndItsNodes() {
		get(PLAN, randomId()).exchange()
			.expectStatus().isNotFound()
			.expectBody().jsonPath("$.code").isEqualTo("RESOURCE_NOT_FOUND");
		put(PLAN, randomId()).header(IF_MATCH, ifMatch(0)).body("{ \"entries\": [] }").exchange()
			.expectStatus().isNotFound();

		String goal = createGoal();
		String otherGoalNode = createNode(createGoal(), null, "TASK", "Elsewhere");
		assertPlanRejected(goal, """
				[ { "nodeId": "%s", "minutesPerWeek": 60, "periodFrom": "2026-11-02" } ]""".formatted(otherGoalNode),
				"entries[0].nodeId", "NotFound");
		assertPlanRejected(goal, """
				[ { "minutesPerWeek": 60, "periodFrom": "2026-11-02", "periodTo": "2026-11-01" } ]""",
				"entries[0].periodTo", "InvalidRange");
		assertPlanRejected(goal, "[ { \"minutesPerWeek\": 0, \"periodFrom\": \"2026-11-02\" } ]",
				"entries[0].minutesPerWeek", "Min");
		assertPlanRejected(goal, "[ { \"minutesPerWeek\": 10081, \"periodFrom\": \"2026-11-02\" } ]",
				"entries[0].minutesPerWeek", "Max");
		assertPlanRejected(goal, "[ { \"minutesPerWeek\": 60 } ]", "entries[0].periodFrom", "NotNull");
		String tooMany = String.join(",", IntStream.range(0, 101)
			.mapToObj(i -> "{ \"minutesPerWeek\": 60, \"periodFrom\": \"2026-11-02\" }")
			.toList());
		assertPlanRejected(goal, "[" + tooMany + "]", "entries", "Size");
		assertThat(getJson(PLAN, goal).read("$.version", Integer.class)).isZero();
	}

	@Test
	void deletingNodesRemovesTheirPlanEntries() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Thesis");
		String task = createNode(goal, milestone, "TASK", "Write chapter 1");
		String other = createNode(goal, null, "TASK", "Exam");
		put(PLAN, goal).header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [
				  { "minutesPerWeek": 60, "periodFrom": "2026-11-02" },
				  { "nodeId": "%s", "minutesPerWeek": 120, "periodFrom": "2026-11-02" },
				  { "nodeId": "%s", "minutesPerWeek": 180, "periodFrom": "2026-11-02" },
				  { "nodeId": "%s", "minutesPerWeek": 240, "periodFrom": "2026-11-02" } ] }"""
			.formatted(milestone, task, other)).exchange().expectStatus().isOk();

		delete("/api/v1/goals/{g}/nodes/{n}?cascade=true", goal, milestone)
			.header(IF_MATCH, ifMatch(nodeVersion(goal, milestone)))
			.exchange()
			.expectStatus().isNoContent();

		DocumentContext plan = getJson(PLAN, goal);
		assertThat(plan.<List<Integer>>read("$.entries[*].minutesPerWeek")).containsExactly(60, 240);
		assertThat(plan.read("$.version", Integer.class)).isEqualTo(2);

		delete("/api/v1/goals/{g}/nodes/{n}", goal, other).header(IF_MATCH, ifMatch(nodeVersion(goal, other)))
			.exchange()
			.expectStatus().isNoContent();
		assertThat(getJson(PLAN, goal).read("$.version", Integer.class)).isEqualTo(3);
		String unplanned = createNode(goal, null, "TASK", "Unplanned");
		delete("/api/v1/goals/{g}/nodes/{n}", goal, unplanned)
			.header(IF_MATCH, ifMatch(nodeVersion(goal, unplanned)))
			.exchange()
			.expectStatus().isNoContent();
		assertThat(getJson(PLAN, goal).read("$.version", Integer.class)).isEqualTo(3);
	}

	@Test
	void deletingTheGoalRemovesItsPlan() {
		String goal = createGoal();
		put(PLAN, goal).header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [ { "minutesPerWeek": 60, "periodFrom": "2026-11-02" } ] }""")
			.exchange().expectStatus().isOk();
		delete("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(goalVersion(goal)))
			.exchange()
			.expectStatus().isNoContent();
		get(PLAN, goal).exchange().expectStatus().isNotFound();
		assertThat(jdbc.queryForObject("select count(*) from atlas.capacity_goal_plan where goal_id = ?::uuid",
				Integer.class, goal)).isZero();
		assertThat(jdbc.queryForObject("select count(*) from atlas.capacity_time_plan where goal_id = ?::uuid",
				Integer.class, goal)).isZero();
	}

	private void assertPlanRejected(String goalId, String entries, String field, String code) {
		assertRejected(put(PLAN, goalId).header(IF_MATCH, ifMatch(0)).body("{ \"entries\": " + entries + " }"),
				field, code);
	}

	// BE-6.13 weekly summary

	@Test
	void summaryComparesAvailableCommittedAndPlannedTime() {
		put(AVAILABILITY).header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [ { "effectiveFrom": "2026-11-02", "mode": "WEEKLY_TOTAL", "totalMinutes": 600 } ] }""")
			.exchange().expectStatus().isOk();
		String work = createCommitment("""
				{ "title": "Work", "recurrence": "WEEKLY", "dayOfWeek": "MONDAY", "minutes": 480,
				  "effectiveFrom": "2026-01-05" }""");
		createCommitment("""
				{ "title": "Dentist", "recurrence": "ONE_TIME", "minutes": 60, "effectiveFrom": "2026-11-11" }""");
		createCommitment("""
				{ "title": "Later", "recurrence": "ONE_TIME", "minutes": 60, "effectiveFrom": "2026-11-20" }""");
		String thesis = createGoal("""
				{ "title": "Thesis", "primaryAreaKey": "CAREER", "status": "ACTIVE",
				  "expectedWeeklyEffortMinutes": 300 }""");
		String chapter = createNode(thesis, null, "TASK", "Chapter 1");
		put(PLAN, thesis).header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [ { "nodeId": "%s", "minutesPerWeek": 90, "periodFrom": "2026-11-01" } ] }"""
			.formatted(chapter)).exchange().expectStatus().isOk();
		String marathon = createGoal("""
				{ "title": "Marathon", "primaryAreaKey": "HEALTH", "status": "ACTIVE",
				  "expectedWeeklyEffortMinutes": 240 }""");
		String paused = createGoal("""
				{ "title": "Piano", "primaryAreaKey": "PASSION", "status": "PAUSED" }""");
		put(PLAN, paused).header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [ { "minutesPerWeek": 999, "periodFrom": "2026-01-05" } ] }""")
			.exchange().expectStatus().isOk();

		DocumentContext week = getJson(SUMMARY + "?weekOf=2026-11-09");
		assertThat(week.read("$.weekStart", String.class)).isEqualTo("2026-11-09");
		assertThat(week.read("$.weekEnd", String.class)).isEqualTo("2026-11-15");
		assertThat(week.read("$.availableMinutes", Integer.class)).isEqualTo(600);
		assertThat(week.read("$.availability.effectiveFrom", String.class)).isEqualTo("2026-11-02");
		assertThat(week.read("$.availability.mode", String.class)).isEqualTo("WEEKLY_TOTAL");
		assertThat(week.read("$.committedMinutes", Integer.class)).isEqualTo(540);
		assertThat(week.read("$.freeMinutes", Integer.class)).isEqualTo(60);
		assertThat(week.read("$.plannedMinutes", Integer.class)).isEqualTo(90);
		assertThat(week.<List<String>>read("$.commitments[*].title")).containsExactly("Work", "Dentist");
		assertThat(week.read("$.commitments[0].commitmentId", String.class)).isEqualTo(work);
		assertThat(week.read("$.commitments[0].minutes", Integer.class)).isEqualTo(480);
		assertThat(week.<List<Map<String, Object>>>read("$.plans")).singleElement()
			.isEqualTo(Map.of("goalId", thesis, "goalTitle", "Thesis", "nodeId", chapter, "nodeTitle", "Chapter 1",
					"minutesPerWeek", 90));
		assertThat(week.<List<Map<String, Object>>>read("$.unplannedEstimates")).singleElement()
			.isEqualTo(Map.of("goalId", marathon, "goalTitle", "Marathon", "expectedWeeklyEffortMinutes", 240));
		assertThat(week.<List<String>>read("$.conflicts[*].type")).containsExactly("OVER_CAPACITY");
		assertThat(week.read("$.conflicts[0].minutes", Integer.class)).isEqualTo(30);
		assertThat(week.read("$.conflicts[0].message", String.class)).contains("1 h 30 min").contains("30 min");

		DocumentContext before = getJson(SUMMARY + "?weekOf=2026-11-01");
		assertThat((Object) before.read("$.availableMinutes")).isNull();
		assertThat((Object) before.read("$.availability")).isNull();
		assertThat((Object) before.read("$.freeMinutes")).isNull();
		assertThat(before.read("$.weekEnd", String.class)).isEqualTo("2026-11-07");
		assertThat(before.read("$.committedMinutes", Integer.class)).isEqualTo(480);
		assertThat(before.read("$.plannedMinutes", Integer.class)).isEqualTo(90);
		assertThat(before.<List<String>>read("$.conflicts[*].type")).containsExactly("NO_AVAILABILITY");
		assertThat(before.read("$.conflicts[0].minutes", Integer.class)).isEqualTo(570);
	}

	@Test
	void summaryDefaultsToTheCurrentIsoWeek() {
		DocumentContext week = getJson(SUMMARY);
		LocalDate weekStart = LocalDate.parse(week.read("$.weekStart", String.class));
		assertThat(weekStart.getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
		assertThat(ChronoUnit.DAYS.between(weekStart, LocalDate.now(ZoneOffset.UTC))).isBetween(0L, 7L);
		assertThat(week.read("$.weekEnd", String.class)).isEqualTo(weekStart.plusDays(6).toString());
		assertThat(week.<List<Object>>read("$.conflicts")).isEmpty();
		get(SUMMARY + "?weekOf=09.11.2026").exchange().expectStatus().isBadRequest();
	}

	private String createCommitment(String body) {
		return read(post(COMMITMENTS).body(body).exchange().expectStatus().isCreated()).read("$.id");
	}

	private void assertCommitmentRejected(String body, String field, String code) {
		assertRejected(post(COMMITMENTS).body(body), field, code);
	}

	private void assertCommitmentPatchRejected(String id, String body, String field, String code) {
		assertRejected(patch(COMMITMENTS + "/{id}", id).header(IF_MATCH, ifMatch(0)).body(body), field, code);
	}

	private static void assertRejected(RestTestClient.RequestHeadersSpec<?> request,
			String field, String code) {
		request.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

}
