package dev.myatlas.freelance.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.myatlas.finance.GoalImpactSummary;
import dev.myatlas.finance.ImpactCategory;
import dev.myatlas.finance.ImpactState;
import dev.myatlas.freelance.application.FreelanceSummaryCalculator.Project;
import dev.myatlas.freelance.application.FreelanceSummaryCalculator.Target;
import dev.myatlas.freelance.domain.FreelanceProjectStage;
import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.Money;
import dev.myatlas.shared.money.MoneyJson;
import dev.myatlas.shared.time.DatePrecision;
import dev.myatlas.shared.time.PlannedDate;

class FreelanceSummaryCalculatorTest {

	private static final LocalDate FROM = LocalDate.of(2026, 3, 1);

	private static final LocalDate TO = LocalDate.of(2026, 3, 31);

	private static final UUID GOAL = UUID.randomUUID();

	@Test
	void splitsLinkedIncomeIntoExpectedAndRealisedAndTotalsMonthlyPerCurrency() {
		GoalImpactSummary retainer = income("Retainer", ImpactState.COMMITTED, "1000", "EUR", Frequency.MONTHLY,
				"2026-01-01", null);
		GoalImpactSummary paid = income("Paid retainer", ImpactState.REALIZED, "400", "EUR", Frequency.MONTHLY,
				"2026-02-01", null);
		GoalImpactSummary usd = income("US client", ImpactState.PLANNED, "300", "USD", Frequency.MONTHLY,
				"2026-03-01", null);
		GoalImpactSummary bonus = income("Bonus", ImpactState.PLANNED, "5000", "EUR", Frequency.ONE_TIME,
				"2026-03-15", null);
		GoalImpactSummary ended = income("Ended", ImpactState.REALIZED, "999", "EUR", Frequency.MONTHLY,
				"2025-01-01", "2026-02-28");
		Project shop = project("Shop", FreelanceProjectStage.ACTIVE, retainer, paid, bonus, ended);
		Project app = project("App", FreelanceProjectStage.ACTIVE, usd);

		FreelanceSummary summary = FreelanceSummaryCalculator.summarise(FROM, TO, Target.NONE, List.of(shop, app),
				Map.of(shop.id(), 90L), List.of(retainer, paid, usd, bonus, ended));

		assertThat(summary.projects()).extracting(FreelanceSummaryProject::name).containsExactly("App", "Shop");
		FreelanceSummaryProject row = summary.projects().get(1);
		assertThat(row.minutesInPeriod()).isEqualTo(90);
		assertThat(row.expected()).extracting(FreelanceSummaryIncome::title).containsExactly("Retainer", "Bonus");
		assertThat(row.realised()).extracting(FreelanceSummaryIncome::title).containsExactly("Ended", "Paid retainer");
		assertThat(summary.expectedMonthly()).containsExactly(money("1000", "EUR"), money("300", "USD"));
		assertThat(summary.realisedMonthly()).containsExactly(money("400", "EUR"));
	}

	@Test
	void listsUnassignedIncomeOfTheProfileGoalOnceAndIgnoresOtherCategoriesAndGoals() {
		GoalImpactSummary linked = income("Linked", ImpactState.PLANNED, "100", "EUR", Frequency.MONTHLY,
				"2026-01-01", null);
		GoalImpactSummary loose = income("Loose", ImpactState.PLANNED, "50", "EUR", Frequency.MONTHLY, "2026-01-01",
				null);
		GoalImpactSummary otherGoal = new GoalImpactSummary(UUID.randomUUID(), UUID.randomUUID(), "Other goal",
				ImpactCategory.INCOME, ImpactState.PLANNED, MoneyJson.of(Money.of("70", "EUR")), Frequency.MONTHLY,
				PlannedDate.day(LocalDate.of(2026, 1, 1)), null, null);
		GoalImpactSummary expense = new GoalImpactSummary(UUID.randomUUID(), GOAL, "Laptop", ImpactCategory.EXPENSE,
				ImpactState.PLANNED, MoneyJson.of(Money.of("1500", "EUR")), Frequency.MONTHLY,
				PlannedDate.day(LocalDate.of(2026, 1, 1)), null, null);
		Project project = project("P", FreelanceProjectStage.LEAD, linked);
		Target target = new Target(Money.of("2000", "EUR"), LocalDate.of(2027, 1, 1), 2, GOAL);

		FreelanceSummary summary = FreelanceSummaryCalculator.summarise(FROM, TO, target, List.of(project), Map.of(),
				List.of(linked, loose, otherGoal, expense));

		assertThat(summary.unassignedIncome()).extracting(FreelanceSummaryIncome::title).containsExactly("Loose");
		assertThat(summary.projects().getFirst().expected()).extracting(FreelanceSummaryIncome::title)
			.containsExactly("Linked");
		assertThat(summary.expectedMonthly()).containsExactly(money("150", "EUR"));
		assertThat(summary.targetMonthlyIncome()).isEqualTo(money("2000", "EUR"));
		assertThat(summary.desiredProjectCount()).isEqualTo(2);
	}

	@Test
	void countsEveryStageAndHidesClosedProjectsWithoutActivityInThePeriod() {
		GoalImpactSummary march = income("March invoice", ImpactState.REALIZED, "800", "EUR", Frequency.ONE_TIME,
				"2026-03-10", null);
		GoalImpactSummary january = income("January invoice", ImpactState.REALIZED, "800", "EUR",
				Frequency.ONE_TIME, "2026-01-10", null);
		Project paidNow = project("Paid now", FreelanceProjectStage.COMPLETED, march);
		Project paidBefore = project("Paid before", FreelanceProjectStage.COMPLETED, january);
		Project worked = project("Worked", FreelanceProjectStage.LOST);
		Project idle = project("Idle", FreelanceProjectStage.LOST);
		Project active = project("Active", FreelanceProjectStage.ACTIVE);
		Project paused = project("Paused", FreelanceProjectStage.PAUSED);

		FreelanceSummary summary = FreelanceSummaryCalculator.summarise(FROM, TO, Target.NONE,
				List.of(paidNow, paidBefore, worked, idle, active, paused), Map.of(worked.id(), 30L),
				List.of(march, january));

		assertThat(summary.projects()).extracting(FreelanceSummaryProject::name)
			.containsExactly("Active", "Paused", "Paid now", "Worked");
		assertThat(summary.projectsByStage()).containsExactly(Map.entry(FreelanceProjectStage.LEAD, 0L),
				Map.entry(FreelanceProjectStage.PROPOSED, 0L), Map.entry(FreelanceProjectStage.ACTIVE, 1L),
				Map.entry(FreelanceProjectStage.PAUSED, 1L), Map.entry(FreelanceProjectStage.COMPLETED, 2L),
				Map.entry(FreelanceProjectStage.LOST, 2L));
		assertThat(summary.activeProjectCount()).isOne();
		assertThat(summary.expectedMonthly()).isEmpty();
		assertThat(summary.realisedMonthly()).isEmpty();
	}

	@Test
	void anImpactAppliesFromItsStartToItsEnd() {
		assertThat(FreelanceSummaryCalculator.inPeriod(
				income("Open", ImpactState.PLANNED, "1", "EUR", Frequency.MONTHLY, "2025-01-01", null), FROM, TO))
			.isTrue();
		assertThat(FreelanceSummaryCalculator.inPeriod(
				income("Later", ImpactState.PLANNED, "1", "EUR", Frequency.MONTHLY, "2026-04-01", null), FROM, TO))
			.isFalse();
		assertThat(FreelanceSummaryCalculator.inPeriod(new GoalImpactSummary(UUID.randomUUID(), GOAL, "Month",
				ImpactCategory.INCOME, ImpactState.PLANNED, MoneyJson.of(Money.of("1", "EUR")), Frequency.ONE_TIME,
				PlannedDate.of(LocalDate.of(2026, 2, 1), DatePrecision.QUARTER), null, null), FROM, TO)).isTrue();
	}

	private static GoalImpactSummary income(String title, ImpactState state, String amount, String currency,
			Frequency frequency, String from, String to) {
		return new GoalImpactSummary(UUID.randomUUID(), GOAL, title, ImpactCategory.INCOME, state,
				MoneyJson.of(Money.of(amount, currency)), frequency, PlannedDate.day(LocalDate.parse(from)),
				to == null ? null : PlannedDate.day(LocalDate.parse(to)), null);
	}

	private static Project project(String name, FreelanceProjectStage stage, GoalImpactSummary... income) {
		return new Project(UUID.randomUUID(), name, stage, null,
				Set.copyOf(Arrays.stream(income).map(GoalImpactSummary::impactId).toList()));
	}

	private static MoneyJson money(String amount, String currency) {
		return MoneyJson.of(Money.of(amount, currency));
	}

}
