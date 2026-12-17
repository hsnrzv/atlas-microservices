package dev.myatlas.capacity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractConstraintsIT;

/**
 * Negative tests for every check, unique and foreign-key constraint of the capacity tables (V17–V19), plus the owner
 * {@code RESTRICT} and aggregate {@code CASCADE} behaviour (PLAN-DATABASE §10).
 */
class CapacityConstraintsIT extends AbstractConstraintsIT {

	private static final String WEEKDAYS = "monday_minutes, tuesday_minutes, wednesday_minutes, thursday_minutes, "
			+ "friday_minutes, saturday_minutes, sunday_minutes";

	private UUID owner;

	@BeforeEach
	void fixture() {
		owner = insertOwner();
		insertAvailabilityRoot(owner);
	}

	// V17 availability

	@Test
	void availabilityRootNeedsAnExistingOwner() {
		assertViolates("fk_capacity_availability_owner", """
				insert into atlas.capacity_availability (owner_id, created_at, updated_at)
				values (?, now(), now())""", UUID.randomUUID());
	}

	@Test
	void availabilityEntryNeedsTheRoot() {
		assertViolates("fk_capacity_weekly_availability_root", totalEntry(), UUID.randomUUID(), "2026-11-02", 600);
	}

	@Test
	void effectiveFromIsUniquePerOwner() {
		jdbc.update(totalEntry(), owner, "2026-11-02", 600);
		assertViolates("uq_capacity_weekly_availability_owner_from", totalEntry(), owner, "2026-11-02", 300);
	}

	@Test
	void modeIsKnown() {
		assertViolates("ck_capacity_weekly_availability_mode", """
				insert into atlas.capacity_weekly_availability (id, owner_id, effective_from, mode, total_minutes)
				values (gen_random_uuid(), ?, date '2026-11-02', 'DAILY', 600)""", owner);
	}

	@Test
	void weeklyTotalNeedsTotalMinutes() {
		assertViolates("ck_capacity_weekly_availability_total", """
				insert into atlas.capacity_weekly_availability (id, owner_id, effective_from, mode)
				values (gen_random_uuid(), ?, date '2026-11-02', 'WEEKLY_TOTAL')""", owner);
		assertViolates("ck_capacity_weekly_availability_total", """
				insert into atlas.capacity_weekly_availability (id, owner_id, effective_from, mode, total_minutes, %s)
				values (gen_random_uuid(), ?, date '2026-11-02', 'PER_WEEKDAY', 600, 60, 60, 60, 60, 60, 60, 60)"""
			.formatted(WEEKDAYS), owner);
	}

	@Test
	void totalMinutesFitInAWeek() {
		assertViolates("ck_capacity_weekly_availability_total_range", totalEntry(), owner, "2026-11-02", 10081);
		assertViolates("ck_capacity_weekly_availability_total_range", totalEntry(), owner, "2026-11-02", -1);
	}

	@Test
	void perWeekdayNeedsAllSevenDaysAndWeeklyTotalNone() {
		assertViolates("ck_capacity_weekly_availability_weekdays", """
				insert into atlas.capacity_weekly_availability (id, owner_id, effective_from, mode, monday_minutes)
				values (gen_random_uuid(), ?, date '2026-11-02', 'PER_WEEKDAY', 60)""", owner);
		assertViolates("ck_capacity_weekly_availability_weekdays", """
				insert into atlas.capacity_weekly_availability (id, owner_id, effective_from, mode, total_minutes,
				  monday_minutes)
				values (gen_random_uuid(), ?, date '2026-11-02', 'WEEKLY_TOTAL', 600, 60)""", owner);
	}

	@Test
	void weekdayMinutesFitInADay() {
		assertViolates("ck_capacity_weekly_availability_weekday_range", weekdayEntry(), owner, 60, 60, 60, 60, 60,
				60, 1441);
		assertViolates("ck_capacity_weekly_availability_weekday_range", weekdayEntry(), owner, -1, 60, 60, 60, 60,
				60, 60);
	}

	@Test
	void availabilityRestrictsOwnerDeletionAndCascadesToEntries() {
		jdbc.update(totalEntry(), owner, "2026-11-02", 600);
		jdbc.update(weekdayEntry(), owner, 60, 60, 60, 60, 60, 0, 0);

		assertOwnerDeletionRestricted("fk_capacity_availability_owner", owner);

		jdbc.update("delete from atlas.capacity_availability where owner_id = ?", owner);
		assertThat(count("select count(*) from atlas.capacity_weekly_availability where owner_id = ?", owner))
			.isZero();
		deleteOwner(owner);
	}

	// V18 time commitments

	@Test
	void commitmentNeedsAnExistingOwner() {
		assertViolates("fk_capacity_time_commitment_owner", commitment(), UUID.randomUUID(), "Work", "WEEKLY", null,
				2400, null, null);
	}

	@Test
	void commitmentTitleIsNotBlank() {
		assertViolates("ck_capacity_time_commitment_title_not_blank", commitment(), owner, "  ", "WEEKLY", null, 60,
				null, null);
	}

	@Test
	void commitmentRecurrenceAndWeekdayAreKnown() {
		assertViolates("ck_capacity_time_commitment_recurrence", commitment(), owner, "Work", "DAILY", null, 60, null,
				null);
		assertViolates("ck_capacity_time_commitment_day_of_week", commitment(), owner, "Work", "WEEKLY", "MON", 60,
				null, null);
	}

	@Test
	void oneTimeCommitmentHasNoWeekdayAndNoEnd() {
		assertViolates("ck_capacity_time_commitment_one_time", commitment(), owner, "Dentist", "ONE_TIME", "MONDAY",
				60, null, null);
		assertViolates("ck_capacity_time_commitment_one_time", commitment(), owner, "Dentist", "ONE_TIME", null, 60,
				"2026-12-31", null);
	}

	@Test
	void commitmentMinutesFitInADayOrAWeek() {
		assertViolates("ck_capacity_time_commitment_minutes", commitment(), owner, "Work", "WEEKLY", null, 0, null,
				null);
		assertViolates("ck_capacity_time_commitment_minutes", commitment(), owner, "Work", "WEEKLY", null, 10081,
				null, null);
		assertViolates("ck_capacity_time_commitment_minutes", commitment(), owner, "Work", "WEEKLY", "MONDAY", 1441,
				null, null);
		assertViolates("ck_capacity_time_commitment_minutes", commitment(), owner, "Trip", "ONE_TIME", null, 1441,
				null, null);
		jdbc.update(commitment(), owner, "Work", "WEEKLY", null, 10080, null, null);
	}

	@Test
	void commitmentPeriodIsOrdered() {
		assertViolates("ck_capacity_time_commitment_period", commitment(), owner, "Work", "WEEKLY", null, 60,
				"2026-11-01", null);
	}

	@Test
	void commitmentNotesAreLimited() {
		assertViolates("ck_capacity_time_commitment_notes_length", commitment(), owner, "Work", "WEEKLY", null, 60,
				null, "x".repeat(2001));
	}

	@Test
	void commitmentsRestrictOwnerDeletion() {
		jdbc.update("delete from atlas.capacity_availability where owner_id = ?", owner);
		jdbc.update(commitment(), owner, "Work", "WEEKLY", "MONDAY", 480, "2027-06-30", "Office");
		assertOwnerDeletionRestricted("fk_capacity_time_commitment_owner", owner);
	}

	// V19 time plans

	@Test
	void goalPlanNeedsAnExistingOwner() {
		assertViolates("fk_capacity_goal_plan_owner", goalPlan(), UUID.randomUUID(), UUID.randomUUID());
	}

	@Test
	void timePlanEntryNeedsThePlan() {
		assertViolates("fk_capacity_time_plan_goal_plan", timePlan(), UUID.randomUUID(), 60, null, null);
	}

	@Test
	void plannedMinutesFitInAWeek() {
		UUID goal = UUID.randomUUID();
		jdbc.update(goalPlan(), goal, owner);
		assertViolates("ck_capacity_time_plan_minutes", timePlan(), goal, 0, null, null);
		assertViolates("ck_capacity_time_plan_minutes", timePlan(), goal, 10081, null, null);
	}

	@Test
	void planPeriodIsOrdered() {
		UUID goal = UUID.randomUUID();
		jdbc.update(goalPlan(), goal, owner);
		assertViolates("ck_capacity_time_plan_period", timePlan(), goal, 60, "2026-11-01", null);
	}

	@Test
	void planNotesAreLimited() {
		UUID goal = UUID.randomUUID();
		jdbc.update(goalPlan(), goal, owner);
		assertViolates("ck_capacity_time_plan_notes_length", timePlan(), goal, 60, null, "x".repeat(2001));
	}

	@Test
	void goalPlansRestrictOwnerDeletionAndCascadeToEntries() {
		jdbc.update("delete from atlas.capacity_availability where owner_id = ?", owner);
		UUID goal = UUID.randomUUID();
		jdbc.update(goalPlan(), goal, owner);
		jdbc.update(timePlan(), goal, 120, "2027-06-30", "Evenings");

		assertOwnerDeletionRestricted("fk_capacity_goal_plan_owner", owner);

		jdbc.update("delete from atlas.capacity_goal_plan where goal_id = ?", goal);
		assertThat(count("select count(*) from atlas.capacity_time_plan where goal_id = ?", goal)).isZero();
		deleteOwner(owner);
	}

	private void insertAvailabilityRoot(UUID ownerId) {
		jdbc.update("""
				insert into atlas.capacity_availability (owner_id, created_at, updated_at)
				values (?, now(), now())""", ownerId);
	}

	private static String totalEntry() {
		return """
				insert into atlas.capacity_weekly_availability (id, owner_id, effective_from, mode, total_minutes)
				values (gen_random_uuid(), ?, ?::date, 'WEEKLY_TOTAL', ?)""";
	}

	private static String weekdayEntry() {
		return """
				insert into atlas.capacity_weekly_availability (id, owner_id, effective_from, mode, %s)
				values (gen_random_uuid(), ?, date '2026-12-07', 'PER_WEEKDAY', ?, ?, ?, ?, ?, ?, ?)"""
			.formatted(WEEKDAYS);
	}

	private static String commitment() {
		return """
				insert into atlas.capacity_time_commitment (id, owner_id, title, recurrence, day_of_week, minutes,
				  effective_from, effective_to, notes, created_at, updated_at)
				values (gen_random_uuid(), ?, ?, ?, ?, ?, date '2026-11-02', ?::date, ?, now(), now())""";
	}

	private static String goalPlan() {
		return """
				insert into atlas.capacity_goal_plan (goal_id, owner_id, created_at, updated_at)
				values (?, ?, now(), now())""";
	}

	private static String timePlan() {
		return """
				insert into atlas.capacity_time_plan (id, goal_id, node_id, minutes_per_week, period_from, period_to,
				  notes)
				values (gen_random_uuid(), ?, gen_random_uuid(), ?, date '2026-11-02', ?::date, ?)""";
	}

}
