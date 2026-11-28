package dev.myatlas.ikigai;

import java.util.UUID;

import dev.myatlas.AbstractConstraintsIT;
import org.junit.jupiter.api.Test;

/**
 * Negative tests for every check and foreign-key constraint of the ikigai table (V5) and the owner {@code RESTRICT}
 * behaviour (PLAN-DATABASE §10).
 */
class IkigaiConstraintsIT extends AbstractConstraintsIT {

	private static final String AREA = """
			insert into atlas.ikigai_area (owner_id, area_key, label, sort_order, created_at, updated_at)
			values (?, ?, ?, ?, now(), now())""";

	@Test
	void areaKeyIsCanonical() {
		assertViolates("ck_ikigai_area_key", AREA, insertOwner(), "MONEY", null, 0);
	}

	@Test
	void labelMustNotBeBlank() {
		assertViolates("ck_ikigai_area_label_not_blank", AREA, insertOwner(), "HEALTH", "  ", 0);
	}

	@Test
	void sortOrderIsNotNegative() {
		assertViolates("ck_ikigai_area_sort_order", AREA, insertOwner(), "HEALTH", null, -1);
	}

	@Test
	void areaNeedsAnExistingOwner() {
		assertViolates("fk_ikigai_area_owner", AREA, UUID.randomUUID(), "HEALTH", null, 0);
	}

	@Test
	void areasRestrictOwnerDeletion() {
		UUID owner = insertOwner();
		jdbc.update(AREA, owner, "HEALTH", "Body", 0);
		jdbc.update(AREA, owner, "CAREER", null, 1);

		assertOwnerDeletionRestricted("fk_ikigai_area_owner", owner);

		jdbc.update("delete from atlas.ikigai_area where owner_id = ?", owner);
		deleteOwner(owner);
	}

}
