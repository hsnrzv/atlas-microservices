package dev.myatlas.tradinglearning;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

/** Trading learning API (API-CONTRACT §9.16, BE-8.61…BE-8.66). */
class TradingLearningIT extends GoalApiTest {

	private static final String TOPICS = "/api/v1/trading/topics";

	private static final String TOPIC = "/api/v1/trading/topics/{id}";

	private static final String JOURNAL = "/api/v1/trading/journal";

	private static final String ENTRY = "/api/v1/trading/journal/{id}";

	private static final String TRADES = "/api/v1/trading/trades";

	private static final String TRADE = "/api/v1/trading/trades/{id}";

	private static final String SUMMARY = "/api/v1/trading/trades/summary";

	private static final String REVIEWS = "/api/v1/trading/risk-reviews";

	private static final String REVIEW = "/api/v1/trading/risk-reviews/{id}";

	private static final String FUTURE = "2999-01-01";

	// BE-8.61 topics

	@Test
	void topicsAreCreatedSortedByAreaAndNameAndUniqueIgnoringCase() {
		String sizing = createTopic("""
				{ "name": " Position sizing ", "area": "RISK_MANAGEMENT", "selfAssessedLevel": 2, "notes": " " }""");
		String charts = createTopic("{ \"name\": \"Chart patterns\", \"area\": \"TECHNICAL_ANALYSIS\" }");
		String stops = createTopic("""
				{ "name": "Stops", "area": "RISK_MANAGEMENT", "status": "PRACTISING" }""");
		get(TOPIC, sizing).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("""
					{ "name": "Position sizing", "area": "RISK_MANAGEMENT", "status": "TO_LEARN",
					  "selfAssessedLevel": 2, "goalId": null, "nodeId": null, "notes": null, "studyMinutes": 0,
					  "version": 0 }""");
		assertThat(ids(TOPICS)).containsExactly(sizing, stops, charts);
		assertThat(ids(TOPICS + "?area=TECHNICAL_ANALYSIS")).containsExactly(charts);
		assertThat(ids(TOPICS + "?status=PRACTISING&status=TO_LEARN&area=RISK_MANAGEMENT"))
			.containsExactly(sizing, stops);

		post(TOPICS).body("{ \"name\": \"POSITION SIZING\", \"area\": \"MACRO\" }").exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		put(TOPIC, sizing).body("{ \"name\": \"Sizing\", \"area\": \"MACRO\" }").exchange()
			.expectStatus().isEqualTo(428);
		put(TOPIC, sizing).header(IF_MATCH, ifMatch(0)).body("{ \"name\": \"stops\", \"area\": \"MACRO\" }")
			.exchange()
			.expectStatus().isEqualTo(422);
		put(TOPIC, sizing).header(IF_MATCH, ifMatch(0))
			.body("{ \"name\": \"position sizing\", \"area\": \"RISK_MANAGEMENT\", \"status\": \"DONE\" }")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().json("{ \"name\": \"position sizing\", \"status\": \"DONE\", \"selfAssessedLevel\": null }");
		put(TOPIC, sizing).header(IF_MATCH, ifMatch(0)).body("{ \"name\": \"x\", \"area\": \"MACRO\" }").exchange()
			.expectStatus().isEqualTo(412);
		post(TOPICS).body("{ \"name\": \"x\", \"area\": \"SIGNALS\", \"selfAssessedLevel\": 6 }").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.code").isEqualTo("VALIDATION_FAILED");
		delete(TOPIC, charts).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isNoContent();
		get(TOPIC, charts).exchange().expectStatus().isNotFound();
	}

	@Test
	void topicsLinkToTheOwnersGoalsAndNodes() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Risk basics");
		String foreignNode = createNode(createGoal(), null, "MILESTONE", "Elsewhere");
		post(TOPICS).body(topic("A", null, milestone)).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("goalId");
		post(TOPICS).body(topic("A", randomId(), null)).exchange().expectStatus().isNotFound();
		post(TOPICS).body(topic("A", goal, foreignNode)).exchange().expectStatus().isNotFound();
		String linked = createTopic(topic("A", goal, milestone));
		createTopic(topic("B", null, null));
		assertThat(ids(TOPICS + "?goalId=" + goal)).containsExactly(linked);

		post("/api/v1/goals/{id}/archive", goal).exchange().expectStatus().isOk();
		put(TOPIC, linked).header(IF_MATCH, ifMatch(0)).body(topic("A2", goal, milestone)).exchange()
			.expectStatus().isOk();
		post(TOPICS).body(topic("C", goal, null)).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
	}

	// BE-8.62 journal

	@Test
	void journalEntriesAddStudyMinutesToTheirTopicAndSurviveItsDeletion() {
		String topic = createTopic("{ \"name\": \"Psychology\", \"area\": \"PSYCHOLOGY\" }");
		String study = createEntry(entry("2026-03-02", "STUDY", "Chapter 1", 45, topic));
		String reflection = createEntry(entry("2026-03-05", "REFLECTION", "Week review", null, topic));
		String rule = createEntry(entry("2026-03-04", "RULE_CHANGE", "No trades on Fridays", null, null));
		createEntry(entry("2026-03-06", "STUDY", "Chapter 2", 30, topic));
		assertThat(getJson(TOPIC, topic).read("$.studyMinutes", Integer.class)).isEqualTo(75);
		assertThat(getJson(TOPICS).read("$.content[0].studyMinutes", Integer.class)).isEqualTo(75);

		assertThat(getJson(JOURNAL).<List<String>>read("$.content[*].title"))
			.containsExactly("Chapter 2", "Week review", "No trades on Fridays", "Chapter 1");
		assertThat(ids(JOURNAL + "?from=2026-03-03&to=2026-03-05")).containsExactly(reflection, rule);
		assertThat(ids(JOURNAL + "?kind=RULE_CHANGE&kind=REFLECTION")).containsExactly(reflection, rule);
		assertThat(ids(JOURNAL + "?tradingTopicId=" + topic + "&to=2026-03-05")).containsExactly(reflection, study);
		get(JOURNAL + "?from=2026-03-05&to=2026-03-04").exchange().expectStatus().isBadRequest();

		put(ENTRY, study).header(IF_MATCH, ifMatch(0)).body(entry("2026-03-02", "STUDY", " Chapter 1 ", 50, topic))
			.exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"title\": \"Chapter 1\", \"studyMinutes\": 50, \"version\": 1 }");
		assertThat(getJson(TOPIC, topic).read("$.studyMinutes", Integer.class)).isEqualTo(80);

		delete(TOPIC, topic).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isNoContent();
		get(ENTRY, study).exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"tradingTopicId\": null, \"studyMinutes\": 50, \"version\": 1 }");
		delete(ENTRY, rule).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isNoContent();
		get(ENTRY, rule).exchange().expectStatus().isNotFound();
	}

	@Test
	void invalidJournalEntriesAreRejected() {
		assertFieldError(JOURNAL, entry(FUTURE, "STUDY", "x", null, null), "occurredOn", "PastOrPresent");
		assertFieldError(JOURNAL, entry("2026-03-02", "STUDY", "x", 1441, null), "studyMinutes", "Max");
		assertFieldError(JOURNAL, "{ \"occurredOn\": \"2026-03-02\", \"kind\": \"STUDY\" }", "title", "NotBlank");
		post(JOURNAL).body(entry("2026-03-02", "STUDY", "x", null, randomId())).exchange()
			.expectStatus().isNotFound();
	}

	// BE-8.63 trades

	@Test
	void tradesKeepWhatTheOwnerEnteredAndDeriveTheirResult() {
		String topic = createTopic("{ \"name\": \"Breakouts\", \"area\": \"TECHNICAL_ANALYSIS\" }");
		DocumentContext open = read(post(TRADES).body("""
				{ "instrument": " DAX ", "direction": "LONG", "openedOn": "2026-03-02", "entryPrice": "18250.5",
				  "quantity": "2", "stopPrice": "18100", "fees": "4.50", "currency": "EUR", "setup": "Breakout",
				  "rationale": "Range high broke", "tradingTopicId": "%s" }""".formatted(topic))
			.exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectHeader().exists("Location"));
		assertThat(open.read("$.mode", String.class)).isEqualTo("PAPER");
		assertThat(open.read("$.instrument", String.class)).isEqualTo("DAX");
		assertThat(open.read("$.open", Boolean.class)).isTrue();
		assertThat(open.read("$.entryPrice", String.class)).isEqualTo("18250.5");
		assertThat((Object) open.read("$.result")).isNull();
		assertThat((Object) open.read("$.rMultiple")).isNull();
		assertThat(open.read("$.initialRisk.amount", String.class)).isEqualTo("301.00");
		String id = open.read("$.id");

		put(TRADE, id).header(IF_MATCH, ifMatch(0)).body("""
				{ "instrument": "DAX", "direction": "LONG", "openedOn": "2026-03-02", "closedOn": "2026-03-03",
				  "entryPrice": "18250.5", "exitPrice": "18410", "quantity": "2", "stopPrice": "18100",
				  "fees": "4.50", "currency": "EUR", "lessons": "Waited for the close" }""")
			.exchange()
			.expectStatus().isOk()
			.expectBody().json("""
					{ "open": false, "closedOn": "2026-03-03", "exitPrice": "18410",
					  "result": { "amount": "314.50", "currency": "EUR" }, "resultPercent": "0.86",
					  "initialRisk": { "amount": "301.00", "currency": "EUR" }, "rMultiple": "1.04",
					  "tradingTopicId": null, "setup": null, "version": 1 }""");
		DocumentContext shortTrade = read(post(TRADES).body(trade("REAL", "SHORT", "2026-03-04", "2026-03-05", "50",
				"55", "10", "52", "USD")).exchange().expectStatus().isCreated());
		assertThat(shortTrade.read("$.result.amount", String.class)).isEqualTo("-50.00");
		assertThat(shortTrade.read("$.result.currency", String.class)).isEqualTo("USD");
		assertThat(shortTrade.read("$.rMultiple", String.class)).isEqualTo("-2.50");

		delete(TRADE, id).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isNoContent();
		get(TRADE, id).exchange().expectStatus().isNotFound();
	}

	@Test
	void invalidTradesAreRejected() {
		assertFieldError(TRADES, trade("PAPER", "LONG", "2026-03-02", "2026-03-03", "100", null, "1", null, "EUR"),
				"exitPrice", "NotNull");
		assertFieldError(TRADES, trade("PAPER", "LONG", "2026-03-02", null, "100", "110", "1", null, "EUR"),
				"closedOn", "NotNull");
		assertFieldError(TRADES, trade("PAPER", "LONG", "2026-03-02", "2026-03-01", "100", "110", "1", null, "EUR"),
				"closedOn", "InvalidRange");
		assertFieldError(TRADES, trade("PAPER", "LONG", FUTURE, null, "100", null, "1", null, "EUR"), "openedOn",
				"PastOrPresent");
		assertFieldError(TRADES, trade("PAPER", "LONG", "2026-03-02", null, "100", null, "1", "100", "EUR"),
				"stopPrice", "InvalidRange");
		assertFieldError(TRADES, trade("PAPER", "SHORT", "2026-03-02", null, "100", null, "1", "99", "EUR"),
				"stopPrice", "InvalidRange");
		assertFieldError(TRADES, trade("PAPER", "LONG", "2026-03-02", null, "0", null, "1", null, "EUR"),
				"entryPrice", "DecimalMin");
		assertFieldError(TRADES, trade("PAPER", "LONG", "2026-03-02", null, "100", null, "1.0000001", null, "EUR"),
				"quantity", "Digits");
		assertFieldError(TRADES, trade("PAPER", "LONG", "2026-03-02", null, "100", null, "1", null, "XXY"),
				"currency", "IsoCurrency");
		post(TRADES).body("""
				{ "instrument": "DAX", "direction": "LONG", "openedOn": "2026-03-02", "entryPrice": 100,
				  "quantity": "1", "currency": "EUR" }""").exchange()
			.expectStatus().isBadRequest();
		post(TRADES).body("""
				{ "instrument": "DAX", "direction": "LONG", "openedOn": "2026-03-02", "entryPrice": "100",
				  "quantity": "1", "currency": "EUR", "tradingTopicId": "%s" }""".formatted(randomId()))
			.exchange()
			.expectStatus().isNotFound();
	}

	@Test
	void tradesAreFilteredByModeOpenAndPeriod() {
		String first = createTrade(trade("PAPER", "LONG", "2026-03-02", "2026-03-03", "100", "110", "1", null, "EUR"));
		String open = createTrade(trade("PAPER", "LONG", "2026-03-06", null, "100", null, "1", null, "EUR"));
		String real = createTrade(trade("REAL", "LONG", "2026-03-04", "2026-03-04", "100", "90", "1", null, "EUR"));
		assertThat(ids(TRADES)).containsExactly(open, real, first);
		assertThat(ids(TRADES + "?mode=PAPER")).containsExactly(open, first);
		assertThat(ids(TRADES + "?open=true")).containsExactly(open);
		assertThat(ids(TRADES + "?open=false&mode=REAL")).containsExactly(real);
		assertThat(ids(TRADES + "?from=2026-03-03&to=2026-03-04")).containsExactly(real);
		get(TRADES + "?mode=LIVE").exchange().expectStatus().isBadRequest();
	}

	// BE-8.64 summary

	@Test
	void theSummaryIsPerCurrencyDefaultsToPaperAndNeverReachesFinance() {
		get(SUMMARY).exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.mode").isEqualTo("PAPER")
			.jsonPath("$.currencies.length()").isEqualTo(0)
			.jsonPath("$.disclaimer").value(text -> assertThat(text.toString()).contains("not investment advice"));
		createTrade(trade("PAPER", "LONG", "2026-03-02", "2026-03-03", "100", "110", "1", "95", "EUR"));
		createTrade(trade("PAPER", "SHORT", "2026-03-04", "2026-03-05", "100", "104", "1", "102", "EUR"));
		createTrade(trade("PAPER", "LONG", "2026-03-06", null, "100", null, "1", null, "EUR"));
		createTrade(trade("PAPER", "LONG", "2026-03-06", "2026-03-07", "10", "12", "3", null, "USD"));
		createTrade(trade("REAL", "LONG", "2026-03-06", "2026-03-07", "10", "5", "3", null, "EUR"));

		get(SUMMARY).exchange()
			.expectStatus().isOk()
			.expectBody().json("""
					{ "mode": "PAPER", "from": null, "to": null, "currencies": [
					  { "currency": "EUR", "closedTrades": 2, "wins": 1, "losses": 1, "winRatePercent": "50.00",
					    "totalResult": { "amount": "6.00", "currency": "EUR" },
					    "averageResult": { "amount": "3.00", "currency": "EUR" }, "averageRMultiple": "0.00",
					    "openTrades": 1 },
					  { "currency": "USD", "closedTrades": 1, "wins": 1, "losses": 0, "winRatePercent": "100.00",
					    "totalResult": { "amount": "6.00", "currency": "USD" }, "averageRMultiple": null,
					    "openTrades": 0 } ] }""");
		get(SUMMARY + "?mode=REAL").exchange()
			.expectBody().json("""
					{ "mode": "REAL", "currencies": [ { "currency": "EUR", "losses": 1,
					  "totalResult": { "amount": "-15.00", "currency": "EUR" } } ] }""");
		get(SUMMARY + "?from=2026-03-03&to=2026-03-05").exchange()
			.expectBody().json("""
					{ "from": "2026-03-03", "to": "2026-03-05", "currencies": [ { "currency": "EUR",
					  "closedTrades": 1, "losses": 1, "openTrades": 0 } ] }""");
		get(SUMMARY + "?from=2026-03-05&to=2026-03-03").exchange().expectStatus().isBadRequest();
		assertThat(jdbc.queryForObject("select count(*) from atlas.finance_goal_impact where owner_id = ?",
				Integer.class, ownerId())).isZero();
	}

	// BE-8.65 risk reviews

	@Test
	void riskReviewsAreRecordedSortedAndValidated() {
		String march = createReview(review("2026-03-31", "2026-03-01", "2026-03-31", true, "1.5"));
		String april = createReview(review("2026-04-30", "2026-04-01", "2026-04-30", false, null));
		get(REVIEW, march).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("""
					{ "reviewedOn": "2026-03-31", "periodFrom": "2026-03-01", "periodTo": "2026-03-31",
					  "rulesFollowed": true, "maxRiskPerTradePercent": "1.50", "notes": null, "version": 0 }""");
		assertThat(ids(REVIEWS)).containsExactly(april, march);
		put(REVIEW, march).header(IF_MATCH, ifMatch(0))
			.body(review("2026-04-01", "2026-03-01", "2026-03-31", false, "2"))
			.exchange()
			.expectStatus().isOk()
			.expectBody().json("{ \"rulesFollowed\": false, \"maxRiskPerTradePercent\": \"2.00\", \"version\": 1 }");
		assertFieldError(REVIEWS, review("2026-03-31", "2026-03-31", "2026-03-01", true, null), "periodTo",
				"InvalidRange");
		assertFieldError(REVIEWS, review(FUTURE, "2026-03-01", "2026-03-31", true, null), "reviewedOn",
				"PastOrPresent");
		assertFieldError(REVIEWS, review("2026-03-31", "2026-03-01", "2026-03-31", true, "100.01"),
				"maxRiskPerTradePercent", "DecimalMax");
		assertFieldError(REVIEWS, "{ \"reviewedOn\": \"2026-03-31\", \"periodFrom\": \"2026-03-01\", "
				+ "\"periodTo\": \"2026-03-31\" }", "rulesFollowed", "NotNull");
		delete(REVIEW, april).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isEqualTo(412);
		delete(REVIEW, april).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isNoContent();
		assertThat(ids(REVIEWS)).containsExactly(march);
	}

	// BE-8.66 goal clean-up

	@Test
	void deletingGoalsAndNodesClearsTopicLinks() {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Risk basics");
		String other = createNode(goal, null, "MILESTONE", "Paper trading");
		String first = createTopic(topic("Sizing", goal, milestone));
		String second = createTopic(topic("Journaling", goal, other));

		delete("/api/v1/goals/{g}/nodes/{n}", goal, milestone).header(IF_MATCH, ifMatch(nodeVersion(goal, milestone)))
			.exchange()
			.expectStatus().isNoContent();
		get(TOPIC, first).exchange()
			.expectBody().json("{ \"goalId\": \"%s\", \"nodeId\": null, \"version\": 1 }".formatted(goal));
		get(TOPIC, second).exchange().expectBody().json("{ \"nodeId\": \"%s\", \"version\": 0 }".formatted(other));

		delete("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(goalVersion(goal)))
			.exchange()
			.expectStatus().isNoContent();
		get(TOPIC, first).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 2 }");
		get(TOPIC, second).exchange().expectBody().json("{ \"goalId\": null, \"nodeId\": null, \"version\": 1 }");
	}

	private static String topic(String name, String goalId, String nodeId) {
		return "{ \"name\": \"%s\", \"area\": \"RISK_MANAGEMENT\", \"goalId\": %s, \"nodeId\": %s }".formatted(name,
				quoted(goalId), quoted(nodeId));
	}

	private static String entry(String occurredOn, String kind, String title, Integer minutes, String topicId) {
		return """
				{ "occurredOn": "%s", "kind": "%s", "title": "%s", "studyMinutes": %s, "tradingTopicId": %s }"""
			.formatted(occurredOn, kind, title, minutes, quoted(topicId));
	}

	private static String trade(String mode, String direction, String openedOn, String closedOn, String entry,
			String exit, String quantity, String stop, String currency) {
		return """
				{ "mode": "%s", "instrument": "Index", "direction": "%s", "openedOn": "%s", "closedOn": %s,
				  "entryPrice": "%s", "exitPrice": %s, "quantity": "%s", "stopPrice": %s, "currency": "%s" }"""
			.formatted(mode, direction, openedOn, quoted(closedOn), entry, quoted(exit), quantity, quoted(stop),
					currency);
	}

	private static String review(String reviewedOn, String from, String to, boolean followed, String maxRisk) {
		return """
				{ "reviewedOn": "%s", "periodFrom": "%s", "periodTo": "%s", "rulesFollowed": %s,
				  "maxRiskPerTradePercent": %s }""".formatted(reviewedOn, from, to, followed, quoted(maxRisk));
	}

	private static String quoted(String value) {
		return value == null ? "null" : "\"" + value + "\"";
	}

	private String createTopic(String body) {
		return create(TOPICS, body);
	}

	private String createEntry(String body) {
		return create(JOURNAL, body);
	}

	private String createTrade(String body) {
		return create(TRADES, body);
	}

	private String createReview(String body) {
		return create(REVIEWS, body);
	}

	private String create(String uri, String body) {
		return read(post(uri).body(body).exchange().expectStatus().isCreated()).read("$.id");
	}

	private List<String> ids(String uri) {
		return getJson(uri).read("$.content[*].id");
	}

	private void assertFieldError(String uri, String body, String field, String code) {
		post(uri).body(body).exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

}
