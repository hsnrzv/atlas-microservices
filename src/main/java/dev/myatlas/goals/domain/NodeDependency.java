package dev.myatlas.goals.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import dev.myatlas.shared.Ids;

/** A {@code prerequisite → dependent} edge inside one goal (PLAN-DATABASE §8.2). Immutable. */
@Entity
@Table(name = "goal_node_dependency")
public class NodeDependency {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID goalId;

	@Column(nullable = false, updatable = false)
	private UUID prerequisiteNodeId;

	@Column(nullable = false, updatable = false)
	private UUID dependentNodeId;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected NodeDependency() {
	}

	public NodeDependency(UUID goalId, UUID prerequisiteNodeId, UUID dependentNodeId, Instant now) {
		this.id = Ids.newId();
		this.goalId = goalId;
		this.prerequisiteNodeId = prerequisiteNodeId;
		this.dependentNodeId = dependentNodeId;
		this.createdAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getGoalId() {
		return goalId;
	}

	public UUID getPrerequisiteNodeId() {
		return prerequisiteNodeId;
	}

	public UUID getDependentNodeId() {
		return dependentNodeId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
