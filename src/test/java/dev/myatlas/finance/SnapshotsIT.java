package dev.myatlas.finance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.jayway.jsonpath.DocumentContext;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import dev.myatlas.goals.GoalApiTest;

/** Projection snapshots: stored results with their provenance and the retention of 12 (BE-6.06). */
class SnapshotsIT extends GoalApiTest {

	private static final String URI = "/api/v1/finance/projection-snapshots";

	private static final String BASELINE = """
			{ "incomeSources": [
			    { "name": "Salary", "kind": "EMPLOYMENT", "money": { "amount": "3000", "currency": "EUR" },
			      "frequency": "MONTHLY", "basis": "NET", "effectiveFrom": "2026-01-01" } ],
			  "expenses": [], "savingPositions": [] }""";

	private String create(String body) {
		return read(post(URI).body(body).exchange().expectStatus().isCreated()).read("$.id");
	}

	private String scenario(String name, String impactId) {
		return read(post("/api/v1/finance/scenarios")
			.body("{ \"name\": \"" + name + "\", \"impactIds\": [\"" + impactId + "\"] }")
			.exchange()
			.expectStatus()
			.isCreated()).read("$.id");
	}

	@Test
	void storesTheProjectionWithItsProvenance() {
		put("/api/v1/finance/baseline").header(IF_MATCH, ifMatch(0)).body(BASELINE).exchange().expectStatus().isOk();
		String goal = createGoal();
		read(post(ImpactsIT.URI).header("Idempotency-Key", randomId())
			.body(ImpactsIT.rent(goal))
			.exchange()
			.expectStatus()
			.isCreated());

		var created = post(URI).body("{ \"from\": \"2027-01\", \"months\": 6, \"label\": \"  Before the move \" }")
			.exchange()
			.expectStatus()
			.isCreated();
		DocumentContext body = read(created);
		String id = body.read("$.id");
		created.expectHeader().value(HttpHeaders.LOCATION, location -> assertThat(location).endsWith(URI + "/" + id));
		assertThat(body.read("$.label", String.class)).isEqualTo("Before the move");
		assertThat(body.read("$.from", String.class)).isEqualTo("2027-01");
		assertThat(body.read("$.months", Integer.class)).isEqualTo(6);
		assertThat(body.read("$.calculationVersion", String.class)).isEqualTo("1");
		assertThat(body.read("$.scenarioId", Object.class)).isNull();
		assertThat(body.read("$.generatedAt", String.class)).isNotBlank();
		assertThat(body.read("$.projection.currencies[0].months.length()", Integer.class)).isEqualTo(6);

		// Later baseline changes do not alter the stored result.
		put("/api/v1/finance/baseline").header(IF_MATCH, ifMatch(1)).body(BASELINE.replace("3000", "3500"))
			.exchange()
			.expectStatus()
			.isOk();
		DocumentContext stored = read(get(URI + "/" + id).exchange().expectStatus().isOk());
		assertThat(stored.read("$.projection.baselineVersion", Integer.class)).isEqualTo(1);
		assertThat(stored.read("$.projection.from", String.class)).isEqualTo("2027-01");
		assertThat(stored.read("$.projection.currencies[0].months[0].figures.income.amount", String.class))
			.isEqualTo("3000.00");
		assertThat(stored.read("$.projection.inputs.length()", Integer.class))
			.isEqualTo(body.read("$.projection.inputs.length()", Integer.class));
		assertThat(stored.read("$.projection.assumptions", List.class))
			.isEqualTo(body.read("$.projection.assumptions", List.class));
		assertThat(stored.read("$.projection.currencies", Object.class))
			.isEqualTo(body.read("$.projection.currencies", Object.class));

		DocumentContext list = read(get(URI).exchange().expectStatus().isOk());
		assertThat(list.read("$.page.totalElements", Integer.class)).isEqualTo(1);
		assertThat(list.read("$.content[0].id", String.class)).isEqualTo(id);
		assertThat(list.read("$.content[0].projection", Object.class)).isNull();

		delete(URI + "/" + id).exchange().expectStatus().isNoContent();
		get(URI + "/" + id).exchange().expectStatus().isNotFound();
		delete(URI + "/" + id).exchange().expectStatus().isNotFound();
	}

	@Test
	void keepsTheScenarioNameWhenTheScenarioIsDeleted() {
		String goal = createGoal();
		String impact = read(post(ImpactsIT.URI).header("Idempotency-Key", randomId())
			.body(ImpactsIT.rent(goal))
			.exchange()
			.expectStatus()
			.isCreated()).read("$.id");
		String scenario = scenario("Move", impact);
		String withScenario = create("{ \"scenarioId\": \"" + scenario + "\" }");
		String without = create("{}");

		DocumentContext filtered = read(get(URI + "?scenarioId=" + scenario).exchange().expectStatus().isOk());
		assertThat(filtered.read("$.content[*].id", List.class)).containsExactly(withScenario);
		assertThat(read(get(URI).exchange().expectStatus().isOk()).read("$.content[*].id", List.class))
			.containsExactly(without, withScenario);

		delete("/api/v1/finance/scenarios/" + scenario).header(IF_MATCH, ifMatch(0))
			.exchange()
			.expectStatus()
			.isNoContent();
		DocumentContext stored = read(get(URI + "/" + withScenario).exchange().expectStatus().isOk());
		assertThat(stored.read("$.scenarioId", Object.class)).isNull();
		assertThat(stored.read("$.scenarioName", String.class)).isEqualTo("Move");
		assertThat(stored.read("$.projection.scenario.name", String.class)).isEqualTo("Move");
	}

	@Test
	void keepsTheLatestTwelvePerScenario() {
		String goal = createGoal();
		String impact = read(post(ImpactsIT.URI).header("Idempotency-Key", randomId())
			.body(ImpactsIT.rent(goal))
			.exchange()
			.expectStatus()
			.isCreated()).read("$.id");
		String scenario = scenario("Study", impact);
		String other = create("{ \"scenarioId\": \"" + scenario + "\" }");
		List<String> ids = new ArrayList<>();
		for (int i = 0; i < 13; i++) {
			ids.add(create("{ \"label\": \"Run " + i + "\" }"));
		}

		DocumentContext list = read(get(URI + "?size=50").exchange().expectStatus().isOk());
		assertThat(list.read("$.page.totalElements", Integer.class)).isEqualTo(13);
		List<String> kept = list.read("$.content[*].id");
		assertThat(kept).doesNotContain(ids.get(0)).contains(other).containsAll(ids.subList(1, 13));
		assertThat(kept.get(0)).isEqualTo(ids.get(12));
		get(URI + "/" + ids.get(0)).exchange().expectStatus().isNotFound();
	}

	@Test
	void validatesTheParameters() {
		post(URI).body("{ \"months\": 0 }").exchange().expectStatus().isBadRequest();
		post(URI).body("{ \"from\": \"2027-13\" }").exchange().expectStatus().isBadRequest();
		post(URI).body("{ \"label\": \"" + "x".repeat(201) + "\" }").exchange().expectStatus().isBadRequest();
		post(URI).body("{ \"scenarioId\": \"" + UUID.randomUUID() + "\" }").exchange().expectStatus().isNotFound();
		get(URI + "/" + UUID.randomUUID()).exchange().expectStatus().isNotFound();
		assertThat(read(get(URI).exchange().expectStatus().isOk()).read("$.page.totalElements", Integer.class))
			.isZero();
	}

}
