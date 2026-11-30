package dev.myatlas.goals;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.DocumentContext;

/**
 * Writes to different nodes of one goal all bump the goal version (the tree's {@code ETag}), so concurrent requests
 * collide on the goal row. A request whose own preconditions still hold must not fail with a spurious {@code 412}
 * (BE-4.3): the write is retried, and only a stale {@code If-Match} answers {@code 412}.
 */
class ConcurrentWritesIT extends GoalApiTest {

	private static final int PARALLEL = 5;

	@Test
	void concurrentNodeCreatesInOneGoalAllSucceed() throws Exception {
		String goal = createGoal();

		List<Integer> statuses = concurrently(i -> () -> post("/api/v1/goals/{g}/nodes", goal)
			.body("{ \"nodeType\": \"TASK\", \"title\": \"Step " + i + "\" }")
			.exchange()
			.returnResult(String.class)
			.getStatus()
			.value());

		assertThat(statuses).containsOnly(201);
		DocumentContext tree = getJson("/api/v1/goals/{g}/tree", goal);
		assertThat(tree.read("$.nodes.length()", Integer.class)).isEqualTo(PARALLEL);
		assertThat(tree.read("$.goalVersion", Integer.class)).isEqualTo(PARALLEL);
		assertThat(tree.read("$.nodes[*].sortOrder", List.class)).doesNotHaveDuplicates();
	}

	@Test
	void concurrentCompletionsOfDifferentStepsAllSucceed() throws Exception {
		String goal = createGoal();
		String milestone = createNode(goal, null, "MILESTONE", "Semester 1");
		List<String> steps = new ArrayList<>();
		List<Long> versions = new ArrayList<>();
		for (int i = 0; i < PARALLEL; i++) {
			String step = createNode(goal, milestone, "TASK", "Step " + i);
			steps.add(step);
			versions.add(nodeVersion(goal, step));
		}

		List<Integer> statuses = concurrently(i -> () -> post("/api/v1/goals/{g}/nodes/{n}/complete", goal,
				steps.get(i))
			.header(IF_MATCH, ifMatch(versions.get(i)))
			.exchange()
			.returnResult(String.class)
			.getStatus()
			.value());

		assertThat(statuses).containsOnly(200);
		DocumentContext tree = getJson("/api/v1/goals/{g}/tree", goal);
		assertThat(tree.read("$.nodes[?(@.nodeType == 'TASK')].status", List.class)).hasSize(PARALLEL)
			.containsOnly("COMPLETED");
		assertThat(tree.read("$.nodes[0].status", String.class)).isEqualTo("COMPLETED");
		assertThat(getJson("/api/v1/goals/{g}", goal).read("$.progress.percent", String.class)).isEqualTo("100.0");
	}

	@Test
	void concurrentEditsWithTheSameIfMatchLetExactlyOneWin() throws Exception {
		String goal = createGoal();
		long version = goalVersion(goal);
		List<String> etags = new ArrayList<>();

		List<Integer> statuses = concurrently(i -> () -> {
			var result = patch("/api/v1/goals/{g}", goal).header(IF_MATCH, ifMatch(version))
				.body("{ \"title\": \"Edit " + i + "\" }")
				.exchange()
				.returnResult(String.class);
			synchronized (etags) {
				etags.add(result.getResponseHeaders().getETag());
			}
			return result.getStatus().value();
		});

		assertThat(statuses).containsOnlyOnce(200).containsOnly(200, 412);
		assertThat(etags).containsOnly(ifMatch(version + 1));
		assertThat(goalVersion(goal)).isEqualTo(version + 1);
	}

	private static List<Integer> concurrently(IntFunction<Callable<Integer>> request) throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		try (ExecutorService pool = Executors.newFixedThreadPool(PARALLEL)) {
			List<Future<Integer>> results = new ArrayList<>();
			for (int i = 0; i < PARALLEL; i++) {
				Callable<Integer> call = request.apply(i);
				results.add(pool.submit(() -> {
					start.await();
					return call.call();
				}));
			}
			start.countDown();
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> result : results) {
				statuses.add(result.get());
			}
			return statuses;
		}
	}

}
