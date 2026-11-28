package dev.myatlas.goals.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import dev.myatlas.ikigai.IkigaiAreaKey;

/** Assignment of a goal to a Life Dimension: one primary, any number of weighted secondary ones. */
@Entity
@Table(name = "goal_ikigai_area")
@IdClass(GoalArea.Key.class)
public class GoalArea {

	@Id
	private UUID goalId;

	@Id
	@Enumerated(EnumType.STRING)
	private IkigaiAreaKey areaKey;

	@Enumerated(EnumType.STRING)
	private AreaRole role;

	private BigDecimal weight;

	protected GoalArea() {
	}

	public GoalArea(UUID goalId, IkigaiAreaKey areaKey, AreaRole role, BigDecimal weight) {
		this.goalId = goalId;
		this.areaKey = areaKey;
		this.role = role;
		this.weight = role == AreaRole.PRIMARY ? null : weight;
	}

	public UUID getGoalId() {
		return goalId;
	}

	public IkigaiAreaKey getAreaKey() {
		return areaKey;
	}

	public AreaRole getRole() {
		return role;
	}

	public BigDecimal getWeight() {
		return weight == null ? null : weight.stripTrailingZeros();
	}

	public boolean isPrimary() {
		return role == AreaRole.PRIMARY;
	}

	public static class Key implements Serializable {

		private UUID goalId;

		private IkigaiAreaKey areaKey;

		protected Key() {
		}

		public Key(UUID goalId, IkigaiAreaKey areaKey) {
			this.goalId = goalId;
			this.areaKey = areaKey;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Key key && Objects.equals(goalId, key.goalId) && areaKey == key.areaKey;
		}

		@Override
		public int hashCode() {
			return Objects.hash(goalId, areaKey);
		}

	}

}
