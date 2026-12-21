package dev.myatlas.finance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import com.jayway.jsonpath.DocumentContext;
import org.junit.jupiter.api.Test;

import dev.myatlas.goals.GoalApiTest;

class ScenariosIT extends GoalApiTest {

	private static final String URI = "/api/v1/finance/scenarios";

	private String impact(String goal) {
		return read(post(ImpactsIT.URI).header("Idempotency-Key", randomId()).body(ImpactsIT.rent(goal)).exchange()
			.expectStatus().isCreated()).read("$.id");
	}

	private static String body(String name, String... impactIds) {
		return """
				{ "name": "%s", "assumptionNotes": " Rent stays flat ", "impactIds": [%s] }"""
			.formatted(name, String.join(", ", List.of(impactIds).stream().map(id -> "\"" + id + "\"").toList()));
	}

	@Test
	void createsReadsReplacesAndDeletes() {
		String goal = createGoal();
		String a = impact(goal);
		String b = impact(goal);
		DocumentContext created = read(post(URI).body(body(" Move ", a, b)).exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")
			.expectHeader().value("Location", location -> assertThat(location).contains(URI + "/")));
		String id = created.read("$.id");
		assertThat(created.read("$.name", String.class)).isEqualTo("Move");
		assertThat(created.read("$.assumptionNotes", String.class)).isEqualTo("Rent stays flat");
		assertThat(created.read("$.impactIds", List.class)).containsExactlyElementsOf(
				List.of(a, b).stream().map(UUID::fromString).sorted().map(UUID::toString).toList());

		get(URI + "/{id}", id).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"0\"");
		put(URI + "/{id}", id).body(body("Move", a)).exchange().expectStatus().isEqualTo(428);
		put(URI + "/{id}", id).header(IF_MATCH, ifMatch(0)).body(body("Move later", a)).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody()
			.jsonPath("$.name").isEqualTo("Move later")
			.jsonPath("$.impactIds.length()").isEqualTo(1)
			.jsonPath("$.impactIds[0]").isEqualTo(a);
		put(URI + "/{id}", id).header(IF_MATCH, ifMatch(0)).body(body("Move", a)).exchange()
			.expectStatus().isEqualTo(412);

		delete(URI + "/{id}", id).header(IF_MATCH, ifMatch(1)).exchange().expectStatus().isNoContent();
		get(URI + "/{id}", id).exchange().expectStatus().isNotFound();
		get(ImpactsIT.URI + "/{id}", a).exchange().expectStatus().isOk();
	}

	@Test
	void listsByName() {
		post(URI).body(body("b scenario")).exchange().expectStatus().isCreated();
		post(URI).body(body("A scenario")).exchange().expectStatus().isCreated();
		get(URI).exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.page.totalElements").isEqualTo(2)
			.jsonPath("$.content[0].name").isEqualTo("A scenario")
			.jsonPath("$.content[1].impactIds.length()").isEqualTo(0);
	}

	@Test
	void validatesNamesAndImpacts() {
		String goal = createGoal();
		String a = impact(goal);
		post(URI).body(body(" ")).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("name");
		post(URI).body(body("Move", a, a)).exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].field").isEqualTo("impactIds[1]");
		post(URI).body(body("Move", randomId())).exchange().expectStatus().isNotFound();
		String id = read(post(URI).body(body("Move", a)).exchange().expectStatus().isCreated()).read("$.id");
		post(URI).body(body("MOVE")).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("BUSINESS_RULE_VIOLATED");
		put(URI + "/{id}", id).header(IF_MATCH, ifMatch(0)).body(body("move")).exchange().expectStatus().isOk();
		get(URI + "/{id}", UUID.randomUUID()).exchange().expectStatus().isNotFound();
	}

	@Test
	void deletedImpactsDropOut() {
		String goal = createGoal();
		String a = impact(goal);
		String id = read(post(URI).body(body("Move", a)).exchange().expectStatus().isCreated()).read("$.id");
		delete(ImpactsIT.URI + "/{id}", a).header(IF_MATCH, ifMatch(0)).exchange().expectStatus().isNoContent();
		get(URI + "/{id}", id).exchange()
			.expectBody()
			.jsonPath("$.impactIds.length()").isEqualTo(0)
			.jsonPath("$.version").isEqualTo(0);
		delete("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(goalVersion(goal))).exchange()
			.expectStatus().isNoContent();
		get(URI + "/{id}", id).exchange().expectStatus().isOk();
	}

}
