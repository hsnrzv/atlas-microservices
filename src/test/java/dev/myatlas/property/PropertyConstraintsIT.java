package dev.myatlas.property;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractConstraintsIT;
import dev.myatlas.NotViolable;

/**
 * Negative tests for every check, unique and foreign-key constraint of the property tables (V90–V92), plus the owner
 * {@code RESTRICT} and aggregate {@code CASCADE} behaviour (PLAN-DATABASE §10).
 */
@NotViolable(value = "uq_property_candidate_owner_id_id",
		reason = "superset of the primary key; exists as the target of composite FKs")
class PropertyConstraintsIT extends AbstractConstraintsIT {

	private static final String CANDIDATE = """
			insert into atlas.property_candidate (id, owner_id, title, location_label, listing_url, stage, currency,
			  created_at, updated_at) values (?, ?, ?, ?, ?, ?, ?, now(), now())""";

	private static final String CANDIDATE_VALUE = """
			insert into atlas.property_candidate (id, owner_id, title, stage, currency, %s, created_at, updated_at)
			values (gen_random_uuid(), ?, 'Flat', 'IDEA', 'EUR', ?, now(), now())""";

	private static final String COST_ITEM = """
			insert into atlas.property_cost_item (id, owner_id, candidate_id, position, label, kind, amount)
			values (gen_random_uuid(), ?, ?, ?, ?, ?, ?)""";

	private static final String OPTION = """
			insert into atlas.property_financing_option (id, owner_id, candidate_id, position, label, principal,
			  annual_interest_percent, term_months, repayment, selected)
			values (gen_random_uuid(), ?, ?, ?, ?, ?, ?, ?, ?, ?)""";

	private UUID owner;

	@BeforeEach
	void fixture() {
		owner = insertOwner();
	}

	// V90 candidates

	@Test
	void candidateNeedsAnExistingOwner() {
		assertViolates("fk_property_candidate_owner", CANDIDATE, UUID.randomUUID(), UUID.randomUUID(), "Flat", null,
				null, "IDEA", "EUR");
	}

	@Test
	void candidateTextsAreNotBlank() {
		assertViolates("ck_property_candidate_title_not_blank", CANDIDATE, UUID.randomUUID(), owner, " ", null, null,
				"IDEA", "EUR");
		assertViolates("ck_property_candidate_location_not_blank", CANDIDATE, UUID.randomUUID(), owner, "Flat", "",
				null, "IDEA", "EUR");
	}

	@Test
	void candidateListingUrlIsHttpOrHttps() {
		assertViolates("ck_property_candidate_listing_url", CANDIDATE, UUID.randomUUID(), owner, "Flat", null,
				"ftp://example.org", "IDEA", "EUR");
		assertViolates("ck_property_candidate_listing_url", CANDIDATE, UUID.randomUUID(), owner, "Flat", null,
				"https://exa mple.org", "IDEA", "EUR");
		jdbc.update(CANDIDATE, UUID.randomUUID(), owner, "Flat", null, "https://example.org/flat", "IDEA", "EUR");
	}

	@Test
	void candidateStageAndCurrencyAreValid() {
		assertViolates("ck_property_candidate_stage", CANDIDATE, UUID.randomUUID(), owner, "Flat", null, null, "SOLD",
				"EUR");
		assertViolates("ck_property_candidate_currency", CANDIDATE, UUID.randomUUID(), owner, "Flat", null, null,
				"IDEA", "eur");
	}

	@Test
	void candidateAmountsAreInRange() {
		assertViolates("ck_property_candidate_purchase_price", CANDIDATE_VALUE.formatted("purchase_price"), owner, -1);
		assertViolates("ck_property_candidate_living_area", CANDIDATE_VALUE.formatted("living_area_sqm"), owner, 0);
		assertViolates("ck_property_candidate_monthly_rent", CANDIDATE_VALUE.formatted("expected_monthly_rent"), owner,
				-1);
		assertViolates("ck_property_candidate_vacancy", CANDIDATE_VALUE.formatted("vacancy_percent"), owner, -1);
		assertViolates("ck_property_candidate_vacancy", CANDIDATE_VALUE.formatted("vacancy_percent"), owner, 100.01);
		jdbc.update(CANDIDATE_VALUE.formatted("purchase_price"), owner, 0);
		jdbc.update(CANDIDATE_VALUE.formatted("vacancy_percent"), owner, 100);
	}

	@Test
	void candidateNodeNeedsItsGoal() {
		assertViolates("ck_property_candidate_node_needs_goal", CANDIDATE_VALUE.formatted("node_id"), owner,
				UUID.randomUUID());
	}

	// V91 cost items

	@Test
	void costItemBelongsToItsOwnersCandidate() {
		UUID candidate = insertCandidate(owner);
		UUID other = insertOwner();
		assertViolates("fk_property_cost_item_candidate", COST_ITEM, owner, UUID.randomUUID(), 0, "Notary", "ONE_TIME",
				100);
		assertViolates("fk_property_cost_item_candidate", COST_ITEM, other, candidate, 0, "Notary", "ONE_TIME", 100);
		jdbc.update(COST_ITEM, owner, candidate, 0, "Notary", "ONE_TIME", 100);
	}

	@Test
	void costItemValuesAreValid() {
		UUID candidate = insertCandidate(owner);
		assertViolates("ck_property_cost_item_position", COST_ITEM, owner, candidate, -1, "Notary", "ONE_TIME", 100);
		assertViolates("ck_property_cost_item_label_not_blank", COST_ITEM, owner, candidate, 0, " ", "ONE_TIME", 100);
		assertViolates("ck_property_cost_item_kind", COST_ITEM, owner, candidate, 0, "Notary", "WEEKLY", 100);
		assertViolates("ck_property_cost_item_amount", COST_ITEM, owner, candidate, 0, "Notary", "ONE_TIME", -1);
	}

	// V92 financing options

	@Test
	void financingOptionBelongsToItsOwnersCandidate() {
		UUID candidate = insertCandidate(owner);
		UUID other = insertOwner();
		assertViolates("fk_property_financing_option_candidate", OPTION, owner, UUID.randomUUID(), 0, "Bank", 1000, 3,
				360, "ANNUITY", false);
		assertViolates("fk_property_financing_option_candidate", OPTION, other, candidate, 0, "Bank", 1000, 3, 360,
				"ANNUITY", false);
	}

	@Test
	void financingOptionValuesAreValid() {
		UUID candidate = insertCandidate(owner);
		assertViolates("ck_property_financing_option_position", OPTION, owner, candidate, -1, "Bank", 1000, 3, 360,
				"ANNUITY", false);
		assertViolates("ck_property_financing_option_label_not_blank", OPTION, owner, candidate, 0, "", 1000, 3, 360,
				"ANNUITY", false);
		assertViolates("ck_property_financing_option_principal", OPTION, owner, candidate, 0, "Bank", 0, 3, 360,
				"ANNUITY", false);
		assertViolates("ck_property_financing_option_interest", OPTION, owner, candidate, 0, "Bank", 1000, -0.001,
				360, "ANNUITY", false);
		assertViolates("ck_property_financing_option_interest", OPTION, owner, candidate, 0, "Bank", 1000, 30.001,
				360, "ANNUITY", false);
		assertViolates("ck_property_financing_option_term", OPTION, owner, candidate, 0, "Bank", 1000, 3, 0,
				"ANNUITY", false);
		assertViolates("ck_property_financing_option_term", OPTION, owner, candidate, 0, "Bank", 1000, 3, 601,
				"ANNUITY", false);
		assertViolates("ck_property_financing_option_repayment", OPTION, owner, candidate, 0, "Bank", 1000, 3, 360,
				"BULLET", false);
	}

	@Test
	void atMostOneFinancingOptionIsSelected() {
		UUID candidate = insertCandidate(owner);
		jdbc.update(OPTION, owner, candidate, 0, "Bank A", 1000, 3, 360, "ANNUITY", true);
		jdbc.update(OPTION, owner, candidate, 1, "Bank B", 1000, 3, 360, "ANNUITY", false);
		assertViolates("ux_property_financing_option_selected", OPTION, owner, candidate, 2, "Bank C", 1000, 3, 360,
				"ANNUITY", true);
		jdbc.update(OPTION, owner, insertCandidate(owner), 0, "Bank A", 1000, 3, 360, "ANNUITY", true);
	}

	@Test
	void candidatesRestrictOwnerDeletionAndCascadeToTheirChildren() {
		UUID candidate = insertCandidate(owner);
		jdbc.update(COST_ITEM, owner, candidate, 0, "Notary", "ONE_TIME", 100);
		jdbc.update(OPTION, owner, candidate, 0, "Bank", 1000, 3, 360, "ANNUITY", true);
		assertOwnerDeletionRestricted("fk_property_candidate_owner", owner);
		jdbc.update("delete from atlas.property_candidate where id = ?", candidate);
		assertThat(count("select count(*) from atlas.property_cost_item where candidate_id = ?", candidate)).isZero();
		assertThat(count("select count(*) from atlas.property_financing_option where candidate_id = ?", candidate))
			.isZero();
		deleteOwner(owner);
	}

	private UUID insertCandidate(UUID ownerId) {
		UUID id = UUID.randomUUID();
		jdbc.update(CANDIDATE, id, ownerId, "Flat", null, null, "IDEA", "EUR");
		return id;
	}

}
