package dev.myatlas.freelance.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.shared.Ids;

/** Minutes worked on a project on one day. */
@Entity
@Table(name = "freelance_time_entry")
public class FreelanceTimeEntry {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false, updatable = false)
	private UUID projectId;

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

	protected FreelanceTimeEntry() {
	}

	public FreelanceTimeEntry(UUID ownerId, UUID projectId, LocalDate occurredOn, int durationMinutes, String note,
			Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.projectId = projectId;
		this.occurredOn = occurredOn;
		this.durationMinutes = durationMinutes;
		this.note = note;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getProjectId() {
		return projectId;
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

	public void edit(LocalDate occurredOn, int durationMinutes, String note, Instant now) {
		this.occurredOn = occurredOn;
		this.durationMinutes = durationMinutes;
		this.note = note;
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

}
