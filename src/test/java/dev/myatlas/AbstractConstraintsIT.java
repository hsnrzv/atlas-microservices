package dev.myatlas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.UUID;

import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataAccessException;

/**
 * Base for the per-module {@code *ConstraintsIT} classes (PLAN-DATABASE §10): plain SQL against the shared PostgreSQL
 * container, in autocommit mode so that a rejected statement never affects the next one. Shares the Spring test
 * context with {@link ApiIntegrationTest}; every test creates its own owners, so tests never see each other's data.
 */
public abstract class AbstractConstraintsIT extends ApiIntegrationTest {

	/** Inserts a new owner with plain SQL and returns its id. */
	protected UUID insertOwner() {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				insert into atlas.profile_app_user (id, issuer, subject, display_name, created_at, updated_at)
				values (?, 'urn:atlas:constraints-it', ?, 'Ada', now(), now())""", id, "constraints-" + id);
		return id;
	}

	/**
	 * Executes {@code sql} and asserts that PostgreSQL rejects it because of exactly the named constraint (or unique
	 * index).
	 */
	protected void assertViolates(String constraint, String sql, Object... args) {
		DataAccessException ex = catchThrowableOfType(DataAccessException.class, () -> jdbc.update(sql, args));
		assertThat(ex).as("statement violating %s was accepted: %s", constraint, sql).isNotNull();
		assertThat(violatedConstraint(ex)).as("violated constraint (%s)", ex.getMessage()).isEqualTo(constraint);
	}

	/** Asserts that the owner cannot be deleted while module data references it through {@code constraint}. */
	protected void assertOwnerDeletionRestricted(String constraint, UUID owner) {
		assertViolates(constraint, "delete from atlas.profile_app_user where id = ?", owner);
		assertThat(ownerExists(owner)).isTrue();
	}

	/** Deletes the owner and asserts that it is gone. */
	protected void deleteOwner(UUID owner) {
		assertThat(jdbc.update("delete from atlas.profile_app_user where id = ?", owner)).isOne();
		assertThat(ownerExists(owner)).isFalse();
	}

	protected int count(String sql, Object... args) {
		Integer count = jdbc.queryForObject(sql, Integer.class, args);
		return (count != null) ? count : 0;
	}

	private boolean ownerExists(UUID owner) {
		return count("select count(*) from atlas.profile_app_user where id = ?", owner) == 1;
	}

	private static String violatedConstraint(Throwable ex) {
		for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
			if (cause instanceof PSQLException psql) {
				ServerErrorMessage message = psql.getServerErrorMessage();
				return (message != null) ? message.getConstraint() : psql.getMessage();
			}
		}
		return ex.getMessage();
	}

}
