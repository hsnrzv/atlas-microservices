package dev.myatlas.goals.domain;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import dev.myatlas.shared.Ids;

/**
 * Append-only history entry of a structured goal change. {@code details} is a small JSON object (never note text);
 * {@code actorOwnerId} is {@code null} for system changes such as derived Waypoint statuses (FQ-18).
 */
@Entity
@Table(name = "goal_change_log")
public class ChangeLogEntry {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID goalId;

	@Column(updatable = false)
	private UUID nodeId;

	@Column(nullable = false, updatable = false)
	private String changeType;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(updatable = false)
	private String details;

	@Column(updatable = false)
	private UUID actorOwnerId;

	@Column(nullable = false, updatable = false)
	private Instant occurredAt;

	protected ChangeLogEntry() {
	}

	public ChangeLogEntry(UUID goalId, UUID nodeId, String changeType, String details, UUID actorOwnerId,
			Instant occurredAt) {
		this.id = Ids.newId();
		this.goalId = goalId;
		this.nodeId = nodeId;
		this.changeType = changeType;
		this.details = details;
		this.actorOwnerId = actorOwnerId;
		this.occurredAt = occurredAt;
	}

	public UUID getId() {
		return id;
	}

	public UUID getNodeId() {
		return nodeId;
	}

	public String getChangeType() {
		return changeType;
	}

	public String getDetails() {
		return details;
	}

	public boolean isSystem() {
		return actorOwnerId == null;
	}

	public Instant getOccurredAt() {
		return occurredAt;
	}

}
