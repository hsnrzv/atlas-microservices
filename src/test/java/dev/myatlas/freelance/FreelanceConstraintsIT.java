package dev.myatlas.freelance;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractConstraintsIT;

/**
 * Negative tests for every check, unique and foreign-key constraint of the freelance tables (V40–V43), plus the
 * owner {@code RESTRICT} and aggregate {@code CASCADE} behaviour (PLAN-DATABASE §10).
 */
class FreelanceConstraintsIT extends AbstractConstraintsIT {

	private static final String PROFILE = """
			insert into atlas.freelance_profile (id, owner_id, target_monthly_income_amount,
			  target_monthly_income_currency, desired_project_count, desired_project_types, goal_id, node_id,
			  created_at, updated_at) values (gen_random_uuid(), ?, ?, ?, ?, ?, ?, ?, now(), now())""";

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

}
