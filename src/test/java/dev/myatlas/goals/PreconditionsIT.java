package dev.myatlas.goals;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;

/**
 * What optimistic UI updates in {@code atlas} rely on (BE-4.3, API-CONTRACT §7–§8): every stale {@code If-Match}
 * answers {@code 412 VERSION_CONFLICT} with the {@code ETag} a fresh {@code GET} returns, and an idempotent replay
 * returns the original response even after the resource changed.
 */
class PreconditionsIT extends GoalApiTest {

	@Test
	void staleGoalWritesCarryTheCurrentGoalETag() {
		String goal = createGoal();
		String stale = etag("/api/v1/goals/" + goal);
		patch("/api/v1/goals/{g}", goal).header(IF_MATCH, stale).body("{ \"title\": \"Renamed\" }").exchange()
			.expectStatus().isOk();
		String uri = "/api/v1/goals/" + goal;

		assertConflict(patch(uri).header(IF_MATCH, stale).body("{ \"title\": \"Again\" }"), uri);
		assertConflict(post(uri + "/archive").header(IF_MATCH, stale), uri);
		assertConflict(put(uri + "/reward").header(IF_MATCH, stale).body("{ \"description\": \"Trip\" }"), uri);
		assertConflict(delete(uri).header(IF_MATCH, stale), uri);
	}

	@Test
	void aStructuralChangeMakesTheGoalETagStale() {
		String goal = createGoal();
		String uri = "/api/v1/goals/" + goal;
		String before = etag(uri);
		createNode(goal, null, "TASK", "Enrol");

		assertConflict(patch(uri).header(IF_MATCH, before).body("{ \"title\": \"Renamed\" }"), uri);
		assertThat(etag(uri)).isEqualTo(etag(uri + "/tree"));
	}

	@Test
	void staleNodeWritesCarryTheCurrentNodeETag() {
		String goal = createGoal();
		String task = createNode(goal, null, "TASK", "Enrol");
		String uri = "/api/v1/goals/" + goal + "/nodes/" + task;
		String stale = etag(uri);
		patch(uri).header(IF_MATCH, stale).body("{ \"title\": \"Enrol now\" }").exchange().expectStatus().isOk();

		assertConflict(patch(uri).header(IF_MATCH, stale).body("{ \"title\": \"Again\" }"), uri);
		assertConflict(post(uri + "/complete").header(IF_MATCH, stale), uri);
		assertConflict(put(uri + "/reward").header(IF_MATCH, stale).body("{ \"description\": \"Dinner\" }"), uri);
		assertConflict(delete(uri).header(IF_MATCH, stale), uri);
	}

	@Test
	void staleNoteWritesCarryTheCurrentNoteETag() {
		String goal = createGoal();
		String note = read(post("/api/v1/goals/{g}/notes", goal).body("{ \"body\": \"Plan\" }").exchange()
			.expectStatus().isCreated()).read("$.id");
		String uri = "/api/v1/goals/" + goal + "/notes/" + note;
		String stale = etag(uri);
		patch(uri).header(IF_MATCH, stale).body("{ \"body\": \"Better plan\" }").exchange().expectStatus().isOk();

		assertConflict(patch(uri).header(IF_MATCH, stale).body("{ \"body\": \"Again\" }"), uri);
		assertConflict(delete(uri).header(IF_MATCH, stale), uri);
	}

	@Test
	void staleProfileAndAreaWritesCarryTheCurrentETag() {
		String profile = etag("/api/v1/profile");
		String preferences = """
				{ "preferences": { "locale": "de-DE", "timezone": "Europe/Berlin", "currency": "EUR",
				                   "weekStart": "MONDAY", "measurementSystem": "METRIC", "theme": "DARK" } }""";
		put("/api/v1/profile").header(IF_MATCH, profile).body(preferences).exchange().expectStatus().isOk();
		assertConflict(put("/api/v1/profile").header(IF_MATCH, profile).body(preferences), "/api/v1/profile");

		String area = "/api/v1/ikigai/areas/HEALTH";
		patch(area).header(IF_MATCH, ifMatch(0)).body("{ \"hidden\": true }").exchange().expectStatus().isOk();
		List<Integer> versions = getJson("/api/v1/ikigai/areas").read("$[?(@.key == 'HEALTH')].version");
		patch(area).header(IF_MATCH, ifMatch(0)).body("{ \"hidden\": false }").exchange()
			.expectStatus().isEqualTo(412)
			.expectHeader().valueEquals(HttpHeaders.ETAG, ifMatch(versions.getFirst()))
			.expectBody().jsonPath("$.code").isEqualTo("VERSION_CONFLICT");
	}

	@Test
	void aReplayedCreateReturnsTheOriginalResponseAfterTheGoalChanged() {
		String key = UUID.randomUUID().toString();
		String body = "{ \"title\": \"Master's degree\", \"primaryAreaKey\": \"CAREER\" }";
		EntityExchangeResult<String> first = post("/api/v1/goals").header("Idempotency-Key", key).body(body)
			.exchange()
			.expectStatus().isCreated()
			.expectBody(String.class)
			.returnResult();
		String location = first.getResponseHeaders().getFirst(HttpHeaders.LOCATION);
		assertThat(location).endsWith("/api/v1/goals/" + read(first.getResponseBody()).read("$.id", String.class));
		String goal = read(first.getResponseBody()).read("$.id");
		patch("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(0)).body("{ \"title\": \"Renamed\" }").exchange()
			.expectStatus().isOk();

		DocumentContext replay = read(post("/api/v1/goals").header("Idempotency-Key", key).body(body).exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals(HttpHeaders.LOCATION, location)
			.expectHeader().valueEquals(HttpHeaders.ETAG, ifMatch(0)));
		assertThat(replay.read("$.id", String.class)).isEqualTo(goal);
		assertThat(replay.read("$.title", String.class)).isEqualTo("Master's degree");
		assertThat(getJson("/api/v1/goals/{g}", goal).read("$.title", String.class)).isEqualTo("Renamed");
		assertThat(jdbc.queryForObject("select count(*) from atlas.goal where owner_id = ?", Integer.class,
				ownerId())).isEqualTo(1);
	}

	@Test
	void aReplayedCompletionReturnsTheOriginalResponseAndDoesNotCompleteAgain() {
		String goal = createGoal();
		String task = createNode(goal, null, "TASK", "Enrol");
		String uri = "/api/v1/goals/" + goal + "/nodes/" + task;
		String key = UUID.randomUUID().toString();
		String before = etag(uri);
		DocumentContext completed = read(post(uri + "/complete").header(IF_MATCH, before)
			.header("Idempotency-Key", key)
			.exchange()
			.expectStatus().isOk());
		String completedEtag = ifMatch(completed.read("$.version", Long.class));
		post(uri + "/reopen").header(IF_MATCH, completedEtag).exchange().expectStatus().isOk();

		DocumentContext replay = read(post(uri + "/complete").header(IF_MATCH, before)
			.header("Idempotency-Key", key)
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals(HttpHeaders.ETAG, completedEtag));
		assertThat(replay.read("$.status", String.class)).isEqualTo("COMPLETED");
		assertThat(replay.read("$.version", Long.class)).isEqualTo(completed.read("$.version", Long.class));
		assertThat(getJson(uri).read("$.status", String.class)).isNotEqualTo("COMPLETED");
	}

	private String etag(String uri) {
		return get(uri).exchange()
			.expectStatus().isOk()
			.expectBody(String.class)
			.returnResult()
			.getResponseHeaders()
			.getETag();
	}

	private void assertConflict(RestTestClient.RequestHeadersSpec<?> request, String resource) {
		String etag = request.exchange()
			.expectStatus().isEqualTo(412)
			.expectHeader().contentType("application/problem+json")
			.expectBody(String.class)
			.consumeWith(result -> assertThat(read(result.getResponseBody()).read("$.code", String.class))
				.isEqualTo("VERSION_CONFLICT"))
			.returnResult()
			.getResponseHeaders()
			.getETag();
		assertThat(etag).as("412 ETag of %s", resource).isNotNull().isEqualTo(etag(resource));
	}

	private static DocumentContext read(String json) {
		return JsonPath.parse(json);
	}

}
