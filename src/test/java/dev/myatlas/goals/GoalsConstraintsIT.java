package dev.myatlas.goals;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import dev.myatlas.AbstractConstraintsIT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Negative tests for every check, unique, unique-index and foreign-key constraint of the goals tables (V6–V11), the
 * cases of PLAN-DATABASE §6.4 first, plus the owner {@code RESTRICT} and aggregate {@code CASCADE} behaviour
 * (PLAN-DATABASE §10).
 */
class GoalsConstraintsIT extends AbstractConstraintsIT {

	private static final String HASH = "a".repeat(64);

	private UUID owner;

	private UUID goal;

	private UUID node;

	@BeforeEach
	void fixture() {
		owner = insertOwner();
		goal = insertGoal(owner);
		node = insertNode(goal, null);
	}

	// PLAN-DATABASE §6.4 cases

	@Test
	void monthDateOnTheFifteenthIsRejected() {
		assertGoalViolates("ck_goal_target_date_normalised", "target_date, target_date_precision",
				"date '2027-05-15', 'MONTH'");
		assertNodeViolates("ck_goal_node_due_date_normalised", "due_date, due_date_precision",
				"date '2027-05-15', 'MONTH'");
	}

	@Test
	void secondPrimaryAreaIsRejected() {
		jdbc.update("insert into atlas.goal_ikigai_area (goal_id, area_key, role) values (?, 'HEALTH', 'PRIMARY')",
				goal);
		assertViolates("ux_goal_ikigai_area_primary",
				"insert into atlas.goal_ikigai_area (goal_id, area_key, role) values (?, 'CAREER', 'PRIMARY')", goal);
	}

	@Test
	void parentInAnotherGoalIsRejected() {
		UUID otherGoalNode = insertNode(insertGoal(owner), null);
		assertNodeViolates("fk_goal_node_parent", "parent_id", "'" + otherGoalNode + "'");
	}

	@Test
	void dependencyOnANodeOfAnotherGoalIsRejected() {
		UUID otherGoalNode = insertNode(insertGoal(owner), null);
		assertViolates("fk_goal_node_dependency_prerequisite", dependency(), goal, otherGoalNode, node);
		assertViolates("fk_goal_node_dependency_dependent", dependency(), goal, node, otherGoalNode);
	}

	@Test
	void linkToAnotherOwnersGoalIsRejected() {
		UUID foreignGoal = insertGoal(insertOwner());
		assertViolates("fk_goal_link_target", link(), owner, goal, foreignGoal, "SUPPORTS", null, null);
	}

	@Test
	void completedNodeWithoutCompletedAtIsRejected() {
		assertNodeViolates("ck_goal_node_completed", "status", "'COMPLETED'");
	}

	@Test
	void manualPercentOnADerivedNodeIsRejected() {
		assertNodeViolates("ck_goal_node_manual_progress", "progress_policy, manual_progress_percent", "'DERIVED', 40");
	}

	@Test
	void earnedRewardWithoutEarnedAtIsRejected() {
		assertViolates("ck_goal_reward_timestamps", reward("status"), goal, null, "EARNED");
	}

	@Test
	void ownerWithGoalsCannotBeDeletedUntilAllGoalsDataIsErased() {
		UUID second = insertGoal(owner);
		jdbc.update(link(), owner, goal, second, "SUPPORTS", null, null);
		jdbc.update(idempotencyKey(), owner, UUID.randomUUID(), HASH, "COMPLETED", 201);

		assertOwnerDeletionRestricted("fk_goal_owner", owner);

		jdbc.update("delete from atlas.goal where owner_id = ?", owner);
		assertOwnerDeletionRestricted("fk_goal_idempotency_key_owner", owner);

		jdbc.update("delete from atlas.goal_idempotency_key where owner_id = ?", owner);
		deleteOwner(owner);
	}

	// goal

	@Test
	void goalTitleMustNotBeBlank() {
		assertViolates("ck_goal_title_not_blank", """
				insert into atlas.goal (id, owner_id, title, created_at, updated_at)
				values (uuidv7(), ?, '   ', now(), now())""", owner);
	}

	@Test
	void goalOutcomeIsAtMost2000Characters() {
		assertGoalViolates("ck_goal_outcome_length", "outcome", "repeat('x', 2001)");
	}

	@Test
	void goalDescriptionIsAtMost2000Characters() {
		assertGoalViolates("ck_goal_description_length", "description", "repeat('x', 2001)");
	}

	@Test
	void goalStatusIsKnown() {
		assertGoalViolates("ck_goal_status", "status", "'DONE'");
	}

	@Test
	void statusBeforeArchiveIsNotArchived() {
		assertGoalViolates("ck_goal_status_before_archive", "status, status_before_archive, archived_at",
				"'ARCHIVED', 'ARCHIVED', now()");
	}

	@Test
	void archivedGoalHasArchivedAt() {
		assertGoalViolates("ck_goal_archived", "status, status_before_archive", "'ARCHIVED', 'ACTIVE'");
	}

	@Test
	void archivedGoalRemembersItsPreviousStatus() {
		assertGoalViolates("ck_goal_archived_previous_status", "status, archived_at", "'ARCHIVED', now()");
	}

	@Test
	void completedGoalHasCompletedAt() {
		assertGoalViolates("ck_goal_completed", "status", "'COMPLETED'");
	}

	@Test
	void goalPriorityIsKnown() {
		assertGoalViolates("ck_goal_priority", "priority", "'URGENT'");
	}

	@Test
	void goalWeeklyEffortFitsIntoAWeek() {
		assertGoalViolates("ck_goal_effort", "expected_weekly_effort_minutes", "10081");
		assertGoalViolates("ck_goal_effort", "expected_weekly_effort_minutes", "-1");
	}

	@Test
	void goalProgressPolicyIsKnown() {
		assertGoalViolates("ck_goal_progress_policy", "progress_policy", "'AUTO'");
	}

	@Test
	void goalManualPercentNeedsManualPolicyAndRange() {
		assertGoalViolates("ck_goal_manual_progress", "manual_progress_percent", "50");
		assertGoalViolates("ck_goal_manual_progress", "progress_policy, manual_progress_percent", "'MANUAL', 100.1");
	}

	@Test
	void goalStartDateAndPrecisionAreSetTogether() {
		assertGoalViolates("ck_goal_start_date_precision", "start_date", "date '2027-01-01'");
	}

	@Test
	void goalStartDateIsNormalisedToItsPrecision() {
		assertGoalViolates("ck_goal_start_date_normalised", "start_date, start_date_precision",
				"date '2027-02-01', 'QUARTER'");
	}

	@Test
	void goalTargetDateAndPrecisionAreSetTogether() {
		assertGoalViolates("ck_goal_target_date_precision", "target_date_precision", "'DAY'");
	}

	@Test
	void goalTargetDateIsNormalisedToItsPrecision() {
		assertGoalViolates("ck_goal_target_date_normalised", "target_date, target_date_precision",
				"date '2027-04-01', 'YEAR'");
	}

	@Test
	void goalStartsBeforeItsTarget() {
		assertGoalViolates("ck_goal_date_order", "start_date, start_date_precision, target_date, target_date_precision",
				"date '2027-06-02', 'DAY', date '2027-06-01', 'DAY'");
	}

	@Test
	void goalNeedsAnExistingOwner() {
		assertViolates("fk_goal_owner", """
				insert into atlas.goal (id, owner_id, title, created_at, updated_at)
				values (uuidv7(), ?, 'Run a marathon', now(), now())""", UUID.randomUUID());
	}

	@Test
	void duplicateIdsAreRejectedByThePrimaryKeys() {
		// The (owner_id, id) and (goal_id, id) uniques only exist as composite FK targets: the primary key fires first.
		assertViolates("pk_goal", """
				insert into atlas.goal (id, owner_id, title, created_at, updated_at)
				values (?, ?, 'Run a marathon', now(), now())""", goal, owner);
		assertViolates("pk_goal_node", """
				insert into atlas.goal_node (id, goal_id, node_type, title, sort_order, created_at, updated_at)
				values (?, ?, 'TASK', 'Buy shoes', 1, now(), now())""", node, goal);
	}

	// goal_ikigai_area

	@Test
	void goalAreaKeyIsCanonical() {
		assertViolates("ck_goal_ikigai_area_key", area(), goal, "MONEY", "SECONDARY", null);
	}

	@Test
	void goalAreaRoleIsKnown() {
		assertViolates("ck_goal_ikigai_area_role", area(), goal, "HEALTH", "TERTIARY", null);
	}

	@Test
	void goalAreaWeightIsAFraction() {
		assertViolates("ck_goal_ikigai_area_weight", area(), goal, "HEALTH", "SECONDARY", 0);
		assertViolates("ck_goal_ikigai_area_weight", area(), goal, "HEALTH", "SECONDARY", 1.001);
	}

	@Test
	void goalAreaNeedsAnExistingGoal() {
		assertViolates("fk_goal_ikigai_area_goal", area(), UUID.randomUUID(), "HEALTH", "PRIMARY", null);
	}

	// goal_node

	@Test
	void nodeIsNotItsOwnParent() {
		UUID id = UUID.randomUUID();
		assertViolates("ck_goal_node_not_own_parent", """
				insert into atlas.goal_node (id, goal_id, parent_id, node_type, title, sort_order, created_at,
				  updated_at)
				values (?, ?, ?, 'TASK', 'Buy shoes', 1, now(), now())""", id, goal, id);
	}

	@Test
	void nodeTitleMustNotBeBlank() {
		assertViolates("ck_goal_node_title_not_blank", """
				insert into atlas.goal_node (id, goal_id, node_type, title, sort_order, created_at, updated_at)
				values (uuidv7(), ?, 'TASK', ' ', 1, now(), now())""", goal);
	}

	@Test
	void nodeOutcomeIsAtMost2000Characters() {
		assertNodeViolates("ck_goal_node_outcome_length", "outcome", "repeat('x', 2001)");
	}

	@Test
	void nodeDescriptionIsAtMost2000Characters() {
		assertNodeViolates("ck_goal_node_description_length", "description", "repeat('x', 2001)");
	}

	@Test
	void nodeTypeIsKnown() {
		assertViolates("ck_goal_node_type", """
				insert into atlas.goal_node (id, goal_id, node_type, title, sort_order, created_at, updated_at)
				values (uuidv7(), ?, 'GOAL', 'Buy shoes', 1, now(), now())""", goal);
	}

	@Test
	void nodeStatusIsKnown() {
		assertNodeViolates("ck_goal_node_status", "status", "'DONE'");
	}

	@Test
	void unfinishedNodeHasNoCompletedAt() {
		assertNodeViolates("ck_goal_node_completed", "status, completed_at", "'IN_PROGRESS', now()");
	}

	@Test
	void nodeWeightIsPositive() {
		assertNodeViolates("ck_goal_node_weight", "progress_weight", "0");
	}

	@Test
	void nodeProgressPolicyIsKnown() {
		assertNodeViolates("ck_goal_node_progress_policy", "progress_policy", "'AUTO'");
	}

	@Test
	void nodeManualPercentIsAPercentage() {
		assertNodeViolates("ck_goal_node_manual_progress", "progress_policy, manual_progress_percent", "'MANUAL', -1");
	}

	@Test
	void nodeEffortIsNotNegative() {
		assertNodeViolates("ck_goal_node_effort", "effort_estimate_minutes", "-1");
	}

	@Test
	void nodeUnlockConditionIsKnown() {
		assertNodeViolates("ck_goal_node_unlock_condition", "unlock_condition", "'XOR'");
	}

	@Test
	void nodeStartDateAndPrecisionAreSetTogether() {
		assertNodeViolates("ck_goal_node_start_precision", "start_date_precision", "'DAY'");
	}

	@Test
	void nodeStartDateIsNormalisedToItsPrecision() {
		assertNodeViolates("ck_goal_node_start_date_normalised", "start_date, start_date_precision",
				"date '2027-01-02', 'YEAR'");
	}

	@Test
	void nodeDueDateAndPrecisionAreSetTogether() {
		assertNodeViolates("ck_goal_node_due_precision", "due_date", "date '2027-01-01'");
	}

	@Test
	void nodeDueDateIsNormalisedToItsPrecision() {
		assertNodeViolates("ck_goal_node_due_date_normalised", "due_date, due_date_precision",
				"date '2027-02-01', 'QUARTER'");
	}

	@Test
	void nodeStartsBeforeItIsDue() {
		assertNodeViolates("ck_goal_node_date_order", "start_date, start_date_precision, due_date, due_date_precision",
				"date '2027-07-01', 'MONTH', date '2027-06-01', 'MONTH'");
	}

	@Test
	void nodeNeedsAnExistingGoal() {
		assertViolates("fk_goal_node_goal", """
				insert into atlas.goal_node (id, goal_id, node_type, title, sort_order, created_at, updated_at)
				values (uuidv7(), ?, 'TASK', 'Buy shoes', 1, now(), now())""", UUID.randomUUID());
	}

	@Test
	void nodeParentMustExist() {
		assertNodeViolates("fk_goal_node_parent", "parent_id", "'" + UUID.randomUUID() + "'");
	}

	// goal_node_dependency

	@Test
	void nodeDoesNotDependOnItself() {
		assertViolates("ck_goal_node_dependency_not_self", dependency(), goal, node, node);
	}

	@Test
	void dependencyPairIsUnique() {
		UUID dependent = insertNode(goal, null);
		jdbc.update(dependency(), goal, node, dependent);
		assertViolates("uq_goal_node_dependency_pair", dependency(), goal, node, dependent);
	}

	@Test
	void dependencyNodesMustExist() {
		assertViolates("fk_goal_node_dependency_prerequisite", dependency(), goal, UUID.randomUUID(), node);
		assertViolates("fk_goal_node_dependency_dependent", dependency(), goal, node, UUID.randomUUID());
	}

	// goal_lock_override

	@Test
	void lockOverrideNeedsAReason() {
		assertViolates("ck_goal_lock_override_reason", lockOverride("now()", "null"), goal, node, "   ");
		assertViolates("ck_goal_lock_override_reason", lockOverride("now()", "null"), goal, node, "x".repeat(1001));
	}

	@Test
	void lockOverrideIsNotRevokedBeforeItWasCreated() {
		assertViolates("ck_goal_lock_override_revoked", lockOverride("now()", "now() - interval '1 hour'"), goal,
				node, "Doctor said ok");
	}

	@Test
	void lockOverrideNodeMustBelongToTheGoal() {
		UUID otherGoalNode = insertNode(insertGoal(owner), null);
		assertViolates("fk_goal_lock_override_node", lockOverride("now()", "null"), goal, otherGoalNode,
				"Doctor said ok");
	}

	@Test
	void atMostOneActiveLockOverridePerNode() {
		jdbc.update(lockOverride("now() - interval '2 hours'", "now() - interval '1 hour'"), goal, node, "Revoked");
		jdbc.update(lockOverride("now()", "null"), goal, node, "Doctor said ok");
		assertViolates("ux_goal_lock_override_active", lockOverride("now()", "null"), goal, node, "Again");
	}

	// goal_reward

	@Test
	void rewardDescriptionMustNotBeBlank() {
		assertViolates("ck_goal_reward_description_not_blank", """
				insert into atlas.goal_reward (id, goal_id, description, created_at, updated_at)
				values (uuidv7(), ?, '  ', now(), now())""", goal);
	}

	@Test
	void rewardStatusIsKnown() {
		// An unknown status also fails ck_goal_reward_timestamps; PostgreSQL checks constraints in name order.
		assertViolates("ck_goal_reward_status", reward("status"), goal, null, "LOST");
	}

	@Test
	void redeemedRewardNeedsBothTimestamps() {
		assertViolates("ck_goal_reward_timestamps", reward("status, redeemed_at", "?, now()"), goal, null,
				"REDEEMED");
		assertViolates("ck_goal_reward_timestamps", reward("earned_at", "now()"), goal, null);
	}

	@Test
	void rewardNeedsAnExistingGoal() {
		assertViolates("fk_goal_reward_goal", reward("status"), UUID.randomUUID(), null, "PLANNED");
	}

	@Test
	void rewardNodeMustBelongToTheGoal() {
		UUID otherGoalNode = insertNode(insertGoal(owner), null);
		assertViolates("fk_goal_reward_node", reward("status"), goal, otherGoalNode, "PLANNED");
	}

	@Test
	void atMostOneGoalLevelReward() {
		jdbc.update(reward("status"), goal, null, "PLANNED");
		assertViolates("ux_goal_reward_goal_level", reward("status"), goal, null, "PLANNED");
	}

	@Test
	void atMostOneRewardPerNode() {
		jdbc.update(reward("status"), goal, node, "PLANNED");
		assertViolates("ux_goal_reward_node", reward("status"), goal, node, "PLANNED");
	}

	// goal_note

	@Test
	void noteBodyIsNotBlankAndAtMost20000Characters() {
		assertViolates("ck_goal_note_body", note(), goal, null, "   ", "PLAIN");
		assertViolates("ck_goal_note_body", note(), goal, null, "x".repeat(20_001), "PLAIN");
	}

	@Test
	void noteFormatIsKnown() {
		assertViolates("ck_goal_note_format", note(), goal, null, "Felt good", "HTML");
	}

	@Test
	void noteNeedsAnExistingGoal() {
		assertViolates("fk_goal_note_goal", note(), UUID.randomUUID(), null, "Felt good", "PLAIN");
	}

	@Test
	void noteNodeMustBelongToTheGoal() {
		UUID otherGoalNode = insertNode(insertGoal(owner), null);
		assertViolates("fk_goal_note_node", note(), goal, otherGoalNode, "Felt good", "PLAIN");
	}

	// goal_link

	@Test
	void goalDoesNotLinkToItself() {
		assertViolates("ck_goal_link_not_self", link(), owner, goal, goal, "SUPPORTS", null, null);
	}

	@Test
	void linkTypeIsKnown() {
		assertViolates("ck_goal_link_type", link(), owner, goal, insertGoal(owner), "BLOCKS", null, null);
	}

	@Test
	void linkPeriodIsOrdered() {
		assertViolates("ck_goal_link_period", link(), owner, goal, insertGoal(owner), "AFFECTS",
				java.sql.Date.valueOf("2027-02-01"), java.sql.Date.valueOf("2027-01-31"));
	}

	@Test
	void linkIsUniquePerSourceTargetAndType() {
		UUID target = insertGoal(owner);
		jdbc.update(link(), owner, goal, target, "SUPPORTS", null, null);
		jdbc.update(link(), owner, goal, target, "AFFECTS", null, null);
		assertViolates("uq_goal_link_source_target_type", link(), owner, goal, target, "SUPPORTS", null, null);
	}

	@Test
	void linkSourceMustBelongToTheOwner() {
		UUID foreignGoal = insertGoal(insertOwner());
		assertViolates("fk_goal_link_source", link(), owner, foreignGoal, goal, "SUPPORTS", null, null);
	}

	@Test
	void linkNeedsAnExistingOwner() {
		// Without an owner its goals cannot exist either; the owner FK is checked first (creation order).
		assertViolates("fk_goal_link_owner", link(), UUID.randomUUID(), goal, insertGoal(owner), "SUPPORTS", null,
				null);
	}

	// goal_change_log

	@Test
	void changeTypeIsUpperSnakeCase() {
		assertViolates("ck_goal_change_log_type", changeLog(), goal, "status-changed");
	}

	@Test
	void changeLogNeedsAnExistingGoal() {
		assertViolates("fk_goal_change_log_goal", changeLog(), UUID.randomUUID(), "STATUS_CHANGED");
	}

	// goal_idempotency_key

	@Test
	void idempotencyKeyStateIsKnown() {
		assertViolates("ck_goal_idempotency_key_state", idempotencyKey(), owner, UUID.randomUUID(), HASH, "DONE",
				null);
	}

	@Test
	void completedIdempotencyKeyHasAResponseStatus() {
		assertViolates("ck_goal_idempotency_key_completed", idempotencyKey(), owner, UUID.randomUUID(), HASH,
				"COMPLETED", null);
		assertViolates("ck_goal_idempotency_key_completed", idempotencyKey(), owner, UUID.randomUUID(), HASH,
				"IN_PROGRESS", 201);
	}

	@Test
	void idempotencyKeyHashIsLowercaseSha256Hex() {
		assertViolates("ck_goal_idempotency_key_hash", idempotencyKey(), owner, UUID.randomUUID(), HASH.toUpperCase(),
				"IN_PROGRESS", null);
	}

	@Test
	void idempotencyKeyNeedsAnExistingOwner() {
		assertViolates("fk_goal_idempotency_key_owner", idempotencyKey(), UUID.randomUUID(), UUID.randomUUID(), HASH,
				"IN_PROGRESS", null);
	}

	// cascades inside the aggregate

	@Test
	void deletingANodeDeletesItsSubtreeAndDependentRows() {
		UUID child = insertNode(goal, node);
		UUID grandchild = insertNode(goal, child);
		UUID sibling = insertNode(goal, null);
		jdbc.update(dependency(), goal, sibling, grandchild);
		jdbc.update(lockOverride("now()", "null"), goal, grandchild, "Doctor said ok");
		jdbc.update(reward("status"), goal, grandchild, "PLANNED");
		jdbc.update(note(), goal, grandchild, "Felt good", "PLAIN");

		jdbc.update("delete from atlas.goal_node where id = ?", node);

		assertThat(count("select count(*) from atlas.goal_node where goal_id = ?", goal)).isOne();
		assertThat(count("select count(*) from atlas.goal_node_dependency where goal_id = ?", goal)).isZero();
		assertThat(count("select count(*) from atlas.goal_lock_override where goal_id = ?", goal)).isZero();
		assertThat(count("select count(*) from atlas.goal_reward where goal_id = ?", goal)).isZero();
		assertThat(count("select count(*) from atlas.goal_note where goal_id = ?", goal)).isZero();
	}

	@Test
	void deletingAGoalDeletesTheWholeAggregate() {
		UUID other = insertGoal(owner);
		UUID child = insertNode(goal, node);
		jdbc.update(area(), goal, "HEALTH", "PRIMARY", null);
		jdbc.update(dependency(), goal, node, insertNode(goal, null));
		jdbc.update(lockOverride("now()", "null"), goal, child, "Doctor said ok");
		jdbc.update(reward("status"), goal, null, "PLANNED");
		jdbc.update(note(), goal, child, "Felt good", "PLAIN");
		jdbc.update(link(), owner, other, goal, "SUPPORTS", null, null);
		jdbc.update(changeLog(), goal, "GOAL_CREATED");

		jdbc.update("delete from atlas.goal where id = ?", goal);

		for (String table : new String[] { "goal_ikigai_area", "goal_node", "goal_node_dependency",
				"goal_lock_override", "goal_reward", "goal_note", "goal_change_log" }) {
			assertThat(count("select count(*) from atlas." + table + " where goal_id = ?", goal)).as(table).isZero();
		}
		assertThat(count("select count(*) from atlas.goal_link where owner_id = ?", owner)).isZero();
		assertThat(count("select count(*) from atlas.goal where id = ?", other)).isOne();
	}

	private UUID insertGoal(UUID owner) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				insert into atlas.goal (id, owner_id, title, created_at, updated_at)
				values (?, ?, 'Run a marathon', now(), now())""", id, owner);
		return id;
	}

	private UUID insertNode(UUID goal, UUID parent) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				insert into atlas.goal_node (id, goal_id, parent_id, node_type, title, sort_order, created_at,
				  updated_at)
				values (?, ?, ?, 'TASK', 'Buy shoes', 1, now(), now())""", id, goal, parent);
		return id;
	}

	/** Inserts a valid goal of the fixture owner extended by the given columns and SQL values. */
	private void assertGoalViolates(String constraint, String columns, String values) {
		assertViolates(constraint, """
				insert into atlas.goal (id, owner_id, title, created_at, updated_at, %s)
				values (uuidv7(), ?, 'Run a marathon', now(), now(), %s)""".formatted(columns, values), owner);
	}

	/** Inserts a valid node of the fixture goal extended by the given columns and SQL values. */
	private void assertNodeViolates(String constraint, String columns, String values) {
		assertViolates(constraint, """
				insert into atlas.goal_node (id, goal_id, node_type, title, sort_order, created_at, updated_at, %s)
				values (uuidv7(), ?, 'TASK', 'Buy shoes', 1, now(), now(), %s)""".formatted(columns, values), goal);
	}

	/** Parameters: goal, area key, role, weight. */
	private static String area() {
		return "insert into atlas.goal_ikigai_area (goal_id, area_key, role, weight) values (?, ?, ?, ?)";
	}

	/** Parameters: goal, prerequisite, dependent. */
	private static String dependency() {
		return """
				insert into atlas.goal_node_dependency (id, goal_id, prerequisite_node_id, dependent_node_id, created_at)
				values (uuidv7(), ?, ?, ?, now())""";
	}

	/** Parameters: goal, node, reason. */
	private static String lockOverride(String createdAt, String revokedAt) {
		return """
				insert into atlas.goal_lock_override (id, goal_id, node_id, reason, created_at, revoked_at)
				values (uuidv7(), ?, ?, ?, %s, %s)""".formatted(createdAt, revokedAt);
	}

	/** Parameters: goal, node, then one per extra column. */
	private static String reward(String columns) {
		return reward(columns, "?");
	}

	private static String reward(String columns, String values) {
		return """
				insert into atlas.goal_reward (id, goal_id, node_id, description, created_at, updated_at, %s)
				values (uuidv7(), ?, ?, 'New running shoes', now(), now(), %s)""".formatted(columns, values);
	}

	/** Parameters: goal, node, body, format. */
	private static String note() {
		return """
				insert into atlas.goal_note (id, goal_id, node_id, body, format, created_at, updated_at)
				values (uuidv7(), ?, ?, ?, ?, now(), now())""";
	}

	/** Parameters: owner, source, target, type, effective from, effective to. */
	private static String link() {
		return """
				insert into atlas.goal_link (id, owner_id, source_goal_id, target_goal_id, link_type, effective_from,
				  effective_to, created_at, updated_at)
				values (uuidv7(), ?, ?, ?, ?, ?, ?, now(), now())""";
	}

	/** Parameters: goal, change type. */
	private static String changeLog() {
		return """
				insert into atlas.goal_change_log (id, goal_id, change_type, occurred_at)
				values (uuidv7(), ?, ?, now())""";
	}

	/** Parameters: owner, key, request hash, state, response status. */
	private static String idempotencyKey() {
		return """
				insert into atlas.goal_idempotency_key (owner_id, endpoint, idempotency_key, request_hash, state,
				  response_status, created_at, expires_at)
				values (?, 'POST /api/v1/goals', ?, ?, ?, ?, now(), now() + interval '24 hours')""";
	}

}
