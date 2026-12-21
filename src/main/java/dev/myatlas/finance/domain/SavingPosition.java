package dev.myatlas.finance.domain;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import dev.myatlas.finance.BaselineFrequency;
import dev.myatlas.finance.SavingCategory;
import dev.myatlas.finance.SavingKind;
import dev.myatlas.shared.money.Money;

/** A saving or investment balance (valued on a date) or a recurring contribution (§6.1). */
@Entity
@Table(name = "finance_saving_position")
public class SavingPosition extends BaselineItem {

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private SavingCategory category;

	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private SavingKind kind;

	private LocalDate valuationDate;

	protected SavingPosition() {
	}

	public SavingPosition(UUID id, UUID ownerId, UUID originImpactId) {
		super(id, ownerId, originImpactId);
	}

	public void update(int sortOrder, SavingCategory category, String name, SavingKind kind, Money money,
			BaselineFrequency frequency, LocalDate valuationDate, LocalDate effectiveFrom, LocalDate effectiveTo,
			String notes) {
		set(sortOrder, money, frequency, effectiveFrom, effectiveTo, notes);
		this.category = category;
		this.name = name;
		this.kind = kind;
		this.valuationDate = valuationDate;
	}

	public SavingCategory getCategory() {
		return category;
	}

	public String getName() {
		return name;
	}

	public SavingKind getKind() {
		return kind;
	}

	public LocalDate getValuationDate() {
		return valuationDate;
	}

}
