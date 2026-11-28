package dev.myatlas.goals.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.myatlas.goals.RewardStatus;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;

class RewardTest {

	private static final Instant T0 = Instant.parse("2026-11-01T10:00:00Z");

	private final Reward reward = new Reward(UUID.randomUUID(), null, "Weekend trip", T0);

	@Test
	void earnsOnlyFromPlannedAndUnearnsOnlyFromEarned() {
		assertThat(reward.unearn(T0)).isFalse();
		assertThat(reward.earn(T0.plusSeconds(60))).isTrue();
		assertThat(reward.earn(T0.plusSeconds(120))).isFalse();
		assertThat(reward.getEarnedAt()).isEqualTo(T0.plusSeconds(60));
		assertThat(reward.unearn(T0.plusSeconds(180))).isTrue();
		assertThat(reward.getStatus()).isEqualTo(RewardStatus.PLANNED);
		assertThat(reward.getEarnedAt()).isNull();
	}

	@Test
	void redeemsOnlyAnEarnedRewardAndRepeatingIsANoOp() {
		assertThatThrownBy(() -> reward.redeem(T0)).isInstanceOfSatisfying(AtlasException.class,
				ex -> assertThat(ex.code()).isEqualTo(ErrorCode.REWARD_NOT_EARNED));
		reward.earn(T0.plusSeconds(60));
		assertThat(reward.redeem(T0)).isTrue();
		assertThat(reward.getRedeemedAt()).as("never before earnedAt").isEqualTo(T0.plusSeconds(60));
		assertThat(reward.redeem(T0.plusSeconds(120))).isFalse();
		assertThat(reward.unearn(T0.plusSeconds(180))).isFalse();
		assertThat(reward.getStatus()).isEqualTo(RewardStatus.REDEEMED);
	}

}
