package dev.myatlas.goals.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.goals.GoalReward;
import dev.myatlas.goals.RewardStatus;
import dev.myatlas.shared.Ids;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;

/** Reward (UI: Milestone Award) of a goal ({@code nodeId} {@code null}) or of one node. */
@Entity
@Table(name = "goal_reward")
public class Reward {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID goalId;

	@Column(updatable = false)
	private UUID nodeId;

	@Column(nullable = false)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RewardStatus status;

	private Instant earnedAt;

	private Instant redeemedAt;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected Reward() {
	}

	public Reward(UUID goalId, UUID nodeId, String description, Instant now) {
		this.id = Ids.newId();
		this.goalId = goalId;
		this.nodeId = nodeId;
		this.description = description;
		this.status = RewardStatus.PLANNED;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getGoalId() {
		return goalId;
	}

	public UUID getNodeId() {
		return nodeId;
	}

	public String getDescription() {
		return description;
	}

	public RewardStatus getStatus() {
		return status;
	}

	public Instant getEarnedAt() {
		return earnedAt;
	}

	public Instant getRedeemedAt() {
		return redeemedAt;
	}

	public GoalReward summary() {
		return new GoalReward(description, status);
	}

	public void describe(String description, Instant now) {
		this.description = description;
		this.updatedAt = now;
	}

	/** {@code PLANNED → EARNED}; {@code false} if it was not planned. */
	public boolean earn(Instant now) {
		if (status != RewardStatus.PLANNED) {
			return false;
		}
		this.status = RewardStatus.EARNED;
		this.earnedAt = now;
		this.updatedAt = now;
		return true;
	}

	/** {@code EARNED → PLANNED} when the node is reopened; a redeemed reward stays redeemed (FQ-10). */
	public boolean unearn(Instant now) {
		if (status != RewardStatus.EARNED) {
			return false;
		}
		this.status = RewardStatus.PLANNED;
		this.earnedAt = null;
		this.updatedAt = now;
		return true;
	}

	/** {@code EARNED → REDEEMED}; repeating it is a no-op, anything else {@code 409 REWARD_NOT_EARNED}. */
	public boolean redeem(Instant now) {
		if (status == RewardStatus.REDEEMED) {
			return false;
		}
		if (status != RewardStatus.EARNED) {
			throw AtlasException.of(ErrorCode.REWARD_NOT_EARNED, "Only an earned reward can be redeemed.");
		}
		this.status = RewardStatus.REDEEMED;
		this.redeemedAt = now.isBefore(earnedAt) ? earnedAt : now;
		this.updatedAt = now;
		return true;
	}

}
