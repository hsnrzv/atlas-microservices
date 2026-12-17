package dev.myatlas.capacity.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * The owner's availability aggregate root: its version covers all {@link WeeklyAvailability} entries, which are
 * replaced together. Created lazily on the first write.
 */
@Entity
@Table(name = "capacity_availability")
public class Availability {

	@Id
	private UUID ownerId;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected Availability() {
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public long getVersion() {
		return version == null ? 0 : version;
	}

	/** Marks the entries as replaced; increments the version. */
	public void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

}
