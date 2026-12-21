package dev.myatlas.finance.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import dev.myatlas.shared.money.CurrencyCode;
import dev.myatlas.shared.money.Money;

/** One due amount of a {@code CUSTOM} impact, always in the impact's currency. */
@Embeddable
public class ScheduleItem {

	@Column(nullable = false)
	private LocalDate dueDate;

	@Column(nullable = false)
	private BigDecimal amount;

	@Column(nullable = false)
	private String currency;

	protected ScheduleItem() {
	}

	public ScheduleItem(LocalDate dueDate, Money money) {
		this.dueDate = dueDate;
		this.amount = money.amount();
		this.currency = money.currency().value();
	}

	public LocalDate getDueDate() {
		return dueDate;
	}

	public Money getMoney() {
		return new Money(amount, CurrencyCode.of(currency));
	}

}
