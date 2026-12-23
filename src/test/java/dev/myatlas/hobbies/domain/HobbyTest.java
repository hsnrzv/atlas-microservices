package dev.myatlas.hobbies.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class HobbyTest {

	private static final Instant NOW = Instant.parse("2026-03-10T10:00:00Z");

	@Test
	void theLatestAssessmentByDateThenEntryTimeIsTheCurrentLevel() {
		Hobby hobby = hobby(4);
		assertThat(hobby.latestAssessment()).isEmpty();
		assertThat(hobby.levelGap()).isNull();

		hobby.assess(2, LocalDate.parse("2026-03-01"), null, NOW);
		hobby.assess(1, LocalDate.parse("2025-12-01"), null, NOW.plusSeconds(1));
		assertThat(hobby.latestAssessment()).get().extracting(HobbyLevelAssessment::getLevel).isEqualTo(2);
		assertThat(hobby.levelGap()).isEqualTo(2);

		hobby.assess(5, LocalDate.parse("2026-03-01"), null, NOW.plusSeconds(2));
		assertThat(hobby.latestAssessment()).get().extracting(HobbyLevelAssessment::getLevel).isEqualTo(5);
		assertThat(hobby.levelGap()).isEqualTo(-1);
		assertThat(hobby.getAssessments()).extracting(HobbyLevelAssessment::getLevel).containsExactly(5, 2, 1);
	}

	@Test
	void thereIsNoGapWithoutATargetLevel() {
		Hobby hobby = hobby(null);
		hobby.assess(3, LocalDate.parse("2026-03-01"), null, NOW);
		assertThat(hobby.latestAssessment()).isPresent();
		assertThat(hobby.levelGap()).isNull();
	}

	private static Hobby hobby(Integer targetLevel) {
		return new Hobby(UUID.randomUUID(), new Hobby.Values("Chess", 1, HobbyStatus.ACTIVE, null, targetLevel, null,
				null, GoalLink.NONE, null), NOW);
	}

}
