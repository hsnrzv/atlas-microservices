package dev.myatlas.onboarding.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Wizard state of one owner; the row exists from the first saved step or completion. */
@Entity
@Table(name = "onboarding_progress")
public class OnboardingProgress {

	@Id
	private UUID ownerId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private OnboardingStatus status;

	private Instant completedAt;

	private Instant reopenedAt;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected OnboardingProgress() {
	}

	public OnboardingProgress(UUID ownerId, Instant now) {
		this.ownerId = ownerId;
		this.status = OnboardingStatus.NOT_STARTED;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public OnboardingStatus getStatus() {
		return status;
	}

	public Instant getCompletedAt() {
		return completedAt;
	}

	/** A step was saved: the wizard is in progress unless it was already completed. */
	public void stepSaved(Instant now) {
		if (status == OnboardingStatus.NOT_STARTED) {
			status = OnboardingStatus.IN_PROGRESS;
		}
		updatedAt = now;
	}

	/** @return {@code false} when the wizard was already complete (idempotent repeat) */
	public boolean complete(Instant now) {
		if (status == OnboardingStatus.COMPLETED) {
			return false;
		}
		status = OnboardingStatus.COMPLETED;
		completedAt = now;
		updatedAt = now;
		return true;
	}

	public void reopen(Instant now) {
		status = OnboardingStatus.IN_PROGRESS;
		completedAt = null;
		reopenedAt = now;
		updatedAt = now;
	}

}
