package dev.myatlas.property.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.myatlas.property.application.PropertyEvaluator.Cost;
import dev.myatlas.property.application.PropertyEvaluator.Input;
import dev.myatlas.property.application.PropertyEvaluator.Loan;
import dev.myatlas.property.application.PropertyEvaluator.Result;
import dev.myatlas.property.domain.CostItemKind;
import dev.myatlas.property.domain.RepaymentType;

class PropertyEvaluatorTest {

	private static final List<Cost> COSTS = List.of(new Cost(CostItemKind.ONE_TIME, dec("13200")),
			new Cost(CostItemKind.ONE_TIME, dec("2400")), new Cost(CostItemKind.MONTHLY, dec("120")),
			new Cost(CostItemKind.YEARLY, dec("600")));

	private static final Loan ANNUITY = new Loan(dec("190000"), dec("3.6"), 360, RepaymentType.ANNUITY);

	@Test
	void everyFormulaWithAnAnnuityLoan() {
		Result result = PropertyEvaluator.evaluate(new Input(dec("240000"), dec("850"), dec("4"), COSTS, ANNUITY));

		assertThat(result.oneTimeCosts()).isEqualByComparingTo("15600");
		assertThat(result.monthlyCosts()).isEqualByComparingTo("120");
		assertThat(result.yearlyCosts()).isEqualByComparingTo("600");
		assertThat(result.acquisitionCost()).isEqualTo(dec("255600.00"));
		assertThat(result.equity()).isEqualTo(dec("65600.00"));
		// 190000 * 0.003 / (1 - 1.003^-360) = 863.8261…
		assertThat(result.monthlyPayment()).isEqualTo(dec("863.83"));
		assertThat(result.monthlyOperatingCost()).isEqualTo(dec("170.00"));
		assertThat(result.effectiveMonthlyRent()).isEqualTo(dec("816.00"));
		// 816 - 170 - 863.8261… = -217.8261…
		assertThat(result.monthlyCashFlowBeforeTax()).isEqualTo(dec("-217.83"));
		assertThat(result.grossYieldPercent()).isEqualTo(dec("4.25"));
		// (816 - 170) * 12 / 255600 * 100 = 3.0328…
		assertThat(result.netYieldBeforeFinancingPercent()).isEqualTo(dec("3.03"));
		assertThat(result.missingInputs()).isEmpty();
	}

	@Test
	void zeroInterestRepaysThePrincipalInEqualParts() {
		Loan loan = new Loan(dec("100000"), BigDecimal.ZERO, 240, RepaymentType.ANNUITY);
		assertThat(PropertyEvaluator.monthlyPayment(loan)).isEqualByComparingTo("416.6666666666666666666666666666667");
		Result result = PropertyEvaluator.evaluate(new Input(dec("100000"), null, null, List.of(), loan));
		assertThat(result.monthlyPayment()).isEqualTo(dec("416.67"));
		assertThat(result.equity()).isEqualTo(dec("0.00"));
	}

	@Test
	void interestOnlyPaysTheMonthlyInterest() {
		Loan loan = new Loan(dec("190000"), dec("3.6"), 120, RepaymentType.INTEREST_ONLY);
		Result result = PropertyEvaluator.evaluate(new Input(dec("240000"), dec("850"), dec("0"), List.of(), loan));
		assertThat(result.monthlyPayment()).isEqualTo(dec("570.00"));
		assertThat(result.monthlyCashFlowBeforeTax()).isEqualTo(dec("280.00"));
		Loan free = new Loan(dec("190000"), BigDecimal.ZERO, 120, RepaymentType.INTEREST_ONLY);
		assertThat(PropertyEvaluator.monthlyPayment(free)).isEqualByComparingTo("0");
	}

	@Test
	void withoutFinancingThePaymentIsZeroAndTheEquityIsTheAcquisitionCost() {
		Result result = PropertyEvaluator.evaluate(new Input(dec("240000"), dec("850"), dec("4"), COSTS, null));
		assertThat(result.monthlyPayment()).isEqualTo(dec("0.00"));
		assertThat(result.equity()).isEqualTo(dec("255600.00"));
		assertThat(result.monthlyCashFlowBeforeTax()).isEqualTo(dec("646.00"));
	}

	@Test
	void missingInputsAreNamedAndBlockOnlyTheValuesThatNeedThem() {
		Result none = PropertyEvaluator.evaluate(new Input(null, null, null, COSTS, ANNUITY));
		assertThat(none.missingInputs()).containsExactly("purchasePrice", "expectedMonthlyRent", "vacancyPercent");
		assertThat(none.acquisitionCost()).isNull();
		assertThat(none.equity()).isNull();
		assertThat(none.effectiveMonthlyRent()).isNull();
		assertThat(none.monthlyCashFlowBeforeTax()).isNull();
		assertThat(none.grossYieldPercent()).isNull();
		assertThat(none.netYieldBeforeFinancingPercent()).isNull();
		assertThat(none.monthlyPayment()).isEqualTo(dec("863.83"));
		assertThat(none.monthlyOperatingCost()).isEqualTo(dec("170.00"));

		Result noVacancy = PropertyEvaluator.evaluate(new Input(dec("240000"), dec("850"), null, COSTS, null));
		assertThat(noVacancy.missingInputs()).containsExactly("vacancyPercent");
		assertThat(noVacancy.grossYieldPercent()).isEqualTo(dec("4.25"));
		assertThat(noVacancy.effectiveMonthlyRent()).isNull();
		assertThat(noVacancy.netYieldBeforeFinancingPercent()).isNull();
	}

	@Test
	void aZeroPriceIsReportedAndDoesNotDivideByZero() {
		Result result = PropertyEvaluator.evaluate(new Input(BigDecimal.ZERO, dec("850"), dec("0"), List.of(), null));
		assertThat(result.missingInputs()).containsExactly("purchasePrice");
		assertThat(result.grossYieldPercent()).isNull();
		assertThat(result.netYieldBeforeFinancingPercent()).isNull();
		assertThat(result.acquisitionCost()).isEqualTo(dec("0.00"));
	}

	@Test
	void resultsAreRoundedHalfEvenOnlyAtTheEnd() {
		// 0.30 / 12 = 0.025 -> 0.02 (half-even), 0.90 / 12 = 0.075 -> 0.08
		assertThat(operating("0.30")).isEqualTo(dec("0.02"));
		assertThat(operating("0.90")).isEqualTo(dec("0.08"));
		// three monthly costs of 0.004 sum to 0.012 before rounding (0.01, not 3 x 0.00)
		List<Cost> small = List.of(new Cost(CostItemKind.MONTHLY, dec("0.004")),
				new Cost(CostItemKind.MONTHLY, dec("0.004")), new Cost(CostItemKind.MONTHLY, dec("0.004")));
		Result result = PropertyEvaluator.evaluate(new Input(null, dec("10.005"), dec("0"), small, null));
		assertThat(result.monthlyOperatingCost()).isEqualTo(dec("0.01"));
		// 10.005 - 0.012 = 9.993 -> 9.99
		assertThat(result.monthlyCashFlowBeforeTax()).isEqualTo(dec("9.99"));
		assertThat(result.effectiveMonthlyRent()).isEqualTo(dec("10.00"));
	}

	private static BigDecimal operating(String yearly) {
		return PropertyEvaluator
			.evaluate(new Input(null, null, null, List.of(new Cost(CostItemKind.YEARLY, dec(yearly))), null))
			.monthlyOperatingCost();
	}

	private static BigDecimal dec(String value) {
		return new BigDecimal(value);
	}

}
