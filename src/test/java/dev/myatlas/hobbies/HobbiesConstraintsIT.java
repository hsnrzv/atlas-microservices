package dev.myatlas.hobbies;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractConstraintsIT;
import dev.myatlas.NotViolable;

/**
 * Negative tests for every check, unique and foreign-key constraint of the hobby tables (V80–V82), plus the owner
 * {@code RESTRICT} and aggregate {@code CASCADE} behaviour (PLAN-DATABASE §10).
 */
@NotViolable(value = "uq_hobby_owner_id_id", reason = "superset of the primary key; exists as the target of composite FKs")
class HobbiesConstraintsIT extends AbstractConstraintsIT {

	private static final String HOBBY = """
			insert into atlas.hobby (id, owner_id, name, priority, status, target_level, target_sessions_per_week,
			  goal_id, node_id, created_at, updated_at) values (?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now())""";

	private static final String ASSESSMENT = """
			insert into atlas.hobby_level_assessment (id, owner_id, hobby_id, assessed_on, level, created_at,
			  updated_at) values (gen_random_uuid(), ?, ?, date '2026-03-01', ?, now(), now())""";

	private static final String SESSION = """
			insert into atlas.hobby_practice_session (id, owner_id, hobby_id, occurred_on, duration_minutes,
			  created_at, updated_at) values (gen_random_uuid(), ?, ?, date '2026-03-01', ?, now(), now())""";

	private UUID owner;

	@BeforeEach
	void fixture() {
		owner = insertOwner();
	}

	// V80 hobby

	@Test
	void hobbyNeedsAnExistingOwner() {
		assertViolates("fk_hobby_owner", HOBBY, UUID.randomUUID(), UUID.randomUUID(), "Guitar", 1, "ACTIVE", null,
				null, null, null);
	}

	@Test
	void hobbyValuesAreValid() {
		assertViolates("ck_hobby_name_not_blank", HOBBY, UUID.randomUUID(), owner, " ", 1, "ACTIVE", null, null, null,
				null);
		assertViolates("ck_hobby_priority", HOBBY, UUID.randomUUID(), owner, "Guitar", 0, "ACTIVE", null, null, null,
				null);
		assertViolates("ck_hobby_priority", HOBBY, UUID.randomUUID(), owner, "Guitar", 6, "ACTIVE", null, null, null,
				null);
		assertViolates("ck_hobby_status", HOBBY, UUID.randomUUID(), owner, "Guitar", 1, "DONE", null, null, null,
				null);
		assertViolates("ck_hobby_target_level", HOBBY, UUID.randomUUID(), owner, "Guitar", 1, "ACTIVE", 6, null, null,
				null);
		assertViolates("ck_hobby_target_sessions", HOBBY, UUID.randomUUID(), owner, "Guitar", 1, "ACTIVE", null, 0,
				null, null);
		assertViolates("ck_hobby_target_sessions", HOBBY, UUID.randomUUID(), owner, "Guitar", 1, "ACTIVE", null, 15,
				null, null);
		assertViolates("ck_hobby_node_needs_goal", HOBBY, UUID.randomUUID(), owner, "Guitar", 1, "ACTIVE", null, null,
				null, UUID.randomUUID());
	}

	@Test
	void hobbyNameIsUniquePerOwnerIgnoringCase() {
		insertHobby(owner, "Guitar");
		assertViolates("ux_hobby_owner_name", HOBBY, UUID.randomUUID(), owner, "GUITAR", 1, "ACTIVE", null, null,
				null, null);
		insertHobby(insertOwner(), "Guitar");
	}

	// V81 assessments, V82 sessions

	@Test
	void assessmentNeedsTheOwnersHobbyAndALevelOfOneToFive() {
		UUID hobby = insertHobby(owner, "Chess");
		assertViolates("fk_hobby_level_assessment_hobby", ASSESSMENT, owner, UUID.randomUUID(), 3);
		assertViolates("fk_hobby_level_assessment_hobby", ASSESSMENT, insertOwner(), hobby, 3);
		assertViolates("ck_hobby_level_assessment_level", ASSESSMENT, owner, hobby, 0);
		assertViolates("ck_hobby_level_assessment_level", ASSESSMENT, owner, hobby, 6);
	}

	@Test
	void sessionNeedsTheOwnersHobbyAndADurationOfAtMostADay() {
		UUID hobby = insertHobby(owner, "Guitar");
		assertViolates("fk_hobby_practice_session_hobby", SESSION, owner, UUID.randomUUID(), 30);
		assertViolates("fk_hobby_practice_session_hobby", SESSION, insertOwner(), hobby, 30);
		assertViolates("ck_hobby_practice_session_duration", SESSION, owner, hobby, 0);
		assertViolates("ck_hobby_practice_session_duration", SESSION, owner, hobby, 1441);
		jdbc.update(SESSION, owner, hobby, 1440);
	}

	@Test
	void hobbiesRestrictOwnerDeletionAndCascadeToTheirHistory() {
		UUID hobby = insertHobby(owner, "Guitar");
		jdbc.update(ASSESSMENT, owner, hobby, 3);
		jdbc.update(SESSION, owner, hobby, 30);
		assertOwnerDeletionRestricted("fk_hobby_owner", owner);
		jdbc.update("delete from atlas.hobby where id = ?", hobby);
		assertThat(count("select count(*) from atlas.hobby_level_assessment where hobby_id = ?", hobby)).isZero();
		assertThat(count("select count(*) from atlas.hobby_practice_session where hobby_id = ?", hobby)).isZero();
		deleteOwner(owner);
	}

	private UUID insertHobby(UUID ownerId, String name) {
		UUID id = UUID.randomUUID();
		jdbc.update(HOBBY, id, ownerId, name, 1, "ACTIVE", null, null, null, null);
		return id;
	}

}
