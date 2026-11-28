package dev.myatlas.goals;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

class NodesIT extends GoalApiTest {

	private String node(String goal, String node) {
		return "/api/v1/goals/" + goal + "/nodes/" + node;
	}

	@Test
	void createBuildsTheTreeAndIncrementsTheGoalVersion() {
		String goal = createGoal();
		String m1 = createNode(goal, null, "MILESTONE", "Semester 1");
		createNode(goal, m1, "TASK", "Enrol");
		createNode(goal, m1, "TASK", "Exams");
		String m2 = createNode(goal, null, "CHECKPOINT", "Thesis");

		DocumentContext tree = read(get("/api/v1/goals/{g}/tree", goal).exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"4\""));
		assertThat(tree.read("$.goalId", String.class)).isEqualTo(goal);
		assertThat(tree.read("$.goalVersion", Integer.class)).isEqualTo(4);
		assertThat(tree.read("$.nodes[*].title", List.class)).containsExactly("Semester 1", "Enrol", "Exams",
				"Thesis");
		assertThat(tree.read("$.nodes[*].sortOrder", List.class)).containsExactly(0, 0, 1, 1);
		assertThat(tree.read("$.nodes[0].childCount", Integer.class)).isEqualTo(2);
		assertThat(tree.read("$.nodes[0].status", String.class)).isEqualTo("NOT_STARTED");
		assertThat(tree.read("$.nodes[0].availability.state", String.class)).isEqualTo("AVAILABLE");
		assertThat(tree.read("$.nodes[1].parentId", String.class)).isEqualTo(m1);
		assertThat(tree.read("$.nodes[3].id", String.class)).isEqualTo(m2);
		assertThat(getJson("/api/v1/goals/{g}", goal).read("$.nextAvailableNode.id", String.class)).isEqualTo(m1);

		post("/api/v1/goals/{g}/nodes", goal).body("""
				{ "parentId": "%s", "nodeType": "TASK", "title": "X" }""".formatted(randomId())).exchange()
			.expectStatus().isNotFound();
		post("/api/v1/goals/{g}/nodes", goal).body("""
				{ "nodeType": "TASK", "title": "X", "startDate": { "date": "2028-01-01", "precision": "DAY" },
				  "dueDate": { "date": "2027-01-01", "precision": "DAY" } }""").exchange()
			.expectStatus().isEqualTo(422);
		post("/api/v1/goals/{g}/nodes", goal).body("{ \"title\": \"X\" }").exchange()
			.expectStatus().isBadRequest();
	}

	@Test
	void waypointStatusFollowsItsSteps() {
		String goal = createGoal();
		String m1 = createNode(goal, null, "MILESTONE", "Semester 1");
		String t1 = createNode(goal, m1, "TASK", "Enrol");
		String t2 = createNode(goal, m1, "TASK", "Exams");

		post(node(goal, m1) + "/complete").exchange()
			.expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("INVALID_STATUS_TRANSITION");

		post(node(goal, t1) + "/complete").exchange().expectStatus().isOk()
			.expectBody().jsonPath("$.status").isEqualTo("COMPLETED").jsonPath("$.completedAt").isNotEmpty();
		assertThat(getJson(node(goal, m1)).read("$.status", String.class)).isEqualTo("IN_PROGRESS");
		patch(node(goal, m1)).header(IF_MATCH, ifMatch(nodeVersion(goal, m1)))
			.body("{ \"status\": \"NOT_STARTED\" }")
			.exchange()
			.expectStatus().isEqualTo(409);

		post(node(goal, t2) + "/complete").exchange().expectStatus().isOk();
		DocumentContext detail = getJson("/api/v1/goals/{g}", goal);
		assertThat(detail.read("$.achievedWaypoints", Integer.class)).isEqualTo(1);
		assertThat(detail.read("$.progress.percent", String.class)).isEqualTo("100.0");
		assertThat(getJson(node(goal, m1)).read("$.status", String.class)).isEqualTo("COMPLETED");

		post(node(goal, t2) + "/reopen").exchange().expectStatus().isOk()
			.expectBody().jsonPath("$.status").isEqualTo("IN_PROGRESS");
		assertThat(getJson(node(goal, m1)).read("$.status", String.class)).isEqualTo("IN_PROGRESS");
		post(node(goal, t2) + "/reopen").exchange().expectStatus().isEqualTo(409);

		DocumentContext history = getJson("/api/v1/goals/{g}/history", goal);
		assertThat(history.read("$.content[?(@.system == true)].changeType", List.class)).isNotEmpty();
	}

	@Test
	void completeIsIdempotent() {
		String goal = createGoal();
		String t1 = createNode(goal, null, "TASK", "Enrol");
		long version = nodeVersion(goal, t1);
		post(node(goal, t1) + "/complete").header(IF_MATCH, ifMatch(version + 3)).exchange()
			.expectStatus().isEqualTo(412);
		String key = UUID.randomUUID().toString();
		DocumentContext first = read(post(node(goal, t1) + "/complete").header(IF_MATCH, ifMatch(version))
			.header("Idempotency-Key", key)
			.exchange()
			.expectStatus().isOk());
		DocumentContext replay = read(post(node(goal, t1) + "/complete").header(IF_MATCH, ifMatch(version))
			.header("Idempotency-Key", key)
			.exchange()
			.expectStatus().isOk());
		assertThat(replay.read("$.version", Integer.class)).isEqualTo(first.read("$.version", Integer.class));
		post(node(goal, t1) + "/complete").header(IF_MATCH, ifMatch(version)).exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.status").isEqualTo("COMPLETED");
		String other = createNode(goal, null, "TASK", "Other");
		post(node(goal, other) + "/complete").header("Idempotency-Key", key).exchange()
			.expectStatus().isEqualTo(422);
	}

	@Test
	void rewardsAreEarnedRedeemedAndReverted() {
		String goal = createGoal();
		String t1 = createNode(goal, null, "TASK", "Enrol");
		String t2 = createNode(goal, null, "TASK", "Exams");

		put(node(goal, t1) + "/reward").body("{ \"description\": \"Dinner\" }").exchange()
			.expectStatus().isEqualTo(428);
		put(node(goal, t1) + "/reward").header(IF_MATCH, ifMatch(nodeVersion(goal, t1)))
			.body("{ \"description\": \" Dinner \" }")
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.description").isEqualTo("Dinner").jsonPath("$.status").isEqualTo("PLANNED");
		post(node(goal, t1) + "/reward/redeem").exchange()
			.expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("REWARD_NOT_EARNED");

		post(node(goal, t1) + "/complete").exchange().expectStatus().isOk()
			.expectBody().jsonPath("$.reward.status").isEqualTo("EARNED");
		post(node(goal, t1) + "/reward/redeem").exchange().expectStatus().isOk()
			.expectBody().jsonPath("$.status").isEqualTo("REDEEMED").jsonPath("$.redeemedAt").isNotEmpty();
		post(node(goal, t1) + "/reopen").exchange().expectStatus().isOk()
			.expectBody().jsonPath("$.reward.status").isEqualTo("REDEEMED");

		post(node(goal, t2) + "/complete").exchange().expectStatus().isOk();
		put(node(goal, t2) + "/reward").header(IF_MATCH, ifMatch(nodeVersion(goal, t2)))
			.body("{ \"description\": \"Trip\" }")
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.status").isEqualTo("EARNED");
		post(node(goal, t2) + "/reopen").exchange().expectStatus().isOk()
			.expectBody().jsonPath("$.reward.status").isEqualTo("PLANNED");
		delete(node(goal, t2) + "/reward").header(IF_MATCH, ifMatch(nodeVersion(goal, t2))).exchange()
			.expectStatus().isNoContent();
		assertThat((Object) getJson(node(goal, t2)).read("$.reward")).isNull();

		long goalVersion = goalVersion(goal);
		put("/api/v1/goals/{g}/reward", goal).header(IF_MATCH, ifMatch(goalVersion))
			.body("{ \"description\": \"Party\" }")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", ifMatch(goalVersion + 1));
		DocumentContext detail = getJson("/api/v1/goals/{g}", goal);
		assertThat(detail.read("$.reward.description", String.class)).isEqualTo("Party");
		assertThat(detail.read("$.reward.status", String.class)).isEqualTo("PLANNED");
		delete("/api/v1/goals/{g}/reward", goal).header(IF_MATCH, ifMatch(goalVersion + 1)).exchange()
			.expectStatus().isNoContent();
		delete("/api/v1/goals/{g}/reward", goal).header(IF_MATCH, ifMatch(goalVersion + 2)).exchange()
			.expectStatus().isNotFound();
	}

	@Test
	void dependenciesLockNodesUntilOverridden() {
		String goal = createGoal();
		String a = createNode(goal, null, "TASK", "Admission");
		String b = createNode(goal, null, "TASK", "Semester");
		String dependency = read(post("/api/v1/goals/{g}/dependencies", goal).body("""
				{ "prerequisiteNodeId": "%s", "dependentNodeId": "%s" }""".formatted(a, b))
			.exchange()
			.expectStatus().isCreated()).read("$.id");
		post("/api/v1/goals/{g}/dependencies", goal).body("""
				{ "prerequisiteNodeId": "%s", "dependentNodeId": "%s" }""".formatted(a, b)).exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.id").isEqualTo(dependency);
		post("/api/v1/goals/{g}/dependencies", goal).body("""
				{ "prerequisiteNodeId": "%s", "dependentNodeId": "%s" }""".formatted(b, a)).exchange()
			.expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("DEPENDENCY_CYCLE");
		post("/api/v1/goals/{g}/dependencies", goal).body("""
				{ "prerequisiteNodeId": "%s", "dependentNodeId": "%s" }""".formatted(a, a)).exchange()
			.expectStatus().isEqualTo(409);
		String otherGoal = createGoal();
		String foreign = createNode(otherGoal, null, "TASK", "Foreign");
		post("/api/v1/goals/{g}/dependencies", goal).body("""
				{ "prerequisiteNodeId": "%s", "dependentNodeId": "%s" }""".formatted(foreign, b)).exchange()
			.expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("CROSS_GOAL_DEPENDENCY");

		assertThat(getJson("/api/v1/goals/{g}/dependencies?page=0&size=100", goal).read("$[*].id", List.class))
			.containsExactly(dependency);
		DocumentContext locked = getJson(node(goal, b));
		assertThat(locked.read("$.availability.state", String.class)).isEqualTo("LOCKED");
		assertThat(locked.read("$.availability.reasons[0].prerequisiteNodeId", String.class)).isEqualTo(a);
		post(node(goal, b) + "/complete").exchange()
			.expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("NODE_LOCKED");

		post(node(goal, b) + "/lock-override").body("{ \"reason\": \"Admitted by e-mail\" }").exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.availability.state").isEqualTo("OVERRIDDEN")
			.jsonPath("$.availability.override.reason").isEqualTo("Admitted by e-mail");
		post(node(goal, b) + "/lock-override").body("{ \"reason\": \"Really\" }").exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.availability.override.reason").isEqualTo("Really");
		delete(node(goal, b) + "/lock-override").exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.availability.state").isEqualTo("LOCKED");

		String c = createNode(goal, null, "TASK", "Visa");
		post("/api/v1/goals/{g}/dependencies", goal).body("""
				{ "prerequisiteNodeId": "%s", "dependentNodeId": "%s" }""".formatted(c, b)).exchange()
			.expectStatus().isCreated();
		patch(node(goal, b) + "/unlock-condition").body("{ \"unlockCondition\": \"ANY\" }").exchange()
			.expectStatus().isOk();
		post(node(goal, c) + "/complete").exchange().expectStatus().isOk();
		assertThat(getJson(node(goal, b)).read("$.availability.state", String.class)).isEqualTo("AVAILABLE");

		delete("/api/v1/goals/{g}/dependencies/{d}", goal, dependency).exchange().expectStatus().isNoContent();
		delete("/api/v1/goals/{g}/dependencies/{d}", goal, dependency).exchange().expectStatus().isNotFound();
		assertThat(getJson("/api/v1/goals/{g}/history", goal).read("$.content[*].changeType", List.class))
			.contains("DEPENDENCY_ADDED", "DEPENDENCY_REMOVED", "LOCK_OVERRIDDEN", "LOCK_OVERRIDE_REVOKED");
	}

	@Test
	void patchMovesAndReordersNodes() {
		String goal = createGoal();
		String m1 = createNode(goal, null, "MILESTONE", "M1");
		String a = createNode(goal, m1, "TASK", "A");
		String b = createNode(goal, m1, "TASK", "B");
		String c = createNode(goal, m1, "TASK", "C");
		String m2 = createNode(goal, null, "MILESTONE", "M2");

		patch(node(goal, c)).header(IF_MATCH, ifMatch(nodeVersion(goal, c))).body("{ \"sortOrder\": 0 }").exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.sortOrder").isEqualTo(0);
		assertThat(getJson("/api/v1/goals/{g}/tree", goal).read("$.nodes[*].title", List.class))
			.containsExactly("M1", "C", "A", "B", "M2");

		patch(node(goal, a)).header(IF_MATCH, ifMatch(nodeVersion(goal, a)))
			.body("{ \"parentId\": \"%s\", \"title\": \"A2\" }".formatted(m2))
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.parentId").isEqualTo(m2).jsonPath("$.title").isEqualTo("A2");
		DocumentContext tree = getJson("/api/v1/goals/{g}/tree", goal);
		assertThat(tree.read("$.nodes[*].title", List.class)).containsExactly("M1", "C", "B", "M2", "A2");
		assertThat(tree.read("$.nodes[*].sortOrder", List.class)).containsExactly(0, 0, 1, 1, 0);

		patch(node(goal, m1)).header(IF_MATCH, ifMatch(nodeVersion(goal, m1)))
			.body("{ \"parentId\": \"%s\" }".formatted(b))
			.exchange()
			.expectStatus().isEqualTo(422);
		patch(node(goal, b)).header(IF_MATCH, ifMatch(nodeVersion(goal, b))).body("{ \"parentId\": null }")
			.exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.sortOrder").isEqualTo(2);
		patch(node(goal, b)).header(IF_MATCH, ifMatch(nodeVersion(goal, b))).body("{ \"title\": \" \" }").exchange()
			.expectStatus().isBadRequest();
		patch(node(goal, b)).body("{ \"title\": \"B\" }").exchange().expectStatus().isEqualTo(428);
	}

	@Test
	void deleteNeedsCascadeForSubtrees() {
		String goal = createGoal();
		String m1 = createNode(goal, null, "MILESTONE", "M1");
		String t1 = createNode(goal, m1, "TASK", "T1");
		String t2 = createNode(goal, m1, "TASK", "T2");
		post(node(goal, t1) + "/complete").exchange().expectStatus().isOk();

		delete(node(goal, m1)).header(IF_MATCH, ifMatch(nodeVersion(goal, m1))).exchange()
			.expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("NODE_HAS_CHILDREN");
		delete(node(goal, t2)).header(IF_MATCH, ifMatch(nodeVersion(goal, t2))).exchange()
			.expectStatus().isNoContent();
		assertThat(getJson(node(goal, m1)).read("$.status", String.class)).isEqualTo("COMPLETED");

		delete(node(goal, m1) + "?cascade=true").header(IF_MATCH, ifMatch(nodeVersion(goal, m1))).exchange()
			.expectStatus().isNoContent();
		assertThat(getJson("/api/v1/goals/{g}/tree", goal).read("$.nodes", List.class)).isEmpty();
		get(node(goal, t1)).exchange().expectStatus().isNotFound();
	}

	@Test
	void focusShowsBreadcrumbsAndChildren() {
		String goal = createGoal();
		String m1 = createNode(goal, null, "MILESTONE", "M1");
		String c1 = createNode(goal, m1, "CHECKPOINT", "C1");
		createNode(goal, c1, "TASK", "T1");
		DocumentContext focus = getJson(node(goal, c1) + "/tree");
		assertThat(focus.read("$.node.id", String.class)).isEqualTo(c1);
		assertThat(focus.read("$.breadcrumbs[*].title", List.class)).containsExactly("M1");
		assertThat(focus.read("$.children[*].title", List.class)).containsExactly("T1");
	}

	@Test
	void treesAreBoundedInDepth() {
		String goal = createGoal();
		String parent = null;
		for (int level = 1; level <= 10; level++) {
			parent = createNode(goal, parent, "TASK", "L" + level);
		}
		post("/api/v1/goals/{g}/nodes", goal).body("""
				{ "parentId": "%s", "nodeType": "TASK", "title": "L11" }""".formatted(parent)).exchange()
			.expectStatus().isEqualTo(422)
			.expectBody().jsonPath("$.code").isEqualTo("GOAL_TOO_LARGE");
	}

	@Test
	void notesBelongToTheGoalOrANode() {
		String goal = createGoal();
		String t1 = createNode(goal, null, "TASK", "T1");
		long goalVersion = goalVersion(goal);
		String goalNote = read(post("/api/v1/goals/{g}/notes", goal).body("{ \"body\": \"Plan\" }").exchange()
			.expectStatus().isCreated()
			.expectHeader().valueEquals("ETag", "\"0\"")).read("$.id");
		post("/api/v1/goals/{g}/notes", goal).body("""
				{ "nodeId": "%s", "body": "# Steps", "format": "MARKDOWN" }""".formatted(t1)).exchange()
			.expectStatus().isCreated()
			.expectBody().jsonPath("$.format").isEqualTo("MARKDOWN");
		post("/api/v1/goals/{g}/notes", goal).body("""
				{ "nodeId": "%s", "body": "x" }""".formatted(randomId())).exchange()
			.expectStatus().isNotFound();

		assertThat(getJson("/api/v1/goals/{g}/notes", goal).read("$.content[*].body", List.class))
			.containsExactly("# Steps", "Plan");
		assertThat(getJson("/api/v1/goals/{g}/notes?nodeId=" + t1, goal).read("$.content[*].body", List.class))
			.containsExactly("# Steps");
		assertThat(getJson(node(goal, t1)).read("$.noteCount", Integer.class)).isEqualTo(1);
		assertThat(goalVersion(goal)).isEqualTo(goalVersion);

		patch("/api/v1/goals/{g}/notes/{n}", goal, goalNote).header(IF_MATCH, ifMatch(0))
			.body("{ \"body\": \"Plan B\" }")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody().jsonPath("$.body").isEqualTo("Plan B");
		patch("/api/v1/goals/{g}/notes/{n}", goal, goalNote).header(IF_MATCH, ifMatch(1))
			.body("{ \"body\": \"  \" }")
			.exchange()
			.expectStatus().isBadRequest();
		delete("/api/v1/goals/{g}/notes/{n}", goal, goalNote).exchange().expectStatus().isEqualTo(428);
		delete("/api/v1/goals/{g}/notes/{n}", goal, goalNote).header(IF_MATCH, ifMatch(1)).exchange()
			.expectStatus().isNoContent();
		get("/api/v1/goals/{g}/notes/{n}", goal, goalNote).exchange().expectStatus().isNotFound();
	}

	@Test
	void goalLinksAreTypedAndAcyclic() {
		String g1 = createGoal();
		String g2 = createGoal();
		String link = read(post("/api/v1/goals/{g}/links", g1).body("""
				{ "targetGoalId": "%s", "linkType": "SUPPORTS", "description": "Same skills" }""".formatted(g2))
			.exchange()
			.expectStatus().isCreated()).read("$.id");
		post("/api/v1/goals/{g}/links", g1).body("""
				{ "targetGoalId": "%s", "linkType": "SUPPORTS" }""".formatted(g2)).exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.id").isEqualTo(link);
		assertThat(getJson("/api/v1/goals/{g}/links", g2).read("$[*].sourceGoalId", List.class))
			.containsExactly(g1);

		post("/api/v1/goals/{g}/links", g1).body("""
				{ "targetGoalId": "%s", "linkType": "DEPENDS_ON" }""".formatted(g2)).exchange()
			.expectStatus().isCreated();
		post("/api/v1/goals/{g}/links", g2).body("""
				{ "targetGoalId": "%s", "linkType": "DEPENDS_ON" }""".formatted(g1)).exchange()
			.expectStatus().isEqualTo(409)
			.expectBody().jsonPath("$.code").isEqualTo("DEPENDENCY_CYCLE");
		post("/api/v1/goals/{g}/links", g1).body("""
				{ "targetGoalId": "%s", "linkType": "RELATED_TO" }""".formatted(g1)).exchange()
			.expectStatus().isEqualTo(422);
		post("/api/v1/goals/{g}/links", g1).body("""
				{ "targetGoalId": "%s", "linkType": "RELATED_TO" }""".formatted(randomId())).exchange()
			.expectStatus().isNotFound();
		post("/api/v1/goals/{g}/links", g1).body("""
				{ "targetGoalId": "%s", "linkType": "AFFECTS", "effectiveFrom": "2027-02-01",
				  "effectiveTo": "2027-01-01" }""".formatted(g2)).exchange()
			.expectStatus().isEqualTo(422);

		delete("/api/v1/goals/{g}/links/{l}", g2, link).exchange().expectStatus().isNoContent();
		assertThat(getJson("/api/v1/goals/{g}/links", g1).read("$[*].linkType", List.class))
			.containsExactly("DEPENDS_ON");
	}

}
