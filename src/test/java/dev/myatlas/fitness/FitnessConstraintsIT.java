package dev.myatlas.fitness;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractConstraintsIT;
import dev.myatlas.NotViolable;

/**
 * Negative tests for every check, unique and foreign-key constraint of the fitness tables (V30–V34), plus the owner
 * {@code RESTRICT} and aggregate {@code CASCADE} behaviour (PLAN-DATABASE §10).
 */
@NotViolable(value = "uq_fitness_metric_owner_id_id",
		reason = "superset of the primary key; exists as the target of the composite entry FK")
class FitnessConstraintsIT extends AbstractConstraintsIT {

	private static final String PROFILE = """
			insert into atlas.fitness_profile (id, owner_id, current_sessions_per_week, target_sessions_per_week,
			  self_assessed_strength, goal_id, node_id, created_at, updated_at)
			values (gen_random_uuid(), ?, ?, ?, ?, ?, ?, now(), now())""";

	private static final String METRIC = """
			insert into atlas.fitness_metric (id, owner_id, name, kind, unit, direction, target_value, goal_id,
			  node_id, created_at, updated_at) values (?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now())""";

	private static final String ENTRY = """
			insert into atlas.fitness_metric_entry (id, owner_id, metric_id, measured_on, value, created_at)
			values (?, ?, ?, date '2026-01-01', ?, now())""";

	private static final String SESSION = """
			insert into atlas.fitness_training_session (id, owner_id, occurred_on, kind, title, duration_minutes,
			  perceived_effort, created_at, updated_at) values (?, ?, date '2026-01-01', ?, ?, ?, ?, now(), now())""";

	private static final String PRODUCT = """
			insert into atlas.fitness_product_note (id, owner_id, name, kind, status, cost_amount, cost_currency,
			  cost_frequency, created_at, updated_at) values (?, ?, ?, ?, ?, ?, ?, ?, now(), now())""";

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

	// V31 metrics

	@Test
	void metricNeedsAnExistingOwnerAndRestrictsItsDeletion() {
		assertViolates("fk_fitness_metric_owner", METRIC, UUID.randomUUID(), UUID.randomUUID(), "Weight", "BODY", "KG",
				"DECREASE", null, null, null);
		insertMetric(owner, "Weight");
		assertOwnerDeletionRestricted("fk_fitness_metric_owner", owner);
	}

	@Test
	void metricEnumsAndNameAreValid() {
		assertViolates("ck_fitness_metric_name_not_blank", METRIC, UUID.randomUUID(), owner, " ", "BODY", "KG",
				"DECREASE", null, null, null);
		assertViolates("ck_fitness_metric_kind", METRIC, UUID.randomUUID(), owner, "Weight", "HEALTH", "KG",
				"DECREASE", null, null, null);
		assertViolates("ck_fitness_metric_unit", METRIC, UUID.randomUUID(), owner, "Weight", "BODY", "STONE",
				"DECREASE", null, null, null);
		assertViolates("ck_fitness_metric_direction", METRIC, UUID.randomUUID(), owner, "Weight", "BODY", "KG",
				"DOWN", null, null, null);
	}

	@Test
	void metricTargetIsNotNegativeAndNodeNeedsItsGoal() {
		assertViolates("ck_fitness_metric_target_value", METRIC, UUID.randomUUID(), owner, "Weight", "BODY", "KG",
				"DECREASE", -1, null, null);
		assertViolates("ck_fitness_metric_node_needs_goal", METRIC, UUID.randomUUID(), owner, "Weight", "BODY", "KG",
				"DECREASE", null, null, UUID.randomUUID());
	}

	@Test
	void metricNameIsUniquePerOwnerIgnoringCase() {
		insertMetric(owner, "Body weight");
		assertViolates("ux_fitness_metric_owner_name", METRIC, UUID.randomUUID(), owner, "BODY WEIGHT", "BODY", "KG",
				"DECREASE", null, null, null);
		insertMetric(insertOwner(), "Body weight");
	}

	// V32 entries

	@Test
	void entryBelongsToAMetricOfTheSameOwnerAndIsDeletedWithIt() {
		UUID metric = insertMetric(owner, "Weight");
		assertViolates("fk_fitness_metric_entry_metric", ENTRY, UUID.randomUUID(), insertOwner(), metric, 80);
		assertViolates("ck_fitness_metric_entry_value", ENTRY, UUID.randomUUID(), owner, metric, -1);
		jdbc.update(ENTRY, UUID.randomUUID(), owner, metric, 80);
		jdbc.update("delete from atlas.fitness_metric where id = ?", metric);
		assertThat(jdbc.queryForObject("select count(*) from atlas.fitness_metric_entry where metric_id = ?",
				Integer.class, metric)).isZero();
	}

	// V33 training sessions

	@Test
	void trainingSessionNeedsAnExistingOwnerAndRestrictsItsDeletion() {
		assertViolates("fk_fitness_training_session_owner", SESSION, UUID.randomUUID(), UUID.randomUUID(), "CARDIO",
				"Run", 30, null);
		jdbc.update(SESSION, UUID.randomUUID(), owner, "CARDIO", "Run", 30, null);
		assertOwnerDeletionRestricted("fk_fitness_training_session_owner", owner);
	}

	@Test
	void trainingSessionValuesAreInRange() {
		assertViolates("ck_fitness_training_session_kind", SESSION, UUID.randomUUID(), owner, "YOGA", "Run", 30, null);
		assertViolates("ck_fitness_training_session_title_not_blank", SESSION, UUID.randomUUID(), owner, "CARDIO",
				" ", 30, null);
		assertViolates("ck_fitness_training_session_duration", SESSION, UUID.randomUUID(), owner, "CARDIO", "Run", 0,
				null);
		assertViolates("ck_fitness_training_session_duration", SESSION, UUID.randomUUID(), owner, "CARDIO", "Run",
				1441, null);
		assertViolates("ck_fitness_training_session_effort", SESSION, UUID.randomUUID(), owner, "CARDIO", "Run", 30,
				11);
	}

	// V34 product notes

	@Test
	void productNoteNeedsAnExistingOwnerAndRestrictsItsDeletion() {
		assertViolates("fk_fitness_product_note_owner", PRODUCT, UUID.randomUUID(), UUID.randomUUID(), "Creatine",
				"SUPPLEMENT", "USING", null, null, null);
		jdbc.update(PRODUCT, UUID.randomUUID(), owner, "Creatine", "SUPPLEMENT", "USING", null, null, null);
		assertOwnerDeletionRestricted("fk_fitness_product_note_owner", owner);
	}

	@Test
	void productNoteEnumsAndNameAreValid() {
		assertViolates("ck_fitness_product_note_name_not_blank", PRODUCT, UUID.randomUUID(), owner, " ", "SUPPLEMENT",
				"USING", null, null, null);
		assertViolates("ck_fitness_product_note_kind", PRODUCT, UUID.randomUUID(), owner, "Creatine", "DRUG",
				"USING", null, null, null);
		assertViolates("ck_fitness_product_note_status", PRODUCT, UUID.randomUUID(), owner, "Creatine", "SUPPLEMENT",
				"WANTED", null, null, null);
	}

	@Test
	void productNoteCostIsCompleteAndNotNegative() {
		assertViolates("ck_fitness_product_note_cost", PRODUCT, UUID.randomUUID(), owner, "Creatine", "SUPPLEMENT",
				"USING", 20, null, "MONTHLY");
		assertViolates("ck_fitness_product_note_cost", PRODUCT, UUID.randomUUID(), owner, "Creatine", "SUPPLEMENT",
				"USING", -1, "EUR", "MONTHLY");
		assertViolates("ck_fitness_product_note_cost_currency", PRODUCT, UUID.randomUUID(), owner, "Creatine",
				"SUPPLEMENT", "USING", 20, "eur", "MONTHLY");
		assertViolates("ck_fitness_product_note_cost_frequency", PRODUCT, UUID.randomUUID(), owner, "Creatine",
				"SUPPLEMENT", "USING", 20, "EUR", null);
		assertViolates("ck_fitness_product_note_cost_frequency", PRODUCT, UUID.randomUUID(), owner, "Creatine",
				"SUPPLEMENT", "USING", null, null, "MONTHLY");
		assertViolates("ck_fitness_product_note_cost_frequency", PRODUCT, UUID.randomUUID(), owner, "Creatine",
				"SUPPLEMENT", "USING", 20, "EUR", "WEEKLY");
	}

	private UUID insertMetric(UUID ownerId, String name) {
		UUID id = UUID.randomUUID();
		jdbc.update(METRIC, id, ownerId, name, "BODY", "KG", "DECREASE", null, null, null);
		return id;
	}

}
