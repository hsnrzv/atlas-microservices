package dev.myatlas.capacity.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * A goal's time plan aggregate root: its version covers all {@link TimePlan} entries, which are replaced together.
 * {@code goalId} is a logical reference into the goals module. Created lazily on the first write.
 */
@Entity
@Table(name = "capacity_goal_plan")
public class GoalPlan {

	@Id
	private UUID goalId;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected GoalPlan() {
	}

	public UUID getGoalId() {
		return goalId;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public long getVersion() {
		return version == null ? 0 : version;
	}

	/** Marks the entries as changed; increments the version. */
	public void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

}
