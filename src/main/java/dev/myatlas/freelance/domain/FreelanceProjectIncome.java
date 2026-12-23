package dev.myatlas.freelance.domain;

import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** A finance income impact a {@link FreelanceProject} earns; the owner column backs the composite foreign key. */
@Embeddable
public class FreelanceProjectIncome {

	@Column(nullable = false)
	private UUID impactId;

	@Column(nullable = false)
	private UUID ownerId;

	protected FreelanceProjectIncome() {
	}

	FreelanceProjectIncome(UUID impactId, UUID ownerId) {
		this.impactId = impactId;
		this.ownerId = ownerId;
	}

	public UUID getImpactId() {
		return impactId;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof FreelanceProjectIncome that && impactId.equals(that.impactId)
				&& ownerId.equals(that.ownerId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(impactId, ownerId);
	}

}
