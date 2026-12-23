package dev.myatlas.career.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** The owner's current and target role and the goal that plans the transition; one per owner. */
@Entity
@Table(name = "career_profile")
public class CareerProfile {

	@Id
	private UUID ownerId;

	private String currentRoleTitle;

	private String targetRoleTitle;

	private UUID goalId;

	private String notes;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected CareerProfile() {
	}

	public CareerProfile(UUID ownerId, Instant now) {
		this.ownerId = ownerId;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public String getCurrentRole() {
		return currentRoleTitle;
	}

	public String getTargetRole() {
		return targetRoleTitle;
	}

	public UUID getGoalId() {
		return goalId;
	}

	public String getNotes() {
		return notes;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public long getVersion() {
		return version == null ? 0 : version;
	}

	public void update(String currentRole, String targetRole, UUID goalId, String notes, Instant now) {
		this.currentRoleTitle = currentRole;
		this.targetRoleTitle = targetRole;
		this.goalId = goalId;
		this.notes = notes;
		touch(now);
	}

	/** Clears the link to a deleted goal. */
	public void detachGoal(Instant now) {
		this.goalId = null;
		touch(now);
	}

	private void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

}
