package dev.myatlas.fitness.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import dev.myatlas.shared.Ids;

/** A dated measurement of a {@link FitnessMetric} in the metric's unit; created and deleted, never edited. */
@Entity
@Table(name = "fitness_metric_entry")
public class FitnessMetricEntry {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false, updatable = false)
	private UUID metricId;

	@Column(nullable = false, updatable = false)
	private LocalDate measuredOn;

	@Column(nullable = false, updatable = false)
	private BigDecimal value;

	@Column(updatable = false)
	private String note;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected FitnessMetricEntry() {
	}

	public FitnessMetricEntry(FitnessMetric metric, LocalDate measuredOn, BigDecimal value, String note,
			Instant now) {
		this.id = Ids.newId();
		this.ownerId = metric.getOwnerId();
		this.metricId = metric.getId();
		this.measuredOn = measuredOn;
		this.value = value;
		this.note = note;
		this.createdAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public UUID getMetricId() {
		return metricId;
	}

	public LocalDate getMeasuredOn() {
		return measuredOn;
	}

	public BigDecimal getValue() {
		return value;
	}

	public String getNote() {
		return note;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
