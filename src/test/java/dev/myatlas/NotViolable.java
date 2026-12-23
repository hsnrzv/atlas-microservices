package dev.myatlas;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares, on a module's {@code *ConstraintsIT}, a constraint that cannot be violated on its own (for example a
 * unique key that is a superset of the primary key and exists only as the target of composite FKs).
 * {@link ConstraintCoverageIT} accepts it without a negative test. Keeping the declaration next to the module's tests
 * means modules built in parallel never edit {@code ConstraintCoverageIT} (Phase 8).
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Repeatable(NotViolable.List.class)
public @interface NotViolable {

	/** The constraint or unique-index name. */
	String value();

	/** Why it cannot be violated on its own. */
	String reason();

	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.TYPE)
	@interface List {

		NotViolable[] value();

	}

}
