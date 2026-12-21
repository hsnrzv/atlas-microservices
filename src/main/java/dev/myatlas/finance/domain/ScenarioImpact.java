package dev.myatlas.finance.domain;

import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** One impact selected by a {@link Scenario}; the owner column backs the composite foreign keys. */
@Embeddable
public class ScenarioImpact {

	@Column(nullable = false)
	private UUID impactId;

	@Column(nullable = false)
	private UUID ownerId;

	protected ScenarioImpact() {
	}

	ScenarioImpact(UUID impactId, UUID ownerId) {
		this.impactId = impactId;
		this.ownerId = ownerId;
	}

	public UUID getImpactId() {
		return impactId;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof ScenarioImpact that && impactId.equals(that.impactId)
				&& ownerId.equals(that.ownerId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(impactId, ownerId);
	}

}
