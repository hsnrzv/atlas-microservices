package dev.myatlas.fitness.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * The owner's training baseline and cadence target, rest days and the goal that plans the fitness journey; one per
 * owner, created on the first write.
 */
@Entity
@Table(name = "fitness_profile")
public class FitnessProfile {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer currentSessionsPerWeek;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer targetSessionsPerWeek;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer selfAssessedStrength;

	private String restDays;

	private UUID goalId;

	private UUID nodeId;

	private String notes;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected FitnessProfile() {
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public Values values() {
		return new Values(currentSessionsPerWeek, targetSessionsPerWeek, selfAssessedStrength, restDays, getGoalLink(),
				notes);
	}

	public GoalLink getGoalLink() {
		return new GoalLink(goalId, nodeId);
	}

	public long getVersion() {
		return version == null ? 0 : version;
	}

	public void edit(Values values, Instant now) {
		this.currentSessionsPerWeek = values.currentSessionsPerWeek();
		this.targetSessionsPerWeek = values.targetSessionsPerWeek();
		this.selfAssessedStrength = values.selfAssessedStrength();
		this.restDays = values.restDays();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.notes = values.notes();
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

	private void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	/** The editable state of the profile. */
	public record Values(Integer currentSessionsPerWeek, Integer targetSessionsPerWeek, Integer selfAssessedStrength,
			String restDays, GoalLink link, String notes) {

		public static final Values EMPTY = new Values(null, null, null, null, GoalLink.NONE, null);

	}

}
