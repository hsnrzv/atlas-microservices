package dev.myatlas.freelance.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import dev.myatlas.shared.money.CurrencyCode;
import dev.myatlas.shared.money.Money;

/** The owner's side-business target income, desired projects and planning goal; one per owner. */
@Entity
@Table(name = "freelance_profile")
public class FreelanceProfile {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	private BigDecimal targetMonthlyIncomeAmount;

	private String targetMonthlyIncomeCurrency;

	private LocalDate targetDate;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer desiredProjectCount;

	private String desiredProjectTypes;

	private UUID goalId;

	private UUID nodeId;

	private String notes;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected FreelanceProfile() {
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public Money getTargetMonthlyIncome() {
		return targetMonthlyIncomeAmount == null ? null
				: new Money(targetMonthlyIncomeAmount, CurrencyCode.of(targetMonthlyIncomeCurrency));
	}

	public LocalDate getTargetDate() {
		return targetDate;
	}

	public Integer getDesiredProjectCount() {
		return desiredProjectCount;
	}

	public String getDesiredProjectTypes() {
		return desiredProjectTypes;
	}

	public GoalLink getGoalLink() {
		return new GoalLink(goalId, nodeId);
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

	public void update(Values values, Instant now) {
		this.targetMonthlyIncomeAmount = values.targetMonthlyIncome() == null ? null
				: values.targetMonthlyIncome().amount();
		this.targetMonthlyIncomeCurrency = values.targetMonthlyIncome() == null ? null
				: values.targetMonthlyIncome().currency().value();
		this.targetDate = values.targetDate();
		this.desiredProjectCount = values.desiredProjectCount();
		this.desiredProjectTypes = values.desiredProjectTypes();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.notes = values.notes();
		touch(now);
	}

	/** Clears the goal (and node) link when the goal is deleted. */
	public void detachGoal(Instant now) {
		this.goalId = null;
		this.nodeId = null;
		touch(now);
	}

	/** Clears the node link when the node is deleted; the goal link stays. */
	public void detachNode(Instant now) {
		this.nodeId = null;
		touch(now);
	}

	private void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	/** The editable state of the profile. */
	public record Values(Money targetMonthlyIncome, LocalDate targetDate, Integer desiredProjectCount,
			String desiredProjectTypes, GoalLink link, String notes) {
	}

}
