package dev.myatlas.capacity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

import dev.myatlas.goals.GoalApiTest;

/** Capacity API (API-CONTRACT §9.9, BE-6.10…BE-6.13). */
class CapacityIT extends GoalApiTest {

	private static final String AVAILABILITY = "/api/v1/capacity/availability";

	private static final String WEEKDAYS = """
			{ "MONDAY": 120, "TUESDAY": 120, "WEDNESDAY": 60, "THURSDAY": 120, "FRIDAY": 0, "SATURDAY": 240,
			  "SUNDAY": 0 }""";

	// BE-6.10 availability

	@Test
	void availabilityIsEmptyWithVersionZeroBeforeTheFirstWrite() {
		get(AVAILABILITY).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectBody().json("{ \"entries\": [], \"version\": 0 }");
	}

	@Test
	void putReplacesAllEntries() {
		DocumentContext first = read(put(AVAILABILITY).header(IF_MATCH, ifMatch(0)).body("""
				{ "entries": [
				  { "effectiveFrom": "2027-01-04", "mode": "WEEKLY_TOTAL", "totalMinutes": 600 },
				  { "effectiveFrom": "2026-11-02", "mode": "PER_WEEKDAY", "weekdayMinutes": %s } ] }"""
			.formatted(WEEKDAYS)).exchange().expectStatus().isOk().expectHeader().valueEquals("ETag", "\"1\""));
		assertThat(first.read("$.version", Integer.class)).isOne();
		assertThat(first.<List<String>>read("$.entries[*].effectiveFrom")).containsExactly("2026-11-02",
				"2027-01-04");
		assertThat(first.<Map<String, Integer>>read("$.entries[0].weekdayMinutes")).containsEntry("MONDAY", 120)
			.containsEntry("SATURDAY", 240)
			.hasSize(7);
		assertThat((Object) first.read("$.entries[0].totalMinutes")).isNull();
		assertThat(first.read("$.entries[1].totalMinutes", Integer.class)).isEqualTo(600);
		assertThat((Object) first.read("$.entries[1].weekdayMinutes")).isNull();

		put(AVAILABILITY).header(IF_MATCH, ifMatch(1)).body("""
				{ "entries": [ { "effectiveFrom": "2026-11-02", "mode": "WEEKLY_TOTAL", "totalMinutes": 300 } ] }""")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"2\"");
		DocumentContext replaced = getJson(AVAILABILITY);
		assertThat(replaced.<List<String>>read("$.entries[*].effectiveFrom")).containsExactly("2026-11-02");
		assertThat(replaced.read("$.entries[0].totalMinutes", Integer.class)).isEqualTo(300);
		assertThat(replaced.read("$.version", Integer.class)).isEqualTo(2);

		put(AVAILABILITY).header(IF_MATCH, ifMatch(2)).body("{ \"entries\": [] }").exchange().expectStatus().isOk();
		assertThat(getJson(AVAILABILITY).<List<Object>>read("$.entries")).isEmpty();
	}

	@Test
	void putRequiresTheCurrentVersion() {
		String body = "{ \"entries\": [] }";
		put(AVAILABILITY).body(body).exchange()
			.expectStatus().isEqualTo(428)
			.expectBody().jsonPath("$.code").isEqualTo("PRECONDITION_REQUIRED");
		put(AVAILABILITY).header(IF_MATCH, ifMatch(3)).body(body).exchange()
			.expectStatus().isEqualTo(412)
			.expectHeader().valueEquals("ETag", "\"0\"");
		put(AVAILABILITY).header(IF_MATCH, ifMatch(0)).body(body).exchange().expectStatus().isOk();
		put(AVAILABILITY).header(IF_MATCH, ifMatch(0)).body(body).exchange()
			.expectStatus().isEqualTo(412)
			.expectHeader().valueEquals("ETag", "\"1\"");
	}

	@Test
	void putValidatesEntries() {
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "WEEKLY_TOTAL", "totalMinutes": 600 },
				  { "effectiveFrom": "2026-11-02", "mode": "WEEKLY_TOTAL", "totalMinutes": 300 } ]""",
				"entries[1].effectiveFrom", "Unique");
		assertAvailabilityRejected("[ { \"effectiveFrom\": \"2026-11-02\", \"mode\": \"WEEKLY_TOTAL\" } ]",
				"entries[0].totalMinutes", "NotNull");
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "WEEKLY_TOTAL", "totalMinutes": 10081 } ]""",
				"entries[0].totalMinutes", "Max");
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "WEEKLY_TOTAL", "totalMinutes": 60,
				    "weekdayMinutes": %s } ]""".formatted(WEEKDAYS), "entries[0].weekdayMinutes", "Null");
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "PER_WEEKDAY", "totalMinutes": 60, "weekdayMinutes": %s } ]"""
			.formatted(WEEKDAYS), "entries[0].totalMinutes", "Null");
		assertAvailabilityRejected("[ { \"effectiveFrom\": \"2026-11-02\", \"mode\": \"PER_WEEKDAY\" } ]",
				"entries[0].weekdayMinutes", "NotNull");
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "PER_WEEKDAY", "weekdayMinutes": { "MONDAY": 60 } } ]""",
				"entries[0].weekdayMinutes.TUESDAY", "NotNull");
		assertAvailabilityRejected("""
				[ { "effectiveFrom": "2026-11-02", "mode": "PER_WEEKDAY", "weekdayMinutes": %s } ]"""
			.formatted(WEEKDAYS.replace("\"SUNDAY\": 0", "\"SUNDAY\": 1441")), "entries[0].weekdayMinutes.SUNDAY",
				"Range");
		assertAvailabilityRejected("[ { \"mode\": \"WEEKLY_TOTAL\", \"totalMinutes\": 60 } ]",
				"entries[0].effectiveFrom", "NotNull");
		String tooMany = String.join(",", IntStream.range(0, 51)
			.mapToObj(i -> "{ \"effectiveFrom\": \"%s\", \"mode\": \"WEEKLY_TOTAL\", \"totalMinutes\": 60 }"
				.formatted(LocalDate.of(2026, 1, 5).plusWeeks(i)))
			.toList());
		assertAvailabilityRejected("[" + tooMany + "]", "entries", "Size");
		put(AVAILABILITY).header(IF_MATCH, ifMatch(0)).body("{}").exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("entries");
		assertThat(getJson(AVAILABILITY).read("$.version", Integer.class)).isZero();
	}

	private void assertAvailabilityRejected(String entries, String field, String code) {
		put(AVAILABILITY).header(IF_MATCH, ifMatch(0)).body("{ \"entries\": " + entries + " }").exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
			.jsonPath("$.errors[0].field").isEqualTo(field)
			.jsonPath("$.errors[0].code").isEqualTo(code);
	}

}
