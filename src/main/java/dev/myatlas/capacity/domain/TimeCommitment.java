package dev.myatlas.capacity.domain;

import java.time.DayOfWeek;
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
 * A fixed commitment (work, appointments) that uses up available time: {@code WEEKLY} from {@code effectiveFrom} to
 * {@code effectiveTo} (open-ended if {@code null}), optionally on one weekday, or {@code ONE_TIME} on
 * {@code effectiveFrom}.
 */
@Entity
@Table(name = "capacity_time_commitment")
public class TimeCommitment {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String title;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CommitmentRecurrence recurrence;

	@Enumerated(EnumType.STRING)
	private DayOfWeek dayOfWeek;

	@Column(nullable = false)
	private int minutes;

	@Column(nullable = false)
	private LocalDate effectiveFrom;

	private LocalDate effectiveTo;

	private String notes;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected TimeCommitment() {
	}

	public TimeCommitment(UUID ownerId, Values values, Instant now) {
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

	public String getTitle() {
		return title;
	}

	public CommitmentRecurrence getRecurrence() {
		return recurrence;
	}

	public DayOfWeek getDayOfWeek() {
		return dayOfWeek;
	}

	public int getMinutes() {
		return minutes;
	}

	public LocalDate getEffectiveFrom() {
		return effectiveFrom;
	}

	public LocalDate getEffectiveTo() {
		return effectiveTo;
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

	public Values values() {
		return new Values(title, recurrence, dayOfWeek, minutes, effectiveFrom, effectiveTo, notes);
	}

	public void edit(Values values, Instant now) {
		apply(values);
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	private void apply(Values values) {
		this.title = values.title();
		this.recurrence = values.recurrence();
		this.dayOfWeek = values.dayOfWeek();
		this.minutes = values.minutes();
		this.effectiveFrom = values.effectiveFrom();
		this.effectiveTo = values.effectiveTo();
		this.notes = values.notes();
	}

	/** The editable state of a commitment. */
	public record Values(String title, CommitmentRecurrence recurrence, DayOfWeek dayOfWeek, int minutes,
			LocalDate effectiveFrom, LocalDate effectiveTo, String notes) {
	}

}
