package dev.myatlas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Flyway migration tests (PLAN-DATABASE §10): every version applies on its own from an empty schema, and
 * representative data written by the previous schema version survives the upgrade to the latest one.
 * Each test migrates a fresh database inside the shared PostgreSQL container, independent of the
 * application's own schema.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class MigrationIT {

	@Autowired
	private PostgreSQLContainer postgres;

	@Autowired
	private JdbcTemplate applicationJdbc;

	@Test
	void everyVersionMigratesStepByStepFromAnEmptySchema() {
		DataSource dataSource = freshDatabase();
		List<String> versions = versions(dataSource);
		assertThat(versions).first().isEqualTo("1");

		for (String version : versions) {
			MigrateResult result = flyway(dataSource, version).migrate();
			assertThat(result.success).as("migration to V%s", version).isTrue();
			assertThat(result.targetSchemaVersion).isEqualTo(version);
		}

		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		assertThat(jdbc.queryForObject(
				"select count(*) from atlas.flyway_schema_history where success and version is not null",
				Integer.class)).isEqualTo(versions.size());
		assertThat(jdbc.queryForObject(
				"select count(*) from information_schema.tables where table_schema = 'public'", Integer.class))
			.isZero();
	}

	@Test
	void dataFromThePreviousVersionSurvivesTheUpgrade() {
		DataSource dataSource = freshDatabase();
		List<String> versions = versions(dataSource);
		String previous = versions.get(versions.size() - 2);
		String latest = versions.getLast();
		flyway(dataSource, previous).migrate();

		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		UUID owner = UUID.randomUUID();
		UUID goal = UUID.randomUUID();
		UUID milestone = UUID.randomUUID();
		UUID task = UUID.randomUUID();
		jdbc.update("""
				insert into atlas.profile_app_user (id, issuer, subject, display_name, created_at, updated_at)
				values (?, 'urn:atlas:local', 'migration-user', 'Ada', now(), now())""", owner);
		jdbc.update("""
				insert into atlas.profile_preferences
				  (owner_id, locale, timezone, currency, week_start, measurement_system, theme)
				values (?, 'de-DE', 'Europe/Berlin', 'EUR', 'MONDAY', 'METRIC', 'SYSTEM')""", owner);
		jdbc.update("""
				insert into atlas.goal (id, owner_id, title, status, target_date, target_date_precision,
				  created_at, updated_at)
				values (?, ?, 'Run a marathon', 'ACTIVE', date '2027-04-01', 'QUARTER', now(), now())""",
				goal, owner);
		jdbc.update("insert into atlas.goal_ikigai_area (goal_id, area_key, role) values (?, 'HEALTH', 'PRIMARY')",
				goal);
		jdbc.update("""
				insert into atlas.goal_node (id, goal_id, node_type, title, sort_order, created_at, updated_at)
				values (?, ?, 'MILESTONE', 'Half marathon', 1, now(), now())""", milestone, goal);
		jdbc.update("""
				insert into atlas.goal_node (id, goal_id, parent_id, node_type, title, status, progress_weight,
				  sort_order, completed_at, created_at, updated_at)
				values (?, ?, ?, 'TASK', 'Buy shoes', 'COMPLETED', 0.5, 1, now(), now(), now())""",
				task, goal, milestone);
		UUID impact = UUID.randomUUID();
		UUID scenario = UUID.randomUUID();
		jdbc.update("insert into atlas.finance_baseline (owner_id, created_at, updated_at) values (?, now(), now())",
				owner);
		jdbc.update("""
				insert into atlas.finance_income_source (id, owner_id, sort_order, name, kind, amount, currency,
				  frequency, basis, effective_from)
				values (gen_random_uuid(), ?, 0, 'Salary', 'EMPLOYMENT', 3000, 'EUR', 'MONTHLY', 'NET',
				  date '2026-01-01')""", owner);
		jdbc.update("""
				insert into atlas.finance_goal_impact (id, owner_id, goal_id, title, category, amount, currency,
				  frequency, effective_from, effective_from_precision, state, created_at, updated_at)
				values (?, ?, ?, 'Race fees', 'ONE_TIME_COST', 120, 'EUR', 'ONE_TIME', date '2027-04-01', 'MONTH',
				  'COMMITTED', now(), now())""", impact, owner, goal);
		jdbc.update("""
				insert into atlas.finance_scenario (id, owner_id, name, created_at, updated_at)
				values (?, ?, 'Race season', now(), now())""", scenario, owner);
		jdbc.update("insert into atlas.finance_scenario_impact (scenario_id, impact_id, owner_id) values (?, ?, ?)",
				scenario, impact, owner);

		MigrateResult result = flyway(dataSource, latest).migrate();
		assertThat(result.success).isTrue();
		assertThat(result.initialSchemaVersion).isEqualTo(previous);
		assertThat(result.targetSchemaVersion).isEqualTo(latest);

		Map<String, Object> storedGoal = jdbc.queryForMap(
				"select title, status, target_date::text as target, target_date_precision from atlas.goal where id = ?",
				goal);
		assertThat(storedGoal).containsEntry("title", "Run a marathon")
			.containsEntry("status", "ACTIVE")
			.containsEntry("target", "2027-04-01")
			.containsEntry("target_date_precision", "QUARTER");
		assertThat(jdbc.queryForList("select title from atlas.goal_node where goal_id = ? order by parent_id nulls first",
				String.class, goal)).containsExactly("Half marathon", "Buy shoes");
		assertThat(jdbc.queryForObject("select timezone from atlas.profile_preferences where owner_id = ?",
				String.class, owner)).isEqualTo("Europe/Berlin");
		assertThat(jdbc.queryForObject("select name || ' ' || amount from atlas.finance_income_source where owner_id = ?",
				String.class, owner)).isEqualTo("Salary 3000.0000");
		assertThat(jdbc.queryForObject("""
				select i.title || ' ' || i.state || ' ' || s.name from atlas.finance_goal_impact i
				  join atlas.finance_scenario_impact si on si.impact_id = i.id
				  join atlas.finance_scenario s on s.id = si.scenario_id
				where i.goal_id = ?""", String.class, goal)).isEqualTo("Race fees COMMITTED Race season");

		// Constraints of the upgraded schema are enforced against pre-existing data.
		assertThatThrownBy(() -> jdbc.update("delete from atlas.profile_app_user where id = ?", owner))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("fk_goal_owner");
		assertThatThrownBy(() -> jdbc.update(
				"update atlas.goal_node set status = 'NOT_STARTED' where id = ?", task))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_goal_node_completed");
		jdbc.update("delete from atlas.goal where id = ?", goal);
		assertThat(jdbc.queryForObject("select count(*) from atlas.goal_node where goal_id = ?", Integer.class, goal))
			.isZero();
	}

	@Test
	void goalsWithoutAPrimaryLifeDimensionGetCareer() {
		DataSource dataSource = freshDatabase();
		flyway(dataSource, "11").migrate();
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		UUID owner = UUID.randomUUID();
		UUID withPrimary = UUID.randomUUID();
		UUID withoutArea = UUID.randomUUID();
		UUID careerSecondary = UUID.randomUUID();
		jdbc.update("""
				insert into atlas.profile_app_user (id, issuer, subject, display_name, created_at, updated_at)
				values (?, 'urn:atlas:local', 'migration-user', 'Ada', now(), now())""", owner);
		for (UUID goal : List.of(withPrimary, withoutArea, careerSecondary)) {
			jdbc.update("""
					insert into atlas.goal (id, owner_id, title, created_at, updated_at)
					values (?, ?, 'Goal', now(), now())""", goal, owner);
		}
		String area = "insert into atlas.goal_ikigai_area (goal_id, area_key, role, weight) values (?, ?, ?, ?)";
		jdbc.update(area, withPrimary, "HEALTH", "PRIMARY", null);
		jdbc.update(area, withPrimary, "CAREER", "SECONDARY", 0.5);
		jdbc.update(area, withoutArea, "FINANCE", "SECONDARY", 0.3);
		jdbc.update(area, careerSecondary, "CAREER", "SECONDARY", 0.5);

		assertThat(flyway(dataSource, "12").migrate().success).isTrue();

		assertThat(areas(jdbc, withPrimary)).containsExactly("CAREER SECONDARY 0.500", "HEALTH PRIMARY null");
		assertThat(areas(jdbc, withoutArea)).containsExactly("CAREER PRIMARY null", "FINANCE SECONDARY 0.300");
		assertThat(areas(jdbc, careerSecondary)).containsExactly("CAREER PRIMARY null");
	}

	private static List<String> areas(JdbcTemplate jdbc, UUID goal) {
		return jdbc.queryForList("""
				select area_key || ' ' || role || ' ' || coalesce(weight::text, 'null')
				from atlas.goal_ikigai_area where goal_id = ? order by area_key""", String.class, goal);
	}

	private DataSource freshDatabase() {
		String name = "migration_" + UUID.randomUUID().toString().replace("-", "");
		applicationJdbc.execute("create database " + name);
		String url = postgres.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + name + "$1");
		return new DriverManagerDataSource(url, postgres.getUsername(), postgres.getPassword());
	}

	private static List<String> versions(DataSource dataSource) {
		return Arrays.stream(flyway(dataSource, "latest").info().all())
			.map(MigrationInfo::getVersion)
			.filter(java.util.Objects::nonNull)
			.map(Object::toString)
			.toList();
	}

	/** Mirrors the {@code spring.flyway} settings in {@code application.yaml}. */
	private static Flyway flyway(DataSource dataSource, String target) {
		return Flyway.configure()
			.dataSource(dataSource)
			.schemas("atlas")
			.defaultSchema("atlas")
			.createSchemas(true)
			.locations("classpath:db/migration")
			.target(target)
			.load();
	}

}
