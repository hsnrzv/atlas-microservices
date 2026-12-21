package dev.myatlas.finance.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A stored projection (§12.4): the result with the inputs (IDs, versions and values), assumptions and calculation
 * version it was generated with. Immutable; the scenario link is cleared when the scenario is deleted.
 */
@Entity
@Immutable
@Table(name = "finance_projection_snapshot")
public class ProjectionSnapshot {

	@Id
	private UUID id;

	@Column(nullable = false)
	private UUID ownerId;

	private String label;

	private UUID scenarioId;

	private String scenarioName;

	@Column(nullable = false)
	private LocalDate periodFrom;

	@Column(nullable = false)
	private short months;

	@Column(nullable = false)
	private String calculationVersion;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private String inputs;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private String result;

	@Column(nullable = false)
	private Instant generatedAt;

	protected ProjectionSnapshot() {
	}

	public ProjectionSnapshot(UUID id, UUID ownerId, String label, UUID scenarioId, String scenarioName,
			LocalDate periodFrom, int months, String calculationVersion, String inputs, String result,
			Instant generatedAt) {
		this.id = id;
		this.ownerId = ownerId;
		this.label = label;
		this.scenarioId = scenarioId;
		this.scenarioName = scenarioName;
		this.periodFrom = periodFrom;
		this.months = (short) months;
		this.calculationVersion = calculationVersion;
		this.inputs = inputs;
		this.result = result;
		this.generatedAt = generatedAt;
	}

	public UUID getId() {
		return id;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public String getLabel() {
		return label;
	}

	public UUID getScenarioId() {
		return scenarioId;
	}

	public String getScenarioName() {
		return scenarioName;
	}

	public LocalDate getPeriodFrom() {
		return periodFrom;
	}

	public int getMonths() {
		return months;
	}

	public String getCalculationVersion() {
		return calculationVersion;
	}

	public String getInputs() {
		return inputs;
	}

	public String getResult() {
		return result;
	}

	public Instant getGeneratedAt() {
		return generatedAt;
	}

}
