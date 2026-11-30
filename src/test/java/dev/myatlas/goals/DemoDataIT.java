package dev.myatlas.goals;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

import com.jayway.jsonpath.DocumentContext;

/**
 * Demo mode (B-11): with the {@code local} profile, whose {@code application-local.yaml} turns demo data on, every new
 * owner gets exactly one sample goal, built through the normal use cases.
 */
@ActiveProfiles("local")
class DemoDataIT extends GoalApiTest {

	private static final String TITLE = "Complete an online Master’s degree in Computer Science / AI";

	@Test
	void aNewOwnerGetsExactlyOneSampleGoal() {
		DocumentContext goals = getJson("/api/v1/goals");
		assertThat(goals.read("$.content[*].title", List.class)).containsExactly(TITLE);
		String goal = goals.read("$.content[0].id");
		assertThat(getJson("/api/v1/goals").read("$.content.length()", Integer.class)).isOne();

		DocumentContext view = getJson("/api/v1/goals/{g}", goal);
		assertThat(view.read("$.status", String.class)).isEqualTo("ACTIVE");
		assertThat(view.read("$.primaryAreaKey", String.class)).isEqualTo("CAREER");
		assertThat(view.read("$.targetDate.date", String.class)).isEqualTo("2030-01-01");
		assertThat(view.read("$.targetDate.precision", String.class)).isEqualTo("YEAR");
		assertThat(view.read("$.reward.description", String.class)).isEqualTo("Graduation celebration");

		DocumentContext tree = getJson("/api/v1/goals/{g}/tree", goal);
		assertThat(tree.read("$.nodes[?(@.parentId == null)].title", List.class)).containsExactly(
				"Submit application", "Receive admission decision", "Start studying",
				"Complete foundational coursework", "Complete elective coursework", "Complete thesis/capstone",
				"Graduate");
		assertThat(tree.read("$.nodes[?(@.parentId != null)].title", List.class)).containsExactly(
				"Confirm programme requirements", "Gather academic records", "Draft personal statement",
				"Review application checklist", "Submit the application");
		assertThat(tree.read("$.nodes[?(@.parentId != null)].status", List.class)).containsExactly("COMPLETED",
				"COMPLETED", "IN_PROGRESS", "NOT_STARTED", "NOT_STARTED");
		assertThat(tree.read("$.nodes[?(@.title == 'Submit application')].status", List.class))
			.containsExactly("IN_PROGRESS");
		assertThat(tree.read("$.nodes[?(@.title == 'Submit the application')].availability.state", List.class))
			.containsExactly("LOCKED");
		assertThat(tree.read("$.nodes[?(@.title == 'Graduate')].dueDate.date", List.class))
			.containsExactly("2030-01-01");
	}

	@Test
	void theSampleIsAnOrdinaryGoal() {
		String goal = getJson("/api/v1/goals").read("$.content[0].id");
		delete("/api/v1/goals/{g}", goal).header(IF_MATCH, "*").exchange().expectStatus().isNoContent();
		assertThat(getJson("/api/v1/goals").read("$.content.length()", Integer.class)).isZero();
		assertThat(jdbc.queryForObject("select count(*) from atlas.goal where owner_id = ?", Integer.class,
				ownerId())).isZero();
	}

}
