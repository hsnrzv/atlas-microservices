package dev.myatlas.fitness.domain;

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

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import dev.myatlas.shared.Ids;

/** A training session the owner logged: when, what, how long and how hard it felt. */
@Entity
@Table(name = "fitness_training_session")
public class FitnessTrainingSession {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private LocalDate occurredOn;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private FitnessTrainingKind kind;

	@Column(nullable = false)
	private String title;

	@Column(nullable = false)
	private int durationMinutes;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer perceivedEffort;

	private String note;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected FitnessTrainingSession() {
	}

	public FitnessTrainingSession(UUID ownerId, Values values, Instant now) {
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

	public LocalDate getOccurredOn() {
		return occurredOn;
	}

	public FitnessTrainingKind getKind() {
		return kind;
	}

	public String getTitle() {
		return title;
	}

	public int getDurationMinutes() {
		return durationMinutes;
	}

	public Integer getPerceivedEffort() {
		return perceivedEffort;
	}

	public String getNote() {
		return note;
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
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	private void apply(Values values) {
		this.occurredOn = values.occurredOn();
		this.kind = values.kind();
		this.title = values.title();
		this.durationMinutes = values.durationMinutes();
		this.perceivedEffort = values.perceivedEffort();
		this.note = values.note();
	}

	/** The editable state of a training session. */
	public record Values(LocalDate occurredOn, FitnessTrainingKind kind, String title, int durationMinutes,
			Integer perceivedEffort, String note) {
	}

}
