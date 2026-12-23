package dev.myatlas.freelance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractConstraintsIT;
import dev.myatlas.NotViolable;

/**
 * Negative tests for every check, unique and foreign-key constraint of the freelance tables (V40–V43), plus the
 * owner {@code RESTRICT} and aggregate {@code CASCADE} behaviour (PLAN-DATABASE §10).
 */
@NotViolable(value = "uq_freelance_project_owner_id_id",
		reason = "superset of the primary key; exists as the target of composite FKs")
class FreelanceConstraintsIT extends AbstractConstraintsIT {

	private static final String PROFILE = """
			insert into atlas.freelance_profile (id, owner_id, target_monthly_income_amount,
			  target_monthly_income_currency, desired_project_count, desired_project_types, goal_id, node_id,
			  created_at, updated_at) values (gen_random_uuid(), ?, ?, ?, ?, ?, ?, ?, now(), now())""";

	private static final String PROJECT = """
			insert into atlas.freelance_project (id, owner_id, name, stage, closed_on, estimated_value_amount,
			  estimated_value_currency, expected_start, expected_end, goal_id, node_id, created_at, updated_at)
			values (gen_random_uuid(), ?, ?, ?, ?::date, ?, ?, ?::date, ?::date, ?, ?, now(), now())""";

	private static final String ENTRY = """
			insert into atlas.freelance_time_entry (id, owner_id, project_id, occurred_on, duration_minutes,
			  created_at, updated_at) values (gen_random_uuid(), ?, ?, date '2026-01-05', ?, now(), now())""";

	private static final String INCOME = """
			insert into atlas.freelance_project_income (project_id, impact_id, owner_id) values (?, ?, ?)""";

	private UUID owner;

	@BeforeEach
	void fixture() {
		owner = insertOwner();
	}

	// V40 profile

	@Test
	void profileNeedsAnExistingOwnerAndIsOnePerOwner() {
		assertViolates("fk_freelance_profile_owner", PROFILE, UUID.randomUUID(), null, null, null, null, null, null);
		jdbc.update(PROFILE, owner, null, null, null, null, null, null);
		assertViolates("ux_freelance_profile_owner", PROFILE, owner, null, null, null, null, null, null);
		assertOwnerDeletionRestricted("fk_freelance_profile_owner", owner);
	}

	@Test
	void profileTargetIncomeIsCompleteNonNegativeAndInAnIsoCurrency() {
		assertViolates("ck_freelance_profile_target_income", PROFILE, owner, 100, null, null, null, null, null);
		assertViolates("ck_freelance_profile_target_income", PROFILE, owner, null, "EUR", null, null, null, null);
		assertViolates("ck_freelance_profile_target_income", PROFILE, owner, -1, "EUR", null, null, null, null);
		assertViolates("ck_freelance_profile_target_income_currency", PROFILE, owner, 100, "eur", null, null, null,
				null);
	}

	@Test
	void profileProjectCountTypesAndNodeAreValid() {
		assertViolates("ck_freelance_profile_project_count", PROFILE, owner, null, null, 0, null, null, null);
		assertViolates("ck_freelance_profile_project_count", PROFILE, owner, null, null, 101, null, null, null);
		assertViolates("ck_freelance_profile_project_types_not_blank", PROFILE, owner, null, null, null, " ", null,
				null);
		assertViolates("ck_freelance_profile_node_needs_goal", PROFILE, owner, null, null, null, null, null,
				UUID.randomUUID());
	}

	// V41 projects

	@Test
	void projectNeedsAnExistingOwnerAndRestrictsItsDeletion() {
		assertViolates("fk_freelance_project_owner", PROJECT, UUID.randomUUID(), "Shop", "LEAD", null, null, null,
				null, null, null, null);
		insertProject(owner);
		assertOwnerDeletionRestricted("fk_freelance_project_owner", owner);
	}

	@Test
	void projectNameStageAndClosingDateAreValid() {
		assertViolates("ck_freelance_project_name_not_blank", PROJECT, owner, " ", "LEAD", null, null, null, null,
				null, null, null);
		assertViolates("ck_freelance_project_stage", PROJECT, owner, "Shop", "WON", null, null, null, null, null,
				null, null);
		assertViolates("ck_freelance_project_closed_on", PROJECT, owner, "Shop", "COMPLETED", null, null, null, null,
				null, null, null);
		assertViolates("ck_freelance_project_closed_on", PROJECT, owner, "Shop", "ACTIVE", "2026-01-01", null, null,
				null, null, null, null);
	}

	@Test
	void projectEstimatedValueDatesAndNodeAreValid() {
		assertViolates("ck_freelance_project_estimated_value", PROJECT, owner, "Shop", "LEAD", null, 100, null, null,
				null, null, null);
		assertViolates("ck_freelance_project_estimated_value", PROJECT, owner, "Shop", "LEAD", null, -1, "EUR", null,
				null, null, null);
		assertViolates("ck_freelance_project_estimated_value_currency", PROJECT, owner, "Shop", "LEAD", null, 100,
				"eur", null, null, null, null);
		assertViolates("ck_freelance_project_dates", PROJECT, owner, "Shop", "LEAD", null, null, null, "2026-02-01",
				"2026-01-31", null, null);
		assertViolates("ck_freelance_project_node_needs_goal", PROJECT, owner, "Shop", "LEAD", null, null, null,
				null, null, null, UUID.randomUUID());
	}

	// V42 time entries

	@Test
	void timeEntryBelongsToAProjectOfTheSameOwnerAndGoesWithIt() {
		UUID project = insertProject(owner);
		UUID other = insertOwner();
		assertViolates("fk_freelance_time_entry_project", ENTRY, other, project, 60);
		assertViolates("fk_freelance_time_entry_owner", ENTRY, UUID.randomUUID(), project, 60);
		jdbc.update(ENTRY, owner, project, 60);
		jdbc.update("delete from atlas.freelance_project where id = ?", project);
		assertThat(count("select count(*) from atlas.freelance_time_entry where project_id = ?", project)).isZero();
	}

	@Test
	void timeEntryDurationIsOneMinuteToOneDay() {
		UUID project = insertProject(owner);
		assertViolates("ck_freelance_time_entry_duration", ENTRY, owner, project, 0);
		assertViolates("ck_freelance_time_entry_duration", ENTRY, owner, project, 1441);
	}

	// V43 income links

	@Test
	void incomeLinkBelongsToAProjectOfTheSameOwnerAndGoesWithIt() {
		UUID project = insertProject(owner);
		assertViolates("fk_freelance_project_income_project", INCOME, project, UUID.randomUUID(), insertOwner());
		jdbc.update(INCOME, project, UUID.randomUUID(), owner);
		jdbc.update("delete from atlas.freelance_project where id = ?", project);
		assertThat(count("select count(*) from atlas.freelance_project_income where project_id = ?", project))
			.isZero();
	}

	@Test
	void anImpactBelongsToAtMostOneProject() {
		UUID impact = UUID.randomUUID();
		jdbc.update(INCOME, insertProject(owner), impact, owner);
		assertViolates("ux_freelance_project_income_impact", INCOME, insertProject(owner), impact, owner);
	}

	private UUID insertProject(UUID projectOwner) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				insert into atlas.freelance_project (id, owner_id, name, stage, created_at, updated_at)
				values (?, ?, 'Shop', 'ACTIVE', now(), now())""", id, projectOwner);
		return id;
	}

}
