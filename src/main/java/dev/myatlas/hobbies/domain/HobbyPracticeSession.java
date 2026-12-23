package dev.myatlas.hobbies.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.shared.Ids;

/** A practice session of a hobby: the actual minutes spent on a day, with an optional note. */
@Entity
@Table(name = "hobby_practice_session")
public class HobbyPracticeSession {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false, updatable = false)
	private UUID hobbyId;

	@Column(nullable = false)
	private LocalDate occurredOn;

	@Column(nullable = false)
	private int durationMinutes;

	private String note;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected HobbyPracticeSession() {
	}

	public HobbyPracticeSession(UUID ownerId, UUID hobbyId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.hobbyId = hobbyId;
		apply(values);
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getHobbyId() {
		return hobbyId;
	}

	public LocalDate getOccurredOn() {
		return occurredOn;
	}

	public int getDurationMinutes() {
		return durationMinutes;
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
		this.durationMinutes = values.durationMinutes();
		this.note = values.note();
	}

	/** The editable state of a practice session. */
	public record Values(LocalDate occurredOn, int durationMinutes, String note) {
	}

}
