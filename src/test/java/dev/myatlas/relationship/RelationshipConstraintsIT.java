package dev.myatlas.relationship;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractConstraintsIT;
import dev.myatlas.NotViolable;

/**
 * Negative tests for every check and foreign-key constraint of the relationship tables (V100–V101), plus the owner
 * {@code RESTRICT} and requirement {@code CASCADE} behaviour (PLAN-DATABASE §10).
 */
@NotViolable(value = "uq_relationship_living_plan_owner_id_id",
		reason = "superset of the primary key; exists as the target of composite FKs")
class RelationshipConstraintsIT extends AbstractConstraintsIT {

	private static final String PLAN = """
			insert into atlas.relationship_living_plan (id, owner_id, title, current_arrangement, target_arrangement,
			  status, created_at, updated_at) values (?, ?, ?, ?, ?, ?, now(), now())""";

	private static final String REQUIREMENT = """
			insert into atlas.relationship_plan_requirement (plan_id, position, owner_id, text, category)
			values (?, ?, ?, ?, ?)""";

	private UUID owner;

	@BeforeEach
	void fixture() {
		owner = insertOwner();
	}

	// V100 living plans

	@Test
	void planNeedsAnExistingOwner() {
		assertViolates("fk_relationship_living_plan_owner", PLAN, UUID.randomUUID(), UUID.randomUUID(), "Move",
				"LIVING_ALONE", "WITH_PARTNER", "PLANNED");
	}

	@Test
	void planTitleArrangementsAndStatusAreValid() {
		assertViolates("ck_relationship_living_plan_title_not_blank", PLAN, UUID.randomUUID(), owner, " ",
				"LIVING_ALONE", "WITH_PARTNER", "PLANNED");
		assertViolates("ck_relationship_living_plan_current_arrangement", PLAN, UUID.randomUUID(), owner, "Move",
				"NOMAD", "WITH_PARTNER", "PLANNED");
		assertViolates("ck_relationship_living_plan_target_arrangement", PLAN, UUID.randomUUID(), owner, "Move",
				"LIVING_ALONE", "NOMAD", "PLANNED");
		assertViolates("ck_relationship_living_plan_status", PLAN, UUID.randomUUID(), owner, "Move", "LIVING_ALONE",
				"WITH_PARTNER", "PAUSED");
	}

	@Test
	void planChangesTheArrangementUnlessItIsOther() {
		assertViolates("ck_relationship_living_plan_arrangement_change", PLAN, UUID.randomUUID(), owner, "Move",
				"SHARED_FLAT", "SHARED_FLAT", "PLANNED");
		jdbc.update(PLAN, UUID.randomUUID(), owner, "Move", "OTHER", "OTHER", "PLANNED");
		jdbc.update(PLAN, UUID.randomUUID(), owner, "Move", "OTHER", "WITH_FAMILY", "PLANNED");
	}

	@Test
	void planTargetDateHasAPrecisionAndIsNormalised() {
		String sql = """
				insert into atlas.relationship_living_plan (id, owner_id, title, current_arrangement,
				  target_arrangement, status, target_date, target_date_precision, created_at, updated_at)
				values (gen_random_uuid(), ?, 'Move', 'LIVING_ALONE', 'WITH_PARTNER', 'PLANNED', ?::date, ?, now(),
				  now())""";
		assertViolates("ck_relationship_living_plan_target_precision", sql, owner, "2027-07-01", null);
		assertViolates("ck_relationship_living_plan_target_precision", sql, owner, null, "DAY");
		assertViolates("ck_relationship_living_plan_target_normalised", sql, owner, "2027-07-02", "MONTH");
		assertViolates("ck_relationship_living_plan_target_normalised", sql, owner, "2027-02-01", "QUARTER");
		assertViolates("ck_relationship_living_plan_target_normalised", sql, owner, "2027-02-01", "YEAR");
		assertViolates("ck_relationship_living_plan_target_normalised", sql, owner, "2027-02-01", "SOON");
		jdbc.update(sql, owner, "2027-04-01", "QUARTER");
	}

	@Test
	void planNodeNeedsItsGoal() {
		assertViolates("ck_relationship_living_plan_node_needs_goal", """
				insert into atlas.relationship_living_plan (id, owner_id, title, current_arrangement,
				  target_arrangement, status, node_id, created_at, updated_at)
				values (gen_random_uuid(), ?, 'Move', 'LIVING_ALONE', 'WITH_PARTNER', 'PLANNED', ?, now(), now())""",
				owner, UUID.randomUUID());
	}

	// V101 requirements

	@Test
	void requirementBelongsToAPlanOfTheSameOwner() {
		UUID plan = insertPlan(owner);
		UUID other = insertOwner();
		assertViolates("fk_relationship_plan_requirement_plan", REQUIREMENT, UUID.randomUUID(), 0, owner, "Flat",
				"HOUSING");
		assertViolates("fk_relationship_plan_requirement_plan", REQUIREMENT, plan, 0, other, "Flat", "HOUSING");
		jdbc.update(REQUIREMENT, plan, 0, owner, "Flat", "HOUSING");
	}

	@Test
	void requirementTextCategoryAndPositionAreValid() {
		UUID plan = insertPlan(owner);
		assertViolates("ck_relationship_plan_requirement_text_not_blank", REQUIREMENT, plan, 0, owner, " ",
				"HOUSING");
		assertViolates("ck_relationship_plan_requirement_category", REQUIREMENT, plan, 0, owner, "Flat", "LEGAL");
		assertViolates("ck_relationship_plan_requirement_position", REQUIREMENT, plan, -1, owner, "Flat",
				"HOUSING");
		assertViolates("ck_relationship_plan_requirement_position", REQUIREMENT, plan, 50, owner, "Flat",
				"HOUSING");
		jdbc.update(REQUIREMENT, plan, 49, owner, "Flat", "HOUSING");
	}

	@Test
	void plansRestrictOwnerDeletionAndCascadeToRequirements() {
		UUID plan = insertPlan(owner);
		jdbc.update(REQUIREMENT, plan, 0, owner, "Flat", "HOUSING");
		jdbc.update(REQUIREMENT, plan, 1, owner, "Deposit", "FINANCIAL");
		assertThat(count("select count(*) from atlas.relationship_plan_requirement where plan_id = ? and not met",
				plan)).isEqualTo(2);
		assertOwnerDeletionRestricted("fk_relationship_living_plan_owner", owner);
		jdbc.update("delete from atlas.relationship_living_plan where id = ?", plan);
		assertThat(count("select count(*) from atlas.relationship_plan_requirement where plan_id = ?", plan))
			.isZero();
		deleteOwner(owner);
	}

	private UUID insertPlan(UUID ownerId) {
		UUID id = UUID.randomUUID();
		jdbc.update(PLAN, id, ownerId, "Move in together", "LIVING_ALONE", "WITH_PARTNER", "PLANNED");
		return id;
	}

}
