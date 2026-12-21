package dev.myatlas.finance.domain;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import dev.myatlas.finance.BaselineFrequency;
import dev.myatlas.finance.IncomeBasis;
import dev.myatlas.finance.IncomeKind;
import dev.myatlas.shared.money.Money;

/** An actual income source (§6.1); {@code basis} is never assumed (§12.4). */
@Entity
@Table(name = "finance_income_source")
public class IncomeSource extends BaselineItem {

	@Column(nullable = false)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private IncomeKind kind;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private IncomeBasis basis;

	protected IncomeSource() {
	}

	public IncomeSource(UUID id, UUID ownerId, UUID originImpactId) {
		super(id, ownerId, originImpactId);
	}

	public void update(int sortOrder, String name, IncomeKind kind, Money money, BaselineFrequency frequency,
			IncomeBasis basis, LocalDate effectiveFrom, LocalDate effectiveTo, String notes) {
		set(sortOrder, money, frequency, effectiveFrom, effectiveTo, notes);
		this.name = name;
		this.kind = kind;
		this.basis = basis;
	}

	public String getName() {
		return name;
	}

	public IncomeKind getKind() {
		return kind;
	}

	public IncomeBasis getBasis() {
		return basis;
	}

}
