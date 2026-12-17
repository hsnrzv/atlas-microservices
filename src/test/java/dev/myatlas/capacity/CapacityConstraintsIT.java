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

}
