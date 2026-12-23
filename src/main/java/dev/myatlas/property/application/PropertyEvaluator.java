package dev.myatlas.property.application;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import dev.myatlas.property.domain.CostItemKind;
import dev.myatlas.property.domain.RepaymentType;

/**
 * The deterministic evaluation of a candidate (BE-8.43, API-CONTRACT §9.14). Pure: it uses only the owner's inputs,
 * calculates with 34 significant digits and rounds every result half-even to 2 places at the end. A result whose
 * input is missing is {@code null} and the input is named in {@link Result#missingInputs()}.
 * <ul>
 * <li>{@code acquisitionCost} = purchase price + one-time costs</li>
 * <li>{@code equity} = acquisition cost − principal (principal 0 without a financing option)</li>
 * <li>{@code monthlyPayment}: annuity {@code P·r / (1 − (1 + r)^−n)} with {@code r} = annual % / 12 / 100, or
 * {@code P / n} when {@code r = 0}; interest only {@code P·r}; 0 without a financing option</li>
 * <li>{@code monthlyOperatingCost} = monthly costs + yearly costs / 12</li>
 * <li>{@code effectiveMonthlyRent} = rent × (1 − vacancy % / 100)</li>
 * <li>{@code monthlyCashFlowBeforeTax} = effective rent − operating cost − payment</li>
 * <li>{@code grossYieldPercent} = rent × 12 / purchase price × 100</li>
 * <li>{@code netYieldBeforeFinancingPercent} = (effective rent − operating cost) × 12 / acquisition cost × 100</li>
 * </ul>
 */
public final class PropertyEvaluator {

	/** Version of the formulas above; changes when a formula changes. */
	public static final String CALCULATION_VERSION = "1";

	public static final String PURCHASE_PRICE = "purchasePrice";

	public static final String EXPECTED_MONTHLY_RENT = "expectedMonthlyRent";

	public static final String VACANCY_PERCENT = "vacancyPercent";

	private static final MathContext MATH = MathContext.DECIMAL128;

	private static final BigDecimal TWELVE = BigDecimal.valueOf(12);

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private PropertyEvaluator() {
	}

	/** A cost item. */
	public record Cost(CostItemKind kind, BigDecimal amount) {
	}

	/** A loan: principal, nominal annual interest in percent, term in months and repayment type. */
	public record Loan(BigDecimal principal, BigDecimal annualInterestPercent, int termMonths,
			RepaymentType repayment) {
	}

	/** The owner's inputs; {@code loan} is {@code null} for a purchase without financing. */
	public record Input(BigDecimal purchasePrice, BigDecimal expectedMonthlyRent, BigDecimal vacancyPercent,
			List<Cost> costs, Loan loan) {
	}

	/**
	 * The results (rounded to 2 places, {@code null} when blocked), the cost sums as entered and the names of the
	 * missing inputs in a fixed order.
	 */
	public record Result(BigDecimal oneTimeCosts, BigDecimal monthlyCosts, BigDecimal yearlyCosts,
			BigDecimal acquisitionCost, BigDecimal equity, BigDecimal monthlyPayment, BigDecimal monthlyOperatingCost,
			BigDecimal effectiveMonthlyRent, BigDecimal monthlyCashFlowBeforeTax, BigDecimal grossYieldPercent,
			BigDecimal netYieldBeforeFinancingPercent, List<String> missingInputs) {
	}

	public static Result evaluate(Input input) {
		BigDecimal oneTime = sum(input.costs(), CostItemKind.ONE_TIME);
		BigDecimal monthly = sum(input.costs(), CostItemKind.MONTHLY);
		BigDecimal yearly = sum(input.costs(), CostItemKind.YEARLY);
		BigDecimal price = input.purchasePrice();
		BigDecimal rent = input.expectedMonthlyRent();
		BigDecimal vacancy = input.vacancyPercent();

		BigDecimal acquisition = price == null ? null : price.add(oneTime, MATH);
		BigDecimal principal = input.loan() == null ? BigDecimal.ZERO : input.loan().principal();
		BigDecimal equity = acquisition == null ? null : acquisition.subtract(principal, MATH);
		BigDecimal payment = monthlyPayment(input.loan());
		BigDecimal operating = monthly.add(yearly.divide(TWELVE, MATH), MATH);
		BigDecimal effectiveRent = rent == null || vacancy == null ? null
				: rent.multiply(BigDecimal.ONE.subtract(vacancy.divide(HUNDRED, MATH), MATH), MATH);
		BigDecimal cashFlow = effectiveRent == null ? null
				: effectiveRent.subtract(operating, MATH).subtract(payment, MATH);
		BigDecimal grossYield = rent == null || !positive(price) ? null
				: rent.multiply(TWELVE, MATH).divide(price, MATH).multiply(HUNDRED, MATH);
		BigDecimal netYield = effectiveRent == null || !positive(acquisition) ? null
				: effectiveRent.subtract(operating, MATH)
					.multiply(TWELVE, MATH)
					.divide(acquisition, MATH)
					.multiply(HUNDRED, MATH);

		List<String> missing = new ArrayList<>();
		if (!positive(price)) {
			missing.add(PURCHASE_PRICE);
		}
		if (rent == null) {
			missing.add(EXPECTED_MONTHLY_RENT);
		}
		if (vacancy == null) {
			missing.add(VACANCY_PERCENT);
		}
		return new Result(oneTime, monthly, yearly, round(acquisition), round(equity), round(payment),
				round(operating), round(effectiveRent), round(cashFlow), round(grossYield), round(netYield),
				List.copyOf(missing));
	}

	/** The monthly loan payment; 0 without a loan. */
	static BigDecimal monthlyPayment(Loan loan) {
		if (loan == null) {
			return BigDecimal.ZERO;
		}
		BigDecimal p = loan.principal();
		BigDecimal r = loan.annualInterestPercent().divide(TWELVE, MATH).divide(HUNDRED, MATH);
		if (loan.repayment() == RepaymentType.INTEREST_ONLY) {
			return p.multiply(r, MATH);
		}
		if (r.signum() == 0) {
			return p.divide(BigDecimal.valueOf(loan.termMonths()), MATH);
		}
		BigDecimal discount = BigDecimal.ONE.divide(BigDecimal.ONE.add(r, MATH).pow(loan.termMonths(), MATH), MATH);
		return p.multiply(r, MATH).divide(BigDecimal.ONE.subtract(discount, MATH), MATH);
	}

	private static BigDecimal sum(List<Cost> costs, CostItemKind kind) {
		return costs.stream()
			.filter(cost -> cost.kind() == kind)
			.map(Cost::amount)
			.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private static boolean positive(BigDecimal value) {
		return value != null && value.signum() > 0;
	}

	private static BigDecimal round(BigDecimal value) {
		return value == null ? null : value.setScale(2, RoundingMode.HALF_EVEN);
	}

}
