package dev.myatlas.finance;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.UUID;

import dev.myatlas.AbstractConstraintsIT;
import org.junit.jupiter.api.Test;

/**
 * Negative tests for every check, unique and foreign-key constraint of the finance tables and the owner
 * {@code RESTRICT} behaviour (PLAN-DATABASE §10).
 */
class FinanceConstraintsIT extends AbstractConstraintsIT {

	private static final String BASELINE = """
			insert into atlas.finance_baseline (owner_id, created_at, updated_at) values (?, now(), now())""";

	private static final String INCOME = """
			insert into atlas.finance_income_source (id, owner_id, sort_order, name, kind, amount, currency, frequency,
			    basis, effective_from, effective_to, origin_impact_id)
			values (gen_random_uuid(), ?, 0, ?, ?, ?, ?, ?, ?, ?::date, ?::date, ?)""";

	private static final String EXPENSE = """
			insert into atlas.finance_expense (id, owner_id, sort_order, category, name, amount, currency, frequency,
			    effective_from, effective_to, origin_impact_id)
			values (gen_random_uuid(), ?, 0, ?, ?, ?, ?, ?, ?::date, ?::date, ?)""";

	private static final String SAVING = """
			insert into atlas.finance_saving_position (id, owner_id, sort_order, category, name, kind, amount, currency,
			    frequency, valuation_date, effective_from, effective_to, origin_impact_id)
			values (gen_random_uuid(), ?, 0, ?, ?, ?, ?, ?, ?, ?::date, ?::date, ?::date, ?)""";

	private static final String IMPACT = """
			insert into atlas.finance_goal_impact (id, owner_id, goal_id, title, category, amount, currency, amount_low,
			    amount_high, frequency, effective_from, effective_from_precision, effective_to, effective_to_precision,
			    state, realized_at, created_at, updated_at)
			values (?, ?, gen_random_uuid(), ?, ?, ?, ?, ?, ?, ?, ?::date, ?, ?::date, ?, ?, ?::timestamptz, now(), now())""";

	private static final String SCHEDULE = """
			insert into atlas.finance_goal_impact_schedule_item (impact_id, due_date, amount, currency)
			values (?, ?::date, ?, ?)""";

	private static final String IDEMPOTENCY = """
			insert into atlas.finance_idempotency_key (owner_id, endpoint, idempotency_key, request_hash, state,
			    response_status, created_at, expires_at)
			values (?, 'POST /finance/goal-impacts', gen_random_uuid(), ?, ?, ?, now(), now() + interval '1 day')""";

	private static final String HASH = "a".repeat(64);

	/** A valid impact row: id, owner, title, category, amount, currency, low, high, frequency, from, precision, to,
	 * precision, state, realizedAt. */
	private static Object[] impactRow(UUID id, UUID owner) {
		return new Object[] { id, owner, "Tuition", "EXPENSE", new BigDecimal("100"), "EUR", null, null, "MONTHLY",
				"2026-01-01", "MONTH", null, null, "PLANNED", null };
	}

	private UUID impact(UUID owner) {
		UUID id = UUID.randomUUID();
		jdbc.update(IMPACT, impactRow(id, owner));
		return id;
	}

	private void impactViolates(String constraint, UUID owner, int index, Object value, Object... more) {
		Object[] row = impactRow(UUID.randomUUID(), owner);
		row[index] = value;
		for (int i = 0; i < more.length; i += 2) {
			row[(int) more[i]] = more[i + 1];
		}
		assertViolates(constraint, IMPACT, row);
	}

	private UUID baseline() {
		UUID owner = insertOwner();
		jdbc.update(BASELINE, owner);
		return owner;
	}

	private void income(String constraint, UUID owner, String name, String kind, String amount, String currency,
			String frequency, String basis, String to, UUID origin) {
		assertViolates(constraint, INCOME, owner, name, kind, new BigDecimal(amount), currency, frequency,
				basis, "2026-01-01", to, origin);
	}

	private void expense(String constraint, UUID owner, String category, String name, String amount,
			String currency, String frequency, String to, UUID origin) {
		assertViolates(constraint, EXPENSE, owner, category, name, new BigDecimal(amount), currency,
				frequency, "2026-01-01", to, origin);
	}

	private void saving(String constraint, UUID owner, String category, String name, String kind,
			String amount, String frequency, String valuation, String from, String to, UUID origin) {
		assertViolates(constraint, SAVING, owner, category, name, kind, new BigDecimal(amount), "EUR",
				frequency, valuation, from, to, origin);
	}

	@Test
	void baselineNeedsAnExistingOwner() {
		assertViolates("fk_finance_baseline_owner", BASELINE, UUID.randomUUID());
	}

	@Test
	void incomeSourceConstraints() {
		UUID owner = baseline();
		income("fk_finance_income_source_baseline", insertOwner(), "Salary", "EMPLOYMENT", "1", "EUR", "MONTHLY",
				"NET", null, null);
		income("ck_finance_income_source_name_not_blank", owner, " ", "EMPLOYMENT", "1", "EUR", "MONTHLY", "NET",
				null, null);
		income("ck_finance_income_source_kind", owner, "Salary", "PENSION", "1", "EUR", "MONTHLY", "NET", null,
				null);
		income("ck_finance_income_source_amount", owner, "Salary", "EMPLOYMENT", "-1", "EUR", "MONTHLY", "NET",
				null, null);
		income("ck_finance_income_source_currency", owner, "Salary", "EMPLOYMENT", "1", "eur", "MONTHLY", "NET",
				null, null);
		income("ck_finance_income_source_frequency", owner, "Salary", "EMPLOYMENT", "1", "EUR", "CUSTOM", "NET",
				null, null);
		income("ck_finance_income_source_basis", owner, "Salary", "EMPLOYMENT", "1", "EUR", "MONTHLY", "BOTH",
				null, null);
		income("ck_finance_income_source_period", owner, "Salary", "EMPLOYMENT", "1", "EUR", "MONTHLY", "NET",
				"2025-12-31", null);
		income("fk_finance_income_source_origin_impact", owner, "Salary", "EMPLOYMENT", "1", "EUR", "MONTHLY", "NET",
				null, impact(insertOwner()));
		UUID origin = impact(owner);
		jdbc.update(INCOME, owner, "Salary", "EMPLOYMENT", BigDecimal.ONE, "EUR", "MONTHLY", "NET", "2026-01-01",
				null, origin);
		income("uq_finance_income_source_origin_impact", owner, "Rent", "RENTAL", "1", "EUR", "MONTHLY", "NET",
				null, origin);
	}

	@Test
	void expenseConstraints() {
		UUID owner = baseline();
		expense("fk_finance_expense_baseline", insertOwner(), "RENT", null, "1", "EUR", "MONTHLY", null, null);
		expense("ck_finance_expense_category", owner, "TRAVEL", null, "1", "EUR", "MONTHLY", null, null);
		expense("ck_finance_expense_name_not_blank", owner, "RENT", "", "1", "EUR", "MONTHLY", null, null);
		expense("ck_finance_expense_amount", owner, "RENT", null, "-0.01", "EUR", "MONTHLY", null, null);
		expense("ck_finance_expense_currency", owner, "RENT", null, "1", "eur", "MONTHLY", null, null);
		expense("ck_finance_expense_frequency", owner, "RENT", null, "1", "EUR", "DAILY", null, null);
		expense("ck_finance_expense_period", owner, "RENT", null, "1", "EUR", "MONTHLY", "2025-01-01", null);
		expense("fk_finance_expense_origin_impact", owner, "RENT", null, "1", "EUR", "MONTHLY", null,
				UUID.randomUUID());
		UUID origin = impact(owner);
		jdbc.update(EXPENSE, owner, "RENT", null, BigDecimal.ONE, "EUR", "MONTHLY", "2026-01-01", null, origin);
		expense("uq_finance_expense_origin_impact", owner, "GYM", null, "1", "EUR", "MONTHLY", null, origin);
	}

	@Test
	void savingPositionConstraints() {
		UUID owner = baseline();
		saving("fk_finance_saving_position_baseline", insertOwner(), "ETF", null, "BALANCE", "1", null,
				"2026-01-01", null, null, null);
		saving("ck_finance_saving_position_category", owner, "GOLD", null, "BALANCE", "1", null, "2026-01-01", null,
				null, null);
		saving("ck_finance_saving_position_name_not_blank", owner, "ETF", " ", "BALANCE", "1", null, "2026-01-01",
				null, null, null);
		saving("ck_finance_saving_position_kind", owner, "ETF", null, "PLEDGE", "1", null, "2026-01-01", null,
				null, null);
		saving("ck_finance_saving_position_amount", owner, "ETF", null, "BALANCE", "-1", null, "2026-01-01", null,
				null, null);
		saving("ck_finance_saving_position_frequency", owner, "ETF", null, "CONTRIBUTION", "1", "CUSTOM", null,
				"2026-01-01", null, null);
		saving("ck_finance_saving_position_shape", owner, "ETF", null, "BALANCE", "1", "MONTHLY", "2026-01-01",
				null, null, null);
		saving("ck_finance_saving_position_shape", owner, "ETF", null, "CONTRIBUTION", "1", "MONTHLY", null, null,
				null, null);
		saving("ck_finance_saving_position_period", owner, "ETF", null, "CONTRIBUTION", "1", "MONTHLY", null,
				"2026-02-01", "2026-01-01", null);
		assertViolates("ck_finance_saving_position_currency", SAVING, owner, "ETF", null, "BALANCE",
				BigDecimal.ONE, "E1R", null, "2026-01-01", null, null, null);
		saving("fk_finance_saving_position_origin_impact", owner, "ETF", null, "BALANCE", "1", null, "2026-01-01",
				null, null, impact(insertOwner()));
		UUID origin = impact(owner);
		jdbc.update(SAVING, owner, "ETF", null, "BALANCE", BigDecimal.ONE, "EUR", null, "2026-01-01", null, null,
				origin);
		saving("uq_finance_saving_position_origin_impact", owner, "CASH", null, "BALANCE", "1", null, "2026-01-01",
				null, null, origin);
	}

	@Test
	void baselineRestrictsOwnerDeletionAndCascadesToItems() {
		UUID owner = baseline();
		jdbc.update(INCOME, owner, "Salary", "EMPLOYMENT", BigDecimal.ONE, "EUR", "MONTHLY", "NET",
				"2026-01-01", null, null);
		jdbc.update(EXPENSE, owner, "RENT", null, BigDecimal.ONE, "EUR", "MONTHLY", "2026-01-01", null,
				null);
		jdbc.update(SAVING, owner, "ETF", null, "BALANCE", BigDecimal.ONE, "EUR", null, "2026-01-01", null,
				null, null);

		assertOwnerDeletionRestricted("fk_finance_baseline_owner", owner);

		jdbc.update("delete from atlas.finance_baseline where owner_id = ?", owner);
		assertThat(count("select count(*) from atlas.finance_income_source where owner_id = ?", owner)
					+ count("select count(*) from atlas.finance_expense where owner_id = ?", owner)
					+ count("select count(*) from atlas.finance_saving_position where owner_id = ?", owner))
			.isZero();
		deleteOwner(owner);
	}

	@Test
	void goalImpactConstraints() {
		UUID owner = insertOwner();
		impactViolates("fk_finance_goal_impact_owner", UUID.randomUUID(), 2, "Tuition");
		impactViolates("ck_finance_goal_impact_title_not_blank", owner, 2, " ");
		impactViolates("ck_finance_goal_impact_category", owner, 3, "TRAVEL");
		impactViolates("ck_finance_goal_impact_amount", owner, 4, new BigDecimal("-1"));
		impactViolates("ck_finance_goal_impact_currency", owner, 5, "eur");
		impactViolates("ck_finance_goal_impact_confidence", owner, 6, BigDecimal.ONE);
		impactViolates("ck_finance_goal_impact_confidence", owner, 6, new BigDecimal("200"), 7,
				new BigDecimal("300"));
		impactViolates("ck_finance_goal_impact_confidence", owner, 6, new BigDecimal("-1"), 7, BigDecimal.TEN);
		impactViolates("ck_finance_goal_impact_frequency", owner, 8, "DAILY");
		impactViolates("ck_finance_goal_impact_from_normalised", owner, 9, "2026-01-15");
		impactViolates("ck_finance_goal_impact_from_normalised", owner, 10, "QUARTER", 9, "2026-02-01");
		impactViolates("ck_finance_goal_impact_to_precision", owner, 11, "2026-06-01");
		impactViolates("ck_finance_goal_impact_to_precision", owner, 12, "MONTH");
		impactViolates("ck_finance_goal_impact_to_normalised", owner, 11, "2026-06-15", 12, "YEAR");
		impactViolates("ck_finance_goal_impact_period", owner, 11, "2025-12-01", 12, "MONTH");
		impactViolates("ck_finance_goal_impact_state", owner, 13, "DONE");
		impactViolates("ck_finance_goal_impact_realized", owner, 13, "REALIZED");
		impactViolates("ck_finance_goal_impact_realized", owner, 14, "2026-01-01T00:00:00Z");

		impact(owner);
		assertOwnerDeletionRestricted("fk_finance_goal_impact_owner", owner);
		jdbc.update("delete from atlas.finance_goal_impact where owner_id = ?", owner);
		deleteOwner(owner);
	}

	@Test
	void scheduleItemsFollowTheirImpact() {
		UUID owner = insertOwner();
		UUID impact = impact(owner);
		assertViolates("fk_finance_goal_impact_schedule_item_impact", SCHEDULE, UUID.randomUUID(), "2026-01-01",
				BigDecimal.ONE, "EUR");
		assertViolates("fk_finance_goal_impact_schedule_item_impact", SCHEDULE, impact, "2026-01-01",
				BigDecimal.ONE, "USD");
		assertViolates("ck_finance_goal_impact_schedule_item_amount", SCHEDULE, impact, "2026-01-01",
				BigDecimal.ZERO, "EUR");

		jdbc.update(SCHEDULE, impact, "2026-01-01", BigDecimal.ONE, "EUR");
		jdbc.update("update atlas.finance_goal_impact set currency = 'USD' where id = ?", impact);
		assertThat(count("select count(*) from atlas.finance_goal_impact_schedule_item where currency = 'USD' "
				+ "and impact_id = ?", impact)).isOne();

		jdbc.update("delete from atlas.finance_goal_impact where id = ?", impact);
		assertThat(count("select count(*) from atlas.finance_goal_impact_schedule_item where impact_id = ?", impact))
			.isZero();
		deleteOwner(owner);
	}

	@Test
	void deletingAnImpactKeepsTheRealisedBaselineItem() {
		UUID owner = baseline();
		UUID impact = impact(owner);
		jdbc.update(EXPENSE, owner, "RENT", null, BigDecimal.ONE, "EUR", "MONTHLY", "2026-01-01", null, impact);

		jdbc.update("delete from atlas.finance_goal_impact where id = ?", impact);
		assertThat(count("select count(*) from atlas.finance_expense where owner_id = ? and origin_impact_id is null",
				owner))
			.isOne();
		jdbc.update("delete from atlas.finance_baseline where owner_id = ?", owner);
		deleteOwner(owner);
	}

	@Test
	void idempotencyKeyConstraints() {
		UUID owner = insertOwner();
		assertViolates("fk_finance_idempotency_key_owner", IDEMPOTENCY, UUID.randomUUID(), HASH, "IN_PROGRESS",
				null);
		assertViolates("ck_finance_idempotency_key_state", IDEMPOTENCY, owner, HASH, "FAILED", null);
		assertViolates("ck_finance_idempotency_key_completed", IDEMPOTENCY, owner, HASH, "COMPLETED", null);
		assertViolates("ck_finance_idempotency_key_completed", IDEMPOTENCY, owner, HASH, "IN_PROGRESS", 201);
		assertViolates("ck_finance_idempotency_key_hash", IDEMPOTENCY, owner, "XYZ", "IN_PROGRESS", null);

		jdbc.update(IDEMPOTENCY, owner, HASH, "COMPLETED", 201);
		assertOwnerDeletionRestricted("fk_finance_idempotency_key_owner", owner);
		jdbc.update("delete from atlas.finance_idempotency_key where owner_id = ?", owner);
		deleteOwner(owner);
	}

	private static final String SCENARIO = """
			insert into atlas.finance_scenario (id, owner_id, name, created_at, updated_at)
			values (?, ?, ?, now(), now())""";

	private static final String SCENARIO_IMPACT = """
			insert into atlas.finance_scenario_impact (scenario_id, impact_id, owner_id) values (?, ?, ?)""";

	@Test
	void scenarioConstraints() {
		UUID owner = insertOwner();
		assertViolates("fk_finance_scenario_owner", SCENARIO, UUID.randomUUID(), UUID.randomUUID(), "Move");
		assertViolates("ck_finance_scenario_name_not_blank", SCENARIO, UUID.randomUUID(), owner, "  ");
		UUID scenario = UUID.randomUUID();
		jdbc.update(SCENARIO, scenario, owner, "Move");
		assertViolates("ux_finance_scenario_owner_name", SCENARIO, UUID.randomUUID(), owner, "MOVE");
		assertOwnerDeletionRestricted("fk_finance_scenario_owner", owner);

		UUID impact = impact(owner);
		UUID foreignImpact = impact(insertOwner());
		assertViolates("fk_finance_scenario_impact_scenario", SCENARIO_IMPACT, UUID.randomUUID(), impact, owner);
		assertViolates("fk_finance_scenario_impact_impact", SCENARIO_IMPACT, scenario, foreignImpact, owner);
		jdbc.update(SCENARIO_IMPACT, scenario, impact, owner);
		jdbc.update("delete from atlas.finance_goal_impact where id = ?", impact);
		assertThat(count("select count(*) from atlas.finance_scenario_impact where scenario_id = ?", scenario))
			.isZero();
		jdbc.update(SCENARIO_IMPACT, scenario, impact(owner), owner);
		jdbc.update("delete from atlas.finance_scenario where id = ?", scenario);
		assertThat(count("select count(*) from atlas.finance_scenario_impact where scenario_id = ?", scenario))
			.isZero();
		jdbc.update("delete from atlas.finance_goal_impact where owner_id = ?", owner);
		deleteOwner(owner);
	}

	private static final String SNAPSHOT = """
			insert into atlas.finance_projection_snapshot (id, owner_id, label, scenario_id, scenario_name,
			  period_from, months, calculation_version, inputs, result, generated_at)
			values (?, ?, ?, ?, ?, ?::date, ?, ?, '{}'::jsonb, '{}'::jsonb, now())""";

	private void snapshotViolates(String constraint, UUID owner, String label, UUID scenario, String scenarioName,
			String from, int months, String version) {
		assertViolates(constraint, SNAPSHOT, UUID.randomUUID(), owner, label, scenario, scenarioName, from, months,
				version);
	}

	@Test
	void projectionSnapshotConstraints() {
		UUID owner = insertOwner();
		snapshotViolates("fk_finance_projection_snapshot_owner", UUID.randomUUID(), null, null, null, "2027-01-01",
				12, "1");
		snapshotViolates("ck_finance_projection_snapshot_label_not_blank", owner, " ", null, null, "2027-01-01", 12,
				"1");
		snapshotViolates("ck_finance_projection_snapshot_scenario_name", owner, null, UUID.randomUUID(), null,
				"2027-01-01", 12, "1");
		snapshotViolates("ck_finance_projection_snapshot_period_from", owner, null, null, null, "2027-01-02", 12,
				"1");
		snapshotViolates("ck_finance_projection_snapshot_months", owner, null, null, null, "2027-01-01", 0, "1");
		snapshotViolates("ck_finance_projection_snapshot_months", owner, null, null, null, "2027-01-01", 121, "1");
		snapshotViolates("ck_finance_projection_snapshot_calculation_version", owner, null, null, null,
				"2027-01-01", 12, " ");
		UUID foreignScenario = UUID.randomUUID();
		UUID other = insertOwner();
		jdbc.update(SCENARIO, foreignScenario, other, "Move");
		snapshotViolates("fk_finance_projection_snapshot_scenario", owner, null, foreignScenario, "Move",
				"2027-01-01", 12, "1");

		UUID snapshot = UUID.randomUUID();
		jdbc.update(SNAPSHOT, snapshot, owner, "Before", null, null, "2027-01-01", 12, "1");
		assertOwnerDeletionRestricted("fk_finance_projection_snapshot_owner", owner);

		UUID scenario = UUID.randomUUID();
		jdbc.update(SCENARIO, scenario, other, "Degree");
		UUID linked = UUID.randomUUID();
		jdbc.update(SNAPSHOT, linked, other, null, scenario, "Degree", "2027-01-01", 12, "1");
		jdbc.update("delete from atlas.finance_scenario where id = ?", scenario);
		assertThat(count("select count(*) from atlas.finance_projection_snapshot where id = ? and owner_id = ?"
				+ " and scenario_id is null and scenario_name = 'Degree'", linked, other)).isEqualTo(1);

		jdbc.update("delete from atlas.finance_projection_snapshot where owner_id in (?, ?)", owner, other);
		jdbc.update("delete from atlas.finance_scenario where owner_id = ?", other);
		deleteOwner(owner);
		deleteOwner(other);
	}

}
