package dev.myatlas.fitness.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.shared.Ids;

/**
 * A metric the owner tracks (body weight, 5 km time, max push-ups…) with a unit, the direction the owner wants it to
 * move and an optional target. Its dated entries are {@link FitnessMetricEntry} rows; progress is derived from them
 * by {@link MetricProgressCalculator}, never stored.
 */
@Entity
@Table(name = "fitness_metric")
public class FitnessMetric {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private FitnessMetricKind kind;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private FitnessUnit unit;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private FitnessMetricDirection direction;

	private BigDecimal targetValue;

	private LocalDate targetDate;

	private UUID goalId;

	private UUID nodeId;

	private String notes;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected FitnessMetric() {
	}

	public FitnessMetric(UUID ownerId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.createdAt = now;
		this.updatedAt = now;
		apply(values);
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

	public FitnessMetricKind getKind() {
		return kind;
	}

	public FitnessUnit getUnit() {
		return unit;
	}

	public FitnessMetricDirection getDirection() {
		return direction;
	}

	public BigDecimal getTargetValue() {
		return targetValue;
	}

	public LocalDate getTargetDate() {
		return targetDate;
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

	/** Marks a change of the metric's entries, so that its version (and ETag) increases. */
	public void entriesChanged(Instant now) {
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
		this.kind = values.kind();
		this.unit = values.unit();
		this.direction = values.direction();
		this.targetValue = values.targetValue();
		this.targetDate = values.targetDate();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.notes = values.notes();
	}

	private void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	/** The editable state of a metric. */
	public record Values(String name, FitnessMetricKind kind, FitnessUnit unit, FitnessMetricDirection direction,
			BigDecimal targetValue, LocalDate targetDate, GoalLink link, String notes) {
	}

}
