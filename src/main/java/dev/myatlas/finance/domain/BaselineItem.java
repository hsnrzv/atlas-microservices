package dev.myatlas.finance.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import dev.myatlas.finance.BaselineFrequency;
import dev.myatlas.shared.money.CurrencyCode;
import dev.myatlas.shared.money.Money;

/**
 * Common part of the actual baseline items: money, frequency, period, notes and the goal impact it realises
 * ({@code originImpactId}, BE-6.03). Part of the {@link FinanceBaseline} aggregate, which owns the version.
 */
@MappedSuperclass
public abstract class BaselineItem {

	@Id
	private UUID id;

	@Column(name = "owner_id", insertable = false, updatable = false)
	private UUID ownerId;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private int sortOrder;

	@Column(nullable = false)
	private BigDecimal amount;

	@Column(nullable = false)
	private String currency;

	@Enumerated(EnumType.STRING)
	private BaselineFrequency frequency;

	private LocalDate effectiveFrom;

	private LocalDate effectiveTo;

	private String notes;

	private UUID originImpactId;

	protected BaselineItem() {
	}

	protected BaselineItem(UUID id, UUID ownerId, UUID originImpactId) {
		this.id = id;
		this.ownerId = ownerId;
		this.originImpactId = originImpactId;
	}

	protected void set(int sortOrder, Money money, BaselineFrequency frequency, LocalDate effectiveFrom,
			LocalDate effectiveTo, String notes) {
		this.sortOrder = sortOrder;
		this.amount = money.amount();
		this.currency = money.currency().value();
		this.frequency = frequency;
		this.effectiveFrom = effectiveFrom;
		this.effectiveTo = effectiveTo;
		this.notes = notes;
	}

	public UUID getId() {
		return id;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	public void moveTo(int sortOrder) {
		this.sortOrder = sortOrder;
	}

	public Money getMoney() {
		return new Money(amount, CurrencyCode.of(currency));
	}

	public BaselineFrequency getFrequency() {
		return frequency;
	}

	public LocalDate getEffectiveFrom() {
		return effectiveFrom;
	}

	public LocalDate getEffectiveTo() {
		return effectiveTo;
	}

	public String getNotes() {
		return notes;
	}

	/** Links this actual item to the goal impact it realises (BE-6.03). */
	public void realises(UUID impactId) {
		this.originImpactId = impactId;
	}

	public UUID getOriginImpactId() {
		return originImpactId;
	}

}
