package dev.myatlas.tradinglearning.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.shared.Ids;

/** A periodic review of whether the owner followed their own risk rules over a period. */
@Entity
@Table(name = "trading_risk_review")
public class TradingRiskReview {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private LocalDate reviewedOn;

	@Column(nullable = false)
	private LocalDate periodFrom;

	@Column(nullable = false)
	private LocalDate periodTo;

	@Column(nullable = false)
	private boolean rulesFollowed;

	private BigDecimal maxRiskPerTradePercent;

	private String notes;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected TradingRiskReview() {
	}

	public TradingRiskReview(UUID ownerId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.createdAt = now;
		this.updatedAt = now;
		apply(values);
	}

	public UUID getId() {
		return id;
	}

	public LocalDate getReviewedOn() {
		return reviewedOn;
	}

	public LocalDate getPeriodFrom() {
		return periodFrom;
	}

	public LocalDate getPeriodTo() {
		return periodTo;
	}

	public boolean isRulesFollowed() {
		return rulesFollowed;
	}

	public BigDecimal getMaxRiskPerTradePercent() {
		return maxRiskPerTradePercent;
	}

	public String getNotes() {
		return notes;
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

	public void edit(Values values, Instant now) {
		apply(values);
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	private void apply(Values values) {
		this.reviewedOn = values.reviewedOn();
		this.periodFrom = values.periodFrom();
		this.periodTo = values.periodTo();
		this.rulesFollowed = values.rulesFollowed();
		this.maxRiskPerTradePercent = values.maxRiskPerTradePercent();
		this.notes = values.notes();
	}

	/** The editable state of a risk review. */
	public record Values(LocalDate reviewedOn, LocalDate periodFrom, LocalDate periodTo, boolean rulesFollowed,
			BigDecimal maxRiskPerTradePercent, String notes) {
	}

}
