package dev.myatlas.goals.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import dev.myatlas.shared.Ids;

/** Manual unlock of a node with a mandatory reason; revoking keeps the row (PLAN-DATABASE §8.2). */
@Entity
@Table(name = "goal_lock_override")
public class LockOverride {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID goalId;

	@Column(nullable = false, updatable = false)
	private UUID nodeId;

	@Column(nullable = false, updatable = false)
	private String reason;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	private Instant revokedAt;

	protected LockOverride() {
	}

	public LockOverride(UUID goalId, UUID nodeId, String reason, Instant now) {
		this.id = Ids.newId();
		this.goalId = goalId;
		this.nodeId = nodeId;
		this.reason = reason;
		this.createdAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getGoalId() {
		return goalId;
	}

	public UUID getNodeId() {
		return nodeId;
	}

	public String getReason() {
		return reason;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public boolean isActive() {
		return revokedAt == null;
	}

	public void revoke(Instant now) {
		this.revokedAt = now.isBefore(createdAt) ? createdAt : now;
	}

}
