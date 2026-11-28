package dev.myatlas.goals;

import java.util.UUID;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;

import dev.myatlas.ApiIntegrationTest;

/** Helpers for the goals API tests. */
public abstract class GoalApiTest extends ApiIntegrationTest {

	protected String createGoal(String body) {
		return read(post("/api/v1/goals").body(body).exchange().expectStatus().isCreated()).read("$.id");
	}

	protected String createGoal() {
		return createGoal("{ \"title\": \"Master's degree\", \"primaryAreaKey\": \"CAREER\", \"status\": \"ACTIVE\" }");
	}

	protected String createNode(String goalId, String parentId, String type, String title) {
		String parent = parentId == null ? "null" : "\"" + parentId + "\"";
		return read(post("/api/v1/goals/{g}/nodes", goalId).body("""
				{ "parentId": %s, "nodeType": "%s", "title": "%s" }""".formatted(parent, type, title))
			.exchange()
			.expectStatus().isCreated()).read("$.id");
	}

	protected String createNode(String goalId, String body) {
		return read(post("/api/v1/goals/{g}/nodes", goalId).body(body).exchange().expectStatus().isCreated())
			.read("$.id");
	}

	protected DocumentContext getJson(String uri, Object... vars) {
		return read(get(uri, vars).exchange().expectStatus().isOk());
	}

	protected long goalVersion(String goalId) {
		return ((Number) getJson("/api/v1/goals/{g}", goalId).read("$.version")).longValue();
	}

	protected long nodeVersion(String goalId, String nodeId) {
		return ((Number) getJson("/api/v1/goals/{g}/nodes/{n}", goalId, nodeId).read("$.version")).longValue();
	}

	protected static DocumentContext read(org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec spec) {
		return JsonPath.parse(spec.expectBody(String.class).returnResult().getResponseBody());
	}

	protected static String randomId() {
		return UUID.randomUUID().toString();
	}

}
