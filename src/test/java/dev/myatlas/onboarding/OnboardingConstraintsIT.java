package dev.myatlas.onboarding;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import dev.myatlas.AbstractConstraintsIT;
import org.junit.jupiter.api.Test;

/**
 * Negative tests for every check and foreign-key constraint of the onboarding tables (V4) and the owner
 * {@code RESTRICT} behaviour (PLAN-DATABASE §10).
 */
class OnboardingConstraintsIT extends AbstractConstraintsIT {

	private static final String PROGRESS = """
			insert into atlas.onboarding_progress (owner_id, status, completed_at, created_at, updated_at)
			values (?, ?, ?::timestamptz, now(), now())""";

	private static final String STEP = """
			insert into atlas.onboarding_step (owner_id, step_key, status, updated_at)
			values (?, ?, ?, now())""";

	@Test
	void progressStatusIsKnown() {
		assertViolates("ck_onboarding_progress_status", PROGRESS, insertOwner(), "DONE", null);
	}

	@Test
	void completedProgressHasCompletedAt() {
		assertViolates("ck_onboarding_progress_completed", PROGRESS, insertOwner(), "COMPLETED", null);
	}

	@Test
	void unfinishedProgressHasNoCompletedAt() {
		assertViolates("ck_onboarding_progress_completed", PROGRESS, insertOwner(), "IN_PROGRESS",
				"2026-11-28T12:00:00Z");
	}

	@Test
	void progressNeedsAnExistingOwner() {
		assertViolates("fk_onboarding_progress_owner", PROGRESS, UUID.randomUUID(), "NOT_STARTED", null);
	}

	@Test
	void stepKeyIsLowercaseKebabCase() {
		UUID owner = insertProgress();
		assertViolates("ck_onboarding_step_key", STEP, owner, "Personal_Context", "COMPLETED");
	}

	@Test
	void stepStatusIsKnown() {
		UUID owner = insertProgress();
		assertViolates("ck_onboarding_step_status", STEP, owner, "areas", "DONE");
	}

	@Test
	void stepNeedsTheOwnersProgress() {
		assertViolates("fk_onboarding_step_progress", STEP, insertOwner(), "areas", "COMPLETED");
	}

	@Test
	void progressRestrictsOwnerDeletionAndCascadesToSteps() {
		UUID owner = insertProgress();
		jdbc.update(STEP, owner, "areas", "COMPLETED");

		assertOwnerDeletionRestricted("fk_onboarding_progress_owner", owner);

		jdbc.update("delete from atlas.onboarding_progress where owner_id = ?", owner);
		assertThat(count("select count(*) from atlas.onboarding_step where owner_id = ?", owner)).isZero();
		deleteOwner(owner);
	}

	private UUID insertProgress() {
		UUID owner = insertOwner();
		jdbc.update(PROGRESS, owner, "IN_PROGRESS", null);
		return owner;
	}

}
