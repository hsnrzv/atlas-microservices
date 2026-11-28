package dev.myatlas.goals.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.myatlas.ikigai.IkigaiAreaKey;

class GoalAreaTest {

	@Test
	void goalAreaKeysCompareByGoalAndArea() {
		UUID goal = UUID.randomUUID();
		GoalArea.Key key = new GoalArea.Key(goal, IkigaiAreaKey.HEALTH);
		assertThat(key).isEqualTo(new GoalArea.Key(goal, IkigaiAreaKey.HEALTH))
			.hasSameHashCodeAs(new GoalArea.Key(goal, IkigaiAreaKey.HEALTH))
			.isNotEqualTo(new GoalArea.Key(goal, IkigaiAreaKey.LOVE))
			.isNotEqualTo(new GoalArea.Key(UUID.randomUUID(), IkigaiAreaKey.HEALTH))
			.isNotEqualTo("HEALTH");
	}

}
