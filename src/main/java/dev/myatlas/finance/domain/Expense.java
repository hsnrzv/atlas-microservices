package dev.myatlas.finance.domain;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import dev.myatlas.finance.BaselineFrequency;
import dev.myatlas.finance.ExpenseCategory;
import dev.myatlas.shared.money.Money;

/** An actual recurring expense (§6.1). */
@Entity
@Table(name = "finance_expense")
public class Expense extends BaselineItem {

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ExpenseCategory category;

	private String name;

	protected Expense() {
	}

	public Expense(UUID id, UUID ownerId, UUID originImpactId) {
		super(id, ownerId, originImpactId);
	}

	public void update(int sortOrder, ExpenseCategory category, String name, Money money,
			BaselineFrequency frequency, LocalDate effectiveFrom, LocalDate effectiveTo, String notes) {
		set(sortOrder, money, frequency, effectiveFrom, effectiveTo, notes);
		this.category = category;
		this.name = name;
	}

	public ExpenseCategory getCategory() {
		return category;
	}

	public String getName() {
		return name;
	}

}
