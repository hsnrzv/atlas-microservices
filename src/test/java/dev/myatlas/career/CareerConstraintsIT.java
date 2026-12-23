package dev.myatlas.career;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractConstraintsIT;
import dev.myatlas.NotViolable;

/**
 * Negative tests for every check, unique and foreign-key constraint of the career tables (V20–V22), plus the owner
 * {@code RESTRICT} and aggregate {@code CASCADE} behaviour (PLAN-DATABASE §10).
 */
@NotViolable(value = "uq_career_skill_owner_id_id",
		reason = "superset of the primary key; exists as the target of composite FKs")
@NotViolable(value = "uq_career_learning_item_owner_id_id",
		reason = "superset of the primary key; exists as the target of composite FKs")
class CareerConstraintsIT extends AbstractConstraintsIT {

	private static final String PROFILE = """
			insert into atlas.career_profile (owner_id, current_role_title, target_role_title, notes, created_at,
			  updated_at) values (?, ?, ?, ?, now(), now())""";

	private static final String SKILL = """
			insert into atlas.career_skill (id, owner_id, name, category, target_level, goal_id, node_id, notes,
			  created_at, updated_at) values (?, ?, ?, ?, ?, ?, ?, ?, now(), now())""";

	private static final String ASSESSMENT = """
			insert into atlas.career_skill_assessment (id, skill_id, level, assessed_on, notes, created_at)
			values (gen_random_uuid(), ?, ?, date '2026-03-01', ?, now())""";

	private static final String ITEM = """
			insert into atlas.career_learning_item (id, owner_id, kind, title, url, status, completed_on, created_at,
			  updated_at) values (gen_random_uuid(), ?, ?, ?, ?, ?, ?::date, now(), now())""";

	private static final String ITEM_SKILL = """
			insert into atlas.career_learning_item_skill (item_id, skill_id, owner_id) values (?, ?, ?)""";

	private UUID owner;

	@BeforeEach
	void fixture() {
		owner = insertOwner();
	}

	// V20 profile

	@Test
	void profileNeedsAnExistingOwner() {
		assertViolates("fk_career_profile_owner", PROFILE, UUID.randomUUID(), null, null, null);
	}

	@Test
	void profileTextsAreNotBlankAndLimited() {
		assertViolates("ck_career_profile_current_role_not_blank", PROFILE, owner, " ", null, null);
		assertViolates("ck_career_profile_target_role_not_blank", PROFILE, owner, null, "", null);
		assertViolates("ck_career_profile_notes_length", PROFILE, owner, null, null, "x".repeat(2001));
	}

	@Test
	void profileRestrictsOwnerDeletion() {
		jdbc.update(PROFILE, owner, "Developer", "Architect", null);
		assertOwnerDeletionRestricted("fk_career_profile_owner", owner);
	}

	// V21 skills

	@Test
	void skillNeedsAnExistingOwner() {
		assertViolates("fk_career_skill_owner", SKILL, UUID.randomUUID(), UUID.randomUUID(), "Java", null, null, null,
				null, null);
	}

	@Test
	void skillTextsAreNotBlankAndLimited() {
		assertViolates("ck_career_skill_name_not_blank", SKILL, UUID.randomUUID(), owner, " ", null, null, null, null,
				null);
		assertViolates("ck_career_skill_category_not_blank", SKILL, UUID.randomUUID(), owner, "Java", "", null, null,
				null, null);
		assertViolates("ck_career_skill_notes_length", SKILL, UUID.randomUUID(), owner, "Java", null, null, null,
				null, "x".repeat(2001));
	}

	@Test
	void skillTargetLevelIsOneToFive() {
		assertViolates("ck_career_skill_target_level", SKILL, UUID.randomUUID(), owner, "Java", null, 0, null, null,
				null);
		assertViolates("ck_career_skill_target_level", SKILL, UUID.randomUUID(), owner, "Java", null, 6, null, null,
				null);
	}

	@Test
	void skillNodeNeedsItsGoal() {
		assertViolates("ck_career_skill_node_needs_goal", SKILL, UUID.randomUUID(), owner, "Java", null, null, null,
				UUID.randomUUID(), null);
	}

	@Test
	void skillNameIsUniquePerOwnerIgnoringCase() {
		insertSkill(owner, "Kubernetes");
		assertViolates("ux_career_skill_owner_name", SKILL, UUID.randomUUID(), owner, "kubernetes", null, null, null,
				null, null);
		insertSkill(insertOwner(), "Kubernetes");
	}

	@Test
	void assessmentNeedsTheSkillAndALevelOfOneToFive() {
		UUID skill = insertSkill(owner, "Java");
		assertViolates("fk_career_skill_assessment_skill", ASSESSMENT, UUID.randomUUID(), 3, null);
		assertViolates("ck_career_skill_assessment_level", ASSESSMENT, skill, 0, null);
		assertViolates("ck_career_skill_assessment_level", ASSESSMENT, skill, 6, null);
		assertViolates("ck_career_skill_assessment_notes_length", ASSESSMENT, skill, 3, "x".repeat(2001));
	}

	@Test
	void skillsRestrictOwnerDeletionAndCascadeToAssessments() {
		UUID skill = insertSkill(owner, "Java");
		jdbc.update(ASSESSMENT, skill, 3, null);
		assertOwnerDeletionRestricted("fk_career_skill_owner", owner);
		jdbc.update("delete from atlas.career_skill where id = ?", skill);
		assertThat(count("select count(*) from atlas.career_skill_assessment where skill_id = ?", skill)).isZero();
		deleteOwner(owner);
	}

	// V22 learning items

	@Test
	void itemNeedsAnExistingOwner() {
		assertViolates("fk_career_learning_item_owner", ITEM, UUID.randomUUID(), "BOOK", "DDIA", null, "PLANNED", null);
	}

	@Test
	void itemKindStatusAndTitleAreValid() {
		assertViolates("ck_career_learning_item_kind", ITEM, owner, "PODCAST", "DDIA", null, "PLANNED", null);
		assertViolates("ck_career_learning_item_status", ITEM, owner, "BOOK", "DDIA", null, "PAUSED", null);
		assertViolates("ck_career_learning_item_title_not_blank", ITEM, owner, "BOOK", " ", null, "PLANNED", null);
	}

	@Test
	void itemUrlIsHttpOrHttps() {
		assertViolates("ck_career_learning_item_url", ITEM, owner, "COURSE", "K8s", "ftp://example.org", "PLANNED",
				null);
		assertViolates("ck_career_learning_item_url", ITEM, owner, "COURSE", "K8s", "https://exa mple.org",
				"PLANNED", null);
		jdbc.update(ITEM, owner, "COURSE", "K8s", "https://example.org/k8s", "PLANNED", null);
	}

	@Test
	void completedItemsAndOnlyThoseHaveACompletionDate() {
		assertViolates("ck_career_learning_item_completed", ITEM, owner, "BOOK", "DDIA", null, "COMPLETED", null);
		assertViolates("ck_career_learning_item_completed", ITEM, owner, "BOOK", "DDIA", null, "PLANNED",
				"2026-03-01");
	}

	@Test
	void itemNodeNeedsItsGoal() {
		assertViolates("ck_career_learning_item_node_needs_goal", """
				insert into atlas.career_learning_item (id, owner_id, kind, title, status, node_id, created_at,
				  updated_at) values (gen_random_uuid(), ?, 'BOOK', 'DDIA', 'PLANNED', ?, now(), now())""", owner,
				UUID.randomUUID());
	}

	@Test
	void itemTargetDateHasAPrecisionAndIsNormalised() {
		String sql = """
				insert into atlas.career_learning_item (id, owner_id, kind, title, status, target_date,
				  target_date_precision, created_at, updated_at)
				values (gen_random_uuid(), ?, 'BOOK', 'DDIA', 'PLANNED', ?::date, ?, now(), now())""";
		assertViolates("ck_career_learning_item_target_precision", sql, owner, "2026-07-01", null);
		assertViolates("ck_career_learning_item_target_precision", sql, owner, null, "DAY");
		assertViolates("ck_career_learning_item_target_normalised", sql, owner, "2026-07-02", "MONTH");
		assertViolates("ck_career_learning_item_target_normalised", sql, owner, "2026-02-01", "QUARTER");
		assertViolates("ck_career_learning_item_target_normalised", sql, owner, "2026-02-01", "YEAR");
	}

	@Test
	void itemCostIsCompleteNonNegativeAndInAnIsoCurrency() {
		String sql = """
				insert into atlas.career_learning_item (id, owner_id, kind, title, status, cost_amount, cost_currency,
				  created_at, updated_at)
				values (gen_random_uuid(), ?, 'COURSE', 'K8s', 'PLANNED', ?, ?, now(), now())""";
		assertViolates("ck_career_learning_item_cost", sql, owner, 100, null);
		assertViolates("ck_career_learning_item_cost", sql, owner, null, "EUR");
		assertViolates("ck_career_learning_item_cost", sql, owner, -1, "EUR");
		assertViolates("ck_career_learning_item_cost_currency", sql, owner, 100, "eur");
	}

	@Test
	void itemTextsAreLimited() {
		String sql = """
				insert into atlas.career_learning_item (id, owner_id, kind, title, status, %s, created_at, updated_at)
				values (gen_random_uuid(), ?, 'BOOK', 'DDIA', 'PLANNED', ?, now(), now())""";
		assertViolates("ck_career_learning_item_prerequisites_length", sql.formatted("prerequisites"), owner,
				"x".repeat(2001));
		assertViolates("ck_career_learning_item_notes_length", sql.formatted("notes"), owner, "x".repeat(2001));
	}

	@Test
	void itemSkillsBelongToTheItemsOwner() {
		UUID item = insertItem(owner);
		UUID skill = insertSkill(owner, "Java");
		UUID other = insertOwner();
		UUID otherSkill = insertSkill(other, "Java");
		assertViolates("fk_career_learning_item_skill_item", ITEM_SKILL, UUID.randomUUID(), skill, owner);
		assertViolates("fk_career_learning_item_skill_skill", ITEM_SKILL, item, otherSkill, owner);
		jdbc.update(ITEM_SKILL, item, skill, owner);
	}

	@Test
	void itemsRestrictOwnerDeletionAndLinksCascadeWithItemOrSkill() {
		UUID item = insertItem(owner);
		assertOwnerDeletionRestricted("fk_career_learning_item_owner", owner);
		UUID java = insertSkill(owner, "Java");
		UUID sql = insertSkill(owner, "SQL");
		jdbc.update(ITEM_SKILL, item, java, owner);
		jdbc.update(ITEM_SKILL, item, sql, owner);
		jdbc.update("delete from atlas.career_skill where id = ?", java);
		assertThat(count("select count(*) from atlas.career_learning_item_skill where item_id = ?", item)).isOne();
		jdbc.update("delete from atlas.career_learning_item where id = ?", item);
		assertThat(count("select count(*) from atlas.career_learning_item_skill where skill_id = ?", sql)).isZero();
		jdbc.update("delete from atlas.career_skill where owner_id = ?", owner);
		deleteOwner(owner);
	}

	private UUID insertSkill(UUID ownerId, String name) {
		UUID id = UUID.randomUUID();
		jdbc.update(SKILL, id, ownerId, name, null, null, null, null, null);
		return id;
	}

	private UUID insertItem(UUID ownerId) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				insert into atlas.career_learning_item (id, owner_id, kind, title, status, created_at, updated_at)
				values (?, ?, 'BOOK', 'DDIA', 'PLANNED', now(), now())""", id, ownerId);
		return id;
	}

}
