package dev.myatlas.capacity.domain;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import dev.myatlas.shared.Ids;

/**
 * Planned minutes per week for a goal ({@code nodeId} {@code null}) or one of its nodes, from {@code periodFrom} to
 * {@code periodTo} (open-ended if {@code null}). Immutable; a replace writes new entries.
 */
@Entity
@Table(name = "capacity_time_plan")
public class TimePlan {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID goalId;

	@Column(updatable = false)
	private UUID nodeId;

	@Column(nullable = false, updatable = false)
	private int minutesPerWeek;

	@Column(nullable = false, updatable = false)
	private LocalDate periodFrom;

	@Column(updatable = false)
	private LocalDate periodTo;

	@Column(updatable = false)
	private String notes;

	protected TimePlan() {
	}

	public TimePlan(UUID goalId, UUID nodeId, int minutesPerWeek, LocalDate periodFrom, LocalDate periodTo,
			String notes) {
		this.id = Ids.newId();
		this.goalId = goalId;
		this.nodeId = nodeId;
		this.minutesPerWeek = minutesPerWeek;
		this.periodFrom = periodFrom;
		this.periodTo = periodTo;
		this.notes = notes;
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

	public int getMinutesPerWeek() {
		return minutesPerWeek;
	}

	public LocalDate getPeriodFrom() {
		return periodFrom;
	}

	public LocalDate getPeriodTo() {
		return periodTo;
	}

	public String getNotes() {
		return notes;
	}

}
