package dev.myatlas.hobbies.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import dev.myatlas.shared.Ids;

/**
 * A hobby the owner practises and wants to improve: priority (1 highest to 5), status, desired outcome, an optional
 * target level (1–5) and cadence target (sessions per week), free-text time windows and an optional goal/node link.
 */
@Entity
@Table(name = "hobby")
public class Hobby {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String name;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private int priority;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private HobbyStatus status;

	private String desiredOutcome;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer targetLevel;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer targetSessionsPerWeek;

	private String timeWindows;

	private UUID goalId;

	private UUID nodeId;

	private String notes;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected Hobby() {
	}

	public Hobby(UUID ownerId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		apply(values);
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public String getName() {
		return name;
	}

	public int getPriority() {
		return priority;
	}

	public HobbyStatus getStatus() {
		return status;
	}

	public String getDesiredOutcome() {
		return desiredOutcome;
	}

	public Integer getTargetLevel() {
		return targetLevel;
	}

	public Integer getTargetSessionsPerWeek() {
		return targetSessionsPerWeek;
	}

	public String getTimeWindows() {
		return timeWindows;
	}

	public GoalLink getGoalLink() {
		return new GoalLink(goalId, nodeId);
	}

	public String getNotes() {
		return notes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public long getVersion() {
		return version == null ? 0 : version;
	}

	public void edit(Values values, Instant now) {
		apply(values);
		touch(now);
	}

	/** Clears the goal (and node) link when the goal is deleted. */
	public void detachGoal(Instant now) {
		this.goalId = null;
		this.nodeId = null;
		touch(now);
	}

	/** Clears the node link when the node is deleted; the goal link stays. */
	public void detachNode(Instant now) {
		this.nodeId = null;
		touch(now);
	}

	private void apply(Values values) {
		this.name = values.name();
		this.priority = values.priority();
		this.status = values.status();
		this.desiredOutcome = values.desiredOutcome();
		this.targetLevel = values.targetLevel();
		this.targetSessionsPerWeek = values.targetSessionsPerWeek();
		this.timeWindows = values.timeWindows();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.notes = values.notes();
	}

	private void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	/** The editable state of a hobby. */
	public record Values(String name, int priority, HobbyStatus status, String desiredOutcome, Integer targetLevel,
			Integer targetSessionsPerWeek, String timeWindows, GoalLink link, String notes) {
	}

}
