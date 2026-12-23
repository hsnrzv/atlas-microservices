package dev.myatlas.property.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.shared.Ids;

/**
 * A property the owner considers, with their own assumptions: price, area, expected rent and vacancy, all amounts in
 * {@link #getCurrency() one currency} and dated by the estimate date. Information only; never part of finance.
 */
@Entity
@Table(name = "property_candidate")
public class PropertyCandidate {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String title;

	private String locationLabel;

	private String listingUrl;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PropertyCandidateStage stage;

	@Column(nullable = false)
	private String currency;

	private BigDecimal purchasePrice;

	private BigDecimal livingAreaSqm;

	private BigDecimal expectedMonthlyRent;

	private BigDecimal vacancyPercent;

	private LocalDate estimateDate;

	private UUID goalId;

	private UUID nodeId;

	private String notes;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected PropertyCandidate() {
	}

	public PropertyCandidate(UUID ownerId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.createdAt = now;
		this.updatedAt = now;
		apply(values);
	}

	public UUID getId() {
		return id;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public String getTitle() {
		return title;
	}

	public String getLocationLabel() {
		return locationLabel;
	}

	public String getListingUrl() {
		return listingUrl;
	}

	public PropertyCandidateStage getStage() {
		return stage;
	}

	public String getCurrency() {
		return currency;
	}

	public BigDecimal getPurchasePrice() {
		return purchasePrice;
	}

	public BigDecimal getLivingAreaSqm() {
		return livingAreaSqm;
	}

	public BigDecimal getExpectedMonthlyRent() {
		return expectedMonthlyRent;
	}

	public BigDecimal getVacancyPercent() {
		return vacancyPercent;
	}

	public LocalDate getEstimateDate() {
		return estimateDate;
	}

	public GoalLink getGoalLink() {
		return new GoalLink(goalId, nodeId);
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

	/** Marks the candidate as changed, so its version increments once per write. */
	private void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	private void apply(Values values) {
		this.title = values.title();
		this.locationLabel = values.locationLabel();
		this.listingUrl = values.listingUrl();
		this.stage = values.stage();
		this.currency = values.currency();
		this.purchasePrice = values.purchasePrice();
		this.livingAreaSqm = values.livingAreaSqm();
		this.expectedMonthlyRent = values.expectedMonthlyRent();
		this.vacancyPercent = values.vacancyPercent();
		this.estimateDate = values.estimateDate();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.notes = values.notes();
	}

	/** The editable state of a candidate. */
	public record Values(String title, String locationLabel, String listingUrl, PropertyCandidateStage stage,
			String currency, BigDecimal purchasePrice, BigDecimal livingAreaSqm, BigDecimal expectedMonthlyRent,
			BigDecimal vacancyPercent, LocalDate estimateDate, GoalLink link, String notes) {
	}

}
