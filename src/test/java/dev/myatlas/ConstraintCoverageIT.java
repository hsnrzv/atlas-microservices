package dev.myatlas;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Guards PLAN-DATABASE §10 against future migrations: every {@code ck_}/{@code uq_}/{@code fk_} constraint and every
 * {@code ux_} unique index in schema {@code atlas} is named in a string literal of some {@code *ConstraintsIT}
 * (i.e. has a negative test) or declared not violable, and every foreign key to the owner restricts its deletion.
 * Modules declare their not-violable constraints with {@link NotViolable} on their own {@code *ConstraintsIT}, so this
 * class does not change when a module is added.
 */
class ConstraintCoverageIT extends ApiIntegrationTest {

	/** Constraints that cannot be violated on their own, with the reason. */
	private static final Map<String, String> NOT_VIOLABLE = Map.of(
			"uq_goal_owner_id_id", "superset of the primary key; exists as the target of composite FKs",
			"uq_goal_node_goal_id_id", "superset of the primary key; exists as the target of composite FKs",
			"uq_finance_goal_impact_owner_id_id", "superset of the primary key; exists as the target of composite FKs",
			"uq_finance_goal_impact_id_currency",
			"superset of the primary key; exists as the target of the schedule currency FK",
			"uq_finance_scenario_owner_id_id", "superset of the primary key; exists as the target of composite FKs");

	/** Owner FKs of 1:1 parts of the profile, deleted together with the owner by design (PLAN-DATABASE §6.2). */
	private static final Set<String> CASCADING_OWNER_KEYS = Set.of("fk_profile_preferences_owner",
			"fk_profile_personal_context_owner");

	private static final Pattern LITERAL = Pattern.compile("\"((?:ck|uq|ux|fk)_[a-z0-9_]+)\"");

	@Test
	void everyNamedConstraintHasANegativeTest() {
		Set<String> names = new TreeSet<>(jdbc.queryForList("""
				select c.conname from pg_constraint c join pg_namespace n on n.oid = c.connamespace
				where n.nspname = 'atlas' and c.conname ~ '^(ck|uq|fk)_'""", String.class));
		names.addAll(jdbc.queryForList(
				"select indexname from pg_indexes where schemaname = 'atlas' and indexname ~ '^ux_'", String.class));
		assertThat(names).contains("ck_goal_node_completed", "fk_goal_owner", "ux_goal_ikigai_area_primary");
		Map<String, String> notViolable = new TreeMap<>(NOT_VIOLABLE);
		for (Class<?> test : constraintTestClasses()) {
			for (NotViolable declared : test.getAnnotationsByType(NotViolable.class)) {
				notViolable.put(declared.value(), declared.reason());
			}
		}
		assertThat(names).as("not-violable constraints exist").containsAll(notViolable.keySet());

		Set<String> tested = testedConstraintNames();
		tested.removeAll(notViolable.keySet());
		assertThat(names).allSatisfy((name) -> assertThat(tested.contains(name) || notViolable.containsKey(name))
			.as("%s has a negative test in a *ConstraintsIT", name)
			.isTrue());
		assertThat(names).as("tested constraints exist").containsAll(tested);
	}

	@Test
	void everyOwnerForeignKeyRestrictsDeletion() {
		List<Map<String, Object>> ownerKeys = jdbc.queryForList("""
				select c.conname as name, c.confdeltype::text as on_delete
				from pg_constraint c join pg_namespace n on n.oid = c.connamespace
				where n.nspname = 'atlas' and c.contype = 'f'
				  and c.confrelid = 'atlas.profile_app_user'::regclass""");
		assertThat(ownerKeys).isNotEmpty().allSatisfy((key) -> {
			String name = (String) key.get("name");
			assertThat(key.get("on_delete")).as(name).isEqualTo(CASCADING_OWNER_KEYS.contains(name) ? "c" : "r");
		});
	}

	private static Set<String> testedConstraintNames() {
		Set<String> names = new TreeSet<>();
		try {
			for (Path file : constraintTestFiles()) {
				Matcher matcher = LITERAL.matcher(Files.readString(file));
				while (matcher.find()) {
					names.add(matcher.group(1));
				}
			}
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return names;
	}

	private static List<Class<?>> constraintTestClasses() {
		Path root = Path.of("src/test/java");
		return constraintTestFiles().stream().<Class<?>>map((file) -> {
			String name = root.relativize(file).toString().replaceFirst("\\.java$", "");
			try {
				return Class.forName(name.replace(File.separatorChar, '.'));
			}
			catch (ClassNotFoundException ex) {
				throw new IllegalStateException(ex);
			}
		}).toList();
	}

	private static List<Path> constraintTestFiles() {
		try (Stream<Path> files = Files.walk(Path.of("src/test/java"))) {
			return files.filter((f) -> f.getFileName().toString().endsWith("ConstraintsIT.java")).toList();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

}
