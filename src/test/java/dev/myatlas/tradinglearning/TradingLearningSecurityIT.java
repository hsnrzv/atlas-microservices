package dev.myatlas.tradinglearning;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractOwnerIsolationIT;

/**
 * Owner isolation of the trading-learning endpoints (BE-8.69): another owner's topic, journal entry, trade or risk
 * review is {@code 404}, references to another owner's goal or topic are {@code 404}, and collections and the summary
 * only show the owner's data. The {@code 401} matrix is in {@code SecurityIT}.
 */
class TradingLearningSecurityIT extends AbstractOwnerIsolationIT {

	@Override
	protected String pathPrefix() {
		return "/api/v1/trading/";
	}

	@Override
	protected Map<String, String> createOwnerAResources() {
		String goal = createGoal();
		String topic = read(post("/api/v1/trading/topics").body("""
				{ "name": "Owner A topic", "area": "MACRO", "goalId": "%s" }""".formatted(goal))
			.exchange().expectStatus().isCreated()).read("$.id");
		String entry = read(post("/api/v1/trading/journal").body("""
				{ "occurredOn": "2026-03-02", "kind": "STUDY", "title": "Owner A", "studyMinutes": 30,
				  "tradingTopicId": "%s" }""".formatted(topic)).exchange().expectStatus().isCreated()).read("$.id");
		String trade = read(post("/api/v1/trading/trades").body("""
				{ "instrument": "Owner A", "direction": "LONG", "openedOn": "2026-03-02", "closedOn": "2026-03-03",
				  "entryPrice": "100", "exitPrice": "110", "quantity": "1", "currency": "EUR",
				  "tradingTopicId": "%s" }""".formatted(topic)).exchange().expectStatus().isCreated()).read("$.id");
		String review = read(post("/api/v1/trading/risk-reviews").body("""
				{ "reviewedOn": "2026-03-31", "periodFrom": "2026-03-01", "periodTo": "2026-03-31",
				  "rulesFollowed": true }""").exchange().expectStatus().isCreated()).read("$.id");
		return Map.of("goalId", goal, "tradingTopicId", topic, "journalEntryId", entry, "paperTradeId", trade,
				"riskReviewId", review);
	}

	@Override
	protected String stateOfA() {
		return jdbc.queryForObject("""
				select (select version from atlas.trading_topic where id = ?::uuid)
				  || '|' || (select version from atlas.trading_journal_entry where id = ?::uuid)
				  || '|' || (select version from atlas.trading_paper_trade where id = ?::uuid)
				  || '|' || (select version from atlas.trading_risk_review where id = ?::uuid)""", String.class,
				idsA.get("tradingTopicId"), idsA.get("journalEntryId"), idsA.get("paperTradeId"),
				idsA.get("riskReviewId"));
	}

	@Override
	protected String body(String method, String path) {
		return switch (method + " " + path) {
			case "PUT /api/v1/trading/topics/{tradingTopicId}" -> "{ \"name\": \"Intruder\", \"area\": \"MACRO\" }";
			case "PUT /api/v1/trading/journal/{journalEntryId}" ->
				"{ \"occurredOn\": \"2026-03-02\", \"kind\": \"STUDY\", \"title\": \"Intruder\" }";
			case "PUT /api/v1/trading/trades/{paperTradeId}" -> """
					{ "instrument": "Intruder", "direction": "LONG", "openedOn": "2026-03-02", "entryPrice": "1",
					  "quantity": "1", "currency": "EUR" }""";
			case "PUT /api/v1/trading/risk-reviews/{riskReviewId}" -> """
					{ "reviewedOn": "2026-03-31", "periodFrom": "2026-03-01", "periodTo": "2026-03-31",
					  "rulesFollowed": false }""";
			default -> "{}";
		};
	}

	@Test
	void referencesToAnotherOwnersResourcesAreNotFound() {
		post("/api/v1/trading/topics").body("""
				{ "name": "Intruder", "area": "MACRO", "goalId": "%s" }""".formatted(idsA.get("goalId")))
			.exchange().expectStatus().isNotFound();
		post("/api/v1/trading/journal").body("""
				{ "occurredOn": "2026-03-02", "kind": "STUDY", "title": "Intruder", "tradingTopicId": "%s" }"""
			.formatted(idsA.get("tradingTopicId"))).exchange().expectStatus().isNotFound();
		post("/api/v1/trading/trades").body("""
				{ "instrument": "Intruder", "direction": "LONG", "openedOn": "2026-03-02", "entryPrice": "1",
				  "quantity": "1", "currency": "EUR", "tradingTopicId": "%s" }"""
			.formatted(idsA.get("tradingTopicId"))).exchange().expectStatus().isNotFound();
		assertThat(getJson("/api/v1/trading/topics?goalId=" + idsA.get("goalId")).<List<Object>>read("$.content"))
			.isEmpty();
		assertThat(getJson("/api/v1/trading/journal?tradingTopicId=" + idsA.get("tradingTopicId"))
			.<List<Object>>read("$.content")).isEmpty();
	}

	@Test
	void collectionsAndTheSummaryOnlyShowTheOwnersData() {
		assertThat(getJson("/api/v1/trading/topics").<List<Object>>read("$.content")).isEmpty();
		assertThat(getJson("/api/v1/trading/journal").<List<Object>>read("$.content")).isEmpty();
		assertThat(getJson("/api/v1/trading/trades").<List<Object>>read("$.content")).isEmpty();
		assertThat(getJson("/api/v1/trading/risk-reviews").<List<Object>>read("$.content")).isEmpty();
		assertThat(getJson("/api/v1/trading/trades/summary").<List<Object>>read("$.currencies")).isEmpty();
	}

}
