package dev.myatlas.career.domain;

import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** A skill a {@link LearningItem} builds; the owner column backs the composite foreign keys. */
@Embeddable
public class LearningItemSkill {

	@Column(nullable = false)
	private UUID skillId;

	@Column(nullable = false)
	private UUID ownerId;

	protected LearningItemSkill() {
	}

	LearningItemSkill(UUID skillId, UUID ownerId) {
		this.skillId = skillId;
		this.ownerId = ownerId;
	}

	public UUID getSkillId() {
		return skillId;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof LearningItemSkill that && skillId.equals(that.skillId) && ownerId.equals(that.ownerId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(skillId, ownerId);
	}

}
