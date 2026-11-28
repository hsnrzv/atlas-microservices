package dev.myatlas.profile;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import dev.myatlas.AbstractConstraintsIT;
import org.junit.jupiter.api.Test;

/**
 * Negative tests for every check, unique and foreign-key constraint of the profile tables (V2, V3) and the owner
 * {@code RESTRICT} behaviour (PLAN-DATABASE §10).
 */
class ProfileConstraintsIT extends AbstractConstraintsIT {

	private static final String PREFERENCES = """
			insert into atlas.profile_preferences
			  (owner_id, locale, timezone, currency, week_start, measurement_system, theme)
			values (?, 'de-DE', 'Europe/Berlin', ?, ?, ?, ?)""";

	private static final String PERSONAL_CONTEXT = """
			insert into atlas.profile_personal_context
			  (owner_id, height_value, height_unit, weight_value, weight_unit, relationship_status)
			values (?, ?, ?, ?, ?, ?)""";

	private static final String SNAPSHOT = """
			insert into atlas.profile_baseline_snapshot (id, owner_id, captured_at, reason, schema_version, payload)
			values (uuidv7(), ?, now(), ?, ?, '{}'::jsonb)""";

	@Test
	void appUserDisplayNameMustNotBeBlank() {
		assertViolates("ck_profile_app_user_display_name_not_blank", """
				insert into atlas.profile_app_user (id, issuer, subject, display_name, created_at, updated_at)
				values (?, 'urn:atlas:constraints-it', ?, '   ', now(), now())""", UUID.randomUUID(),
				"user-" + UUID.randomUUID());
	}

	@Test
	void appUserIssuerAndSubjectAreUnique() {
		String subject = "user-" + UUID.randomUUID();
		String sql = """
				insert into atlas.profile_app_user (id, issuer, subject, created_at, updated_at)
				values (?, 'urn:atlas:constraints-it', ?, now(), now())""";
		jdbc.update(sql, UUID.randomUUID(), subject);
		assertViolates("uq_profile_app_user_issuer_subject", sql, UUID.randomUUID(), subject);
	}

	@Test
	void preferencesCurrencyIsThreeUppercaseLetters() {
		assertViolates("ck_profile_preferences_currency", PREFERENCES, insertOwner(), "eur", "MONDAY", "METRIC",
				"SYSTEM");
	}

	@Test
	void preferencesWeekStartIsADayOfWeek() {
		assertViolates("ck_profile_preferences_week_start", PREFERENCES, insertOwner(), "EUR", "MON", "METRIC",
				"SYSTEM");
	}

	@Test
	void preferencesMeasurementSystemIsKnown() {
		assertViolates("ck_profile_preferences_measurement_system", PREFERENCES, insertOwner(), "EUR", "MONDAY",
				"METRIK", "SYSTEM");
	}

	@Test
	void preferencesThemeIsKnown() {
		assertViolates("ck_profile_preferences_theme", PREFERENCES, insertOwner(), "EUR", "MONDAY", "METRIC", "BLUE");
	}

	@Test
	void preferencesNeedAnExistingOwner() {
		assertViolates("fk_profile_preferences_owner", PREFERENCES, UUID.randomUUID(), "EUR", "MONDAY", "METRIC",
				"SYSTEM");
	}

	@Test
	void heightValueAndUnitAreSetTogether() {
		assertViolates("ck_profile_personal_context_height", PERSONAL_CONTEXT, insertOwner(), 180, null, null, null,
				null);
	}

	@Test
	void heightValueIsPositive() {
		assertViolates("ck_profile_personal_context_height_value", PERSONAL_CONTEXT, insertOwner(), 0, "CM", null,
				null, null);
	}

	@Test
	void heightUnitIsKnown() {
		assertViolates("ck_profile_personal_context_height_unit", PERSONAL_CONTEXT, insertOwner(), 180, "MM", null,
				null, null);
	}

	@Test
	void weightValueAndUnitAreSetTogether() {
		assertViolates("ck_profile_personal_context_weight", PERSONAL_CONTEXT, insertOwner(), null, null, null, "KG",
				null);
	}

	@Test
	void weightValueIsPositive() {
		assertViolates("ck_profile_personal_context_weight_value", PERSONAL_CONTEXT, insertOwner(), null, null, -70,
				"KG", null);
	}

	@Test
	void weightUnitIsKnown() {
		assertViolates("ck_profile_personal_context_weight_unit", PERSONAL_CONTEXT, insertOwner(), null, null, 70,
				"ST", null);
	}

	@Test
	void relationshipStatusIsKnown() {
		assertViolates("ck_profile_personal_context_relationship_status", PERSONAL_CONTEXT, insertOwner(), null, null,
				null, null, "COMPLICATED");
	}

	@Test
	void personalContextNeedsAnExistingOwner() {
		assertViolates("fk_profile_personal_context_owner", PERSONAL_CONTEXT, UUID.randomUUID(), null, null, null,
				null, null);
	}

	@Test
	void snapshotReasonIsKnown() {
		assertViolates("ck_profile_baseline_snapshot_reason", SNAPSHOT, insertOwner(), "MANUAL", 1);
	}

	@Test
	void snapshotSchemaVersionIsPositive() {
		assertViolates("ck_profile_baseline_snapshot_schema_version", SNAPSHOT, insertOwner(), "PROFILE_CHANGED", 0);
	}

	@Test
	void snapshotNeedsAnExistingOwner() {
		assertViolates("fk_profile_baseline_snapshot_owner", SNAPSHOT, UUID.randomUUID(), "PROFILE_CHANGED", 1);
	}

	@Test
	void snapshotsRestrictOwnerDeletionWhilePreferencesAndPersonalContextCascade() {
		UUID owner = insertOwner();
		jdbc.update(PREFERENCES, owner, "EUR", "MONDAY", "METRIC", "SYSTEM");
		jdbc.update(PERSONAL_CONTEXT, owner, 180, "CM", 70, "KG", "SINGLE");
		jdbc.update(SNAPSHOT, owner, "PROFILE_CHANGED", 1);

		assertOwnerDeletionRestricted("fk_profile_baseline_snapshot_owner", owner);

		jdbc.update("delete from atlas.profile_baseline_snapshot where owner_id = ?", owner);
		deleteOwner(owner);
		assertThat(count("select count(*) from atlas.profile_preferences where owner_id = ?", owner)).isZero();
		assertThat(count("select count(*) from atlas.profile_personal_context where owner_id = ?", owner)).isZero();
	}

}
