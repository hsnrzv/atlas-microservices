package dev.myatlas.tradinglearning;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractConstraintsIT;
import dev.myatlas.NotViolable;

/**
 * Negative tests for every check, unique and foreign-key constraint of the trading-learning tables (V110–V113), plus
 * the owner {@code RESTRICT} and the topic {@code SET NULL} behaviour (PLAN-DATABASE §10).
 */
@NotViolable(value = "uq_trading_topic_owner_id_id",
		reason = "superset of the primary key; exists as the target of composite FKs")
class TradingLearningConstraintsIT extends AbstractConstraintsIT {

	private static final String TOPIC = """
			insert into atlas.trading_topic (id, owner_id, name, area, status, self_assessed_level, goal_id, node_id,
			  created_at, updated_at) values (?, ?, ?, ?, ?, ?, ?, ?, now(), now())""";

	private static final String ENTRY = """
			insert into atlas.trading_journal_entry (id, owner_id, occurred_on, kind, title, study_minutes, topic_id,
			  created_at, updated_at) values (?, ?, date '2026-03-01', ?, ?, ?, ?, now(), now())""";

	private static final String TRADE = """
			insert into atlas.trading_paper_trade (id, owner_id, mode, instrument, direction, opened_on, closed_on,
			  entry_price, exit_price, quantity, stop_price, fees, currency, topic_id, created_at, updated_at)
			values (gen_random_uuid(), ?, ?, ?, ?, date '2026-03-02', ?::date, ?, ?, ?, ?, ?, ?, ?, now(), now())""";

	private static final String REVIEW = """
			insert into atlas.trading_risk_review (id, owner_id, reviewed_on, period_from, period_to, rules_followed,
			  max_risk_per_trade_percent, created_at, updated_at)
			values (gen_random_uuid(), ?, date '2026-03-31', ?::date, ?::date, true, ?, now(), now())""";

	private UUID owner;

	@BeforeEach
	void fixture() {
		owner = insertOwner();
	}

	// V110 topics

	@Test
	void topicNeedsAnExistingOwner() {
		assertViolates("fk_trading_topic_owner", TOPIC, UUID.randomUUID(), UUID.randomUUID(), "Sizing",
				"RISK_MANAGEMENT", "TO_LEARN", null, null, null);
	}

	@Test
	void topicNameAreaStatusAndLevelAreValid() {
		assertViolates("ck_trading_topic_name_not_blank", TOPIC, UUID.randomUUID(), owner, " ", "MACRO", "TO_LEARN",
				null, null, null);
		assertViolates("ck_trading_topic_area", TOPIC, UUID.randomUUID(), owner, "Sizing", "SIGNALS", "TO_LEARN", null,
				null, null);
		assertViolates("ck_trading_topic_status", TOPIC, UUID.randomUUID(), owner, "Sizing", "MACRO", "PAUSED", null,
				null, null);
		assertViolates("ck_trading_topic_level", TOPIC, UUID.randomUUID(), owner, "Sizing", "MACRO", "LEARNING", 0,
				null, null);
		assertViolates("ck_trading_topic_level", TOPIC, UUID.randomUUID(), owner, "Sizing", "MACRO", "LEARNING", 6,
				null, null);
	}

	@Test
	void topicNodeNeedsItsGoal() {
		assertViolates("ck_trading_topic_node_needs_goal", TOPIC, UUID.randomUUID(), owner, "Sizing", "MACRO",
				"TO_LEARN", null, null, UUID.randomUUID());
	}

	@Test
	void topicNameIsUniquePerOwnerIgnoringCase() {
		insertTopic(owner, "Position sizing");
		assertViolates("ux_trading_topic_owner_name", TOPIC, UUID.randomUUID(), owner, "POSITION SIZING", "MACRO",
				"TO_LEARN", null, null, null);
		insertTopic(insertOwner(), "Position sizing");
	}

	@Test
	void topicsRestrictOwnerDeletion() {
		UUID topic = insertTopic(owner, "Sizing");
		assertOwnerDeletionRestricted("fk_trading_topic_owner", owner);
		jdbc.update("delete from atlas.trading_topic where id = ?", topic);
		deleteOwner(owner);
	}

	// V111 journal

	@Test
	void journalEntryNeedsAnExistingOwnerAndTheOwnersTopic() {
		assertViolates("fk_trading_journal_entry_owner", ENTRY, UUID.randomUUID(), UUID.randomUUID(), "STUDY", "x",
				null, null);
		UUID foreignTopic = insertTopic(insertOwner(), "Sizing");
		assertViolates("fk_trading_journal_entry_topic", ENTRY, UUID.randomUUID(), owner, "STUDY", "x", null,
				foreignTopic);
	}

	@Test
	void journalEntryKindTitleAndMinutesAreValid() {
		assertViolates("ck_trading_journal_entry_kind", ENTRY, UUID.randomUUID(), owner, "SIGNAL", "x", null, null);
		assertViolates("ck_trading_journal_entry_title_not_blank", ENTRY, UUID.randomUUID(), owner, "STUDY", " ", null,
				null);
		assertViolates("ck_trading_journal_entry_study_minutes", ENTRY, UUID.randomUUID(), owner, "STUDY", "x", 0,
				null);
		assertViolates("ck_trading_journal_entry_study_minutes", ENTRY, UUID.randomUUID(), owner, "STUDY", "x", 1441,
				null);
	}

	@Test
	void deletingATopicKeepsJournalEntriesAndTradesAndClearsTheirTopic() {
		UUID topic = insertTopic(owner, "Sizing");
		UUID entry = UUID.randomUUID();
		jdbc.update(ENTRY, entry, owner, "STUDY", "Read", 30, topic);
		jdbc.update(TRADE, owner, "PAPER", "DAX", "LONG", null, 100, null, 1, null, null, "EUR", topic);
		jdbc.update("delete from atlas.trading_topic where id = ?", topic);
		assertThat(count("select count(*) from atlas.trading_journal_entry where id = ? and topic_id is null"
				+ " and owner_id = ?", entry, owner)).isOne();
		assertThat(count("select count(*) from atlas.trading_paper_trade where owner_id = ? and topic_id is null",
				owner)).isOne();
		jdbc.update("delete from atlas.trading_paper_trade where owner_id = ?", owner);
		assertOwnerDeletionRestricted("fk_trading_journal_entry_owner", owner);
	}

	// V112 trades

	@Test
	void tradeNeedsAnExistingOwnerAndTheOwnersTopic() {
		assertViolates("fk_trading_paper_trade_owner", TRADE, UUID.randomUUID(), "PAPER", "DAX", "LONG", null, 100,
				null, 1, null, null, "EUR", null);
		UUID foreignTopic = insertTopic(insertOwner(), "Sizing");
		assertViolates("fk_trading_paper_trade_topic", TRADE, owner, "PAPER", "DAX", "LONG", null, 100, null, 1, null,
				null, "EUR", foreignTopic);
	}

	@Test
	void tradeModeDirectionInstrumentAndCurrencyAreValid() {
		assertViolates("ck_trading_paper_trade_mode", TRADE, owner, "LIVE", "DAX", "LONG", null, 100, null, 1, null,
				null, "EUR", null);
		assertViolates("ck_trading_paper_trade_direction", TRADE, owner, "PAPER", "DAX", "BUY", null, 100, null, 1,
				null, null, "EUR", null);
		assertViolates("ck_trading_paper_trade_instrument_not_blank", TRADE, owner, "PAPER", " ", "LONG", null, 100,
				null, 1, null, null, "EUR", null);
		assertViolates("ck_trading_paper_trade_currency", TRADE, owner, "PAPER", "DAX", "LONG", null, 100, null, 1,
				null, null, "eur", null);
	}

	@Test
	void closedTradesHaveAnExitPriceAndCloseOnOrAfterOpening() {
		assertViolates("ck_trading_paper_trade_closed", TRADE, owner, "PAPER", "DAX", "LONG", "2026-03-03", 100, null,
				1, null, null, "EUR", null);
		assertViolates("ck_trading_paper_trade_closed", TRADE, owner, "PAPER", "DAX", "LONG", null, 100, 110, 1, null,
				null, "EUR", null);
		assertViolates("ck_trading_paper_trade_closed_after_opened", TRADE, owner, "PAPER", "DAX", "LONG",
				"2026-03-01", 100, 110, 1, null, null, "EUR", null);
	}

	@Test
	void pricesQuantityAndFeesArePositive() {
		assertViolates("ck_trading_paper_trade_entry_price", TRADE, owner, "PAPER", "DAX", "LONG", null, 0, null, 1,
				null, null, "EUR", null);
		assertViolates("ck_trading_paper_trade_exit_price", TRADE, owner, "PAPER", "DAX", "LONG", "2026-03-03", 100, 0,
				1, null, null, "EUR", null);
		assertViolates("ck_trading_paper_trade_quantity", TRADE, owner, "PAPER", "DAX", "LONG", null, 100, null, 0,
				null, null, "EUR", null);
		assertViolates("ck_trading_paper_trade_stop_price", TRADE, owner, "PAPER", "DAX", "LONG", null, 100, null, 1,
				-1, null, "EUR", null);
		assertViolates("ck_trading_paper_trade_fees", TRADE, owner, "PAPER", "DAX", "LONG", null, 100, null, 1, null,
				-0.01, "EUR", null);
	}

	@Test
	void theStopIsOnTheLosingSideOfTheEntry() {
		assertViolates("ck_trading_paper_trade_stop_side", TRADE, owner, "PAPER", "DAX", "LONG", null, 100, null, 1,
				100, null, "EUR", null);
		assertViolates("ck_trading_paper_trade_stop_side", TRADE, owner, "PAPER", "DAX", "SHORT", null, 100, null, 1,
				99, null, "EUR", null);
		jdbc.update(TRADE, owner, "PAPER", "DAX", "SHORT", null, 100, null, 1, 101, null, "EUR", null);
		assertOwnerDeletionRestricted("fk_trading_paper_trade_owner", owner);
	}

	// V113 risk reviews

	@Test
	void riskReviewNeedsAnOwnerAValidPeriodAndAPercentage() {
		assertViolates("fk_trading_risk_review_owner", REVIEW, UUID.randomUUID(), "2026-03-01", "2026-03-31", null);
		assertViolates("ck_trading_risk_review_period", REVIEW, owner, "2026-03-31", "2026-03-01", null);
		assertViolates("ck_trading_risk_review_max_risk", REVIEW, owner, "2026-03-01", "2026-03-31", -0.01);
		assertViolates("ck_trading_risk_review_max_risk", REVIEW, owner, "2026-03-01", "2026-03-31", 100.01);
		jdbc.update(REVIEW, owner, "2026-03-01", "2026-03-01", 100);
		assertOwnerDeletionRestricted("fk_trading_risk_review_owner", owner);
	}

	private UUID insertTopic(UUID ownerId, String name) {
		UUID id = UUID.randomUUID();
		jdbc.update(TOPIC, id, ownerId, name, "RISK_MANAGEMENT", "TO_LEARN", null, null, null);
		return id;
	}

}
