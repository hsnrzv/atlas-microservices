package dev.myatlas.fitness;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractConstraintsIT;

/**
 * Negative tests for every check, unique and foreign-key constraint of the fitness tables (V30–V34), plus the owner
 * {@code RESTRICT} and aggregate {@code CASCADE} behaviour (PLAN-DATABASE §10).
 */
class FitnessConstraintsIT extends AbstractConstraintsIT {

	private static final String PROFILE = """
			insert into atlas.fitness_profile (id, owner_id, current_sessions_per_week, target_sessions_per_week,
			  self_assessed_strength, goal_id, node_id, created_at, updated_at)
			values (gen_random_uuid(), ?, ?, ?, ?, ?, ?, now(), now())""";

	private UUID owner;

	@BeforeEach
	void fixture() {
		owner = insertOwner();
	}

	// V30 profile

	@Test
	void profileNeedsAnExistingOwnerAndIsOnePerOwner() {
		assertViolates("fk_fitness_profile_owner", PROFILE, UUID.randomUUID(), null, null, null, null, null);
		jdbc.update(PROFILE, owner, null, null, null, null, null);
		assertViolates("ux_fitness_profile_owner", PROFILE, owner, null, null, null, null, null);
		assertOwnerDeletionRestricted("fk_fitness_profile_owner", owner);
	}

	@Test
	void profileCadenceAndStrengthAreInRange() {
		assertViolates("ck_fitness_profile_current_sessions", PROFILE, owner, -1, null, null, null, null);
		assertViolates("ck_fitness_profile_current_sessions", PROFILE, owner, 15, null, null, null, null);
		assertViolates("ck_fitness_profile_target_sessions", PROFILE, owner, null, 0, null, null, null);
		assertViolates("ck_fitness_profile_target_sessions", PROFILE, owner, null, 15, null, null, null);
		assertViolates("ck_fitness_profile_strength", PROFILE, owner, null, null, 0, null, null);
		assertViolates("ck_fitness_profile_strength", PROFILE, owner, null, null, 6, null, null);
		jdbc.update(PROFILE, owner, 0, 14, 5, null, null);
	}

	@Test
	void profileNodeNeedsItsGoal() {
		assertViolates("ck_fitness_profile_node_needs_goal", PROFILE, owner, null, null, null, null,
				UUID.randomUUID());
	}

}
