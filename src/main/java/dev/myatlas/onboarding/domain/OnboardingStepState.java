package dev.myatlas.onboarding.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** Saved outcome of one wizard step. */
@Entity
@Table(name = "onboarding_step")
@IdClass(OnboardingStepState.Key.class)
public class OnboardingStepState {

	@Id
	private UUID ownerId;

	@Id
	private String stepKey;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private StepStatus status;

	@Column(nullable = false)
	private Instant updatedAt;

	protected OnboardingStepState() {
	}

	public OnboardingStepState(UUID ownerId, StepKey step, StepStatus status, Instant now) {
		this.ownerId = ownerId;
		this.stepKey = step.key();
		this.status = status;
		this.updatedAt = now;
	}

	public String getStepKey() {
		return stepKey;
	}

	public StepStatus getStatus() {
		return status;
	}

	public void record(StepStatus status, Instant now) {
		this.status = status;
		this.updatedAt = now;
	}

	/** Composite primary key. */
	public static class Key implements Serializable {

		private UUID ownerId;

		private String stepKey;

		protected Key() {
		}

		public Key(UUID ownerId, String stepKey) {
			this.ownerId = ownerId;
			this.stepKey = stepKey;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Key key && Objects.equals(ownerId, key.ownerId)
					&& Objects.equals(stepKey, key.stepKey);
		}

		@Override
		public int hashCode() {
			return Objects.hash(ownerId, stepKey);
		}

	}

}
