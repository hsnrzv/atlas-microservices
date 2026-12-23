package dev.myatlas.freelance.application;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;

import dev.myatlas.finance.GoalImpactSummary;
import dev.myatlas.finance.ImpactCategory;
import dev.myatlas.finance.ImpactState;
import dev.myatlas.freelance.domain.FreelanceProjectStage;
import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.Money;
import dev.myatlas.shared.money.MoneyJson;

/** Builds {@link FreelanceSummary} from plain inputs (BE-8.36); no I/O. */
final class FreelanceSummaryCalculator {

	/** The profile's target and goal; every field may be {@code null}. */
	record Target(Money targetMonthlyIncome, LocalDate targetDate, Integer desiredProjectCount, UUID goalId) {

		static final Target NONE = new Target(null, null, null, null);

	}

	/** A project with its stored income links. */
	record Project(UUID id, String name, FreelanceProjectStage stage, UUID goalId, Set<UUID> incomeImpactIds) {
	}

	private static final Comparator<GoalImpactSummary> IMPACT_ORDER = Comparator
		.comparing((GoalImpactSummary impact) -> impact.effectiveFrom().earliestDay())
		.thenComparing(GoalImpactSummary::title, String.CASE_INSENSITIVE_ORDER)
		.thenComparing(GoalImpactSummary::impactId);

	private static final Comparator<Project> PROJECT_ORDER = Comparator.comparing(Project::stage)
		.thenComparing(Project::name, String.CASE_INSENSITIVE_ORDER)
		.thenComparing(Project::id);

	private FreelanceSummaryCalculator() {
	}

	/**
	 * @param minutesInPeriod minutes logged per project in the period (absent means none)
	 * @param impacts the owner's finance goal impacts; only {@code INCOME} ones are used
	 */
	static FreelanceSummary summarise(LocalDate from, LocalDate to, Target target, List<Project> projects,
			Map<UUID, Long> minutesInPeriod, List<GoalImpactSummary> impacts) {
		Map<UUID, GoalImpactSummary> income = new HashMap<>();
		impacts.stream()
			.filter(impact -> impact.category() == ImpactCategory.INCOME)
			.forEach(impact -> income.put(impact.impactId(), impact));

		Map<FreelanceProjectStage, Long> byStage = new EnumMap<>(FreelanceProjectStage.class);
		for (FreelanceProjectStage stage : FreelanceProjectStage.values()) {
			byStage.put(stage, 0L);
		}
		Set<UUID> linked = new HashSet<>();
		List<GoalImpactSummary> counted = new ArrayList<>();
		List<FreelanceSummaryProject> rows = new ArrayList<>();
		for (Project project : projects.stream().sorted(PROJECT_ORDER).toList()) {
			byStage.merge(project.stage(), 1L, Long::sum);
			List<GoalImpactSummary> own = project.incomeImpactIds()
				.stream()
				.filter(linked::add)
				.map(income::get)
				.filter(Objects::nonNull)
				.sorted(IMPACT_ORDER)
				.toList();
			counted.addAll(own);
			long minutes = minutesInPeriod.getOrDefault(project.id(), 0L);
			boolean activeInPeriod = minutes > 0 || own.stream().anyMatch(impact -> inPeriod(impact, from, to));
			if (!project.stage().isClosed() || activeInPeriod) {
				rows.add(new FreelanceSummaryProject(project.id(), project.name(), project.stage(), project.goalId(),
						minutes, list(own, FreelanceSummaryCalculator::isExpected),
						list(own, FreelanceSummaryCalculator::isRealised)));
			}
		}
		List<GoalImpactSummary> unassigned = target.goalId() == null ? List.of()
				: income.values()
					.stream()
					.filter(impact -> target.goalId().equals(impact.goalId()) && !linked.contains(impact.impactId()))
					.sorted(IMPACT_ORDER)
					.toList();
		counted.addAll(unassigned);

		List<GoalImpactSummary> monthly = counted.stream()
			.filter(impact -> impact.frequency() == Frequency.MONTHLY && inPeriod(impact, from, to))
			.toList();
		return new FreelanceSummary(from, to, MoneyJson.of(target.targetMonthlyIncome()), target.targetDate(),
				target.desiredProjectCount(), byStage.get(FreelanceProjectStage.ACTIVE), byStage, rows,
				unassigned.stream().map(FreelanceSummaryIncome::of).toList(),
				totals(monthly, FreelanceSummaryCalculator::isExpected),
				totals(monthly, FreelanceSummaryCalculator::isRealised));
	}

	/**
	 * Whether the impact applies to a day of the period: from its effective start to its effective end, a one-time
	 * impact without an end on its start only.
	 */
	static boolean inPeriod(GoalImpactSummary impact, LocalDate from, LocalDate to) {
		LocalDate start = impact.effectiveFrom().earliestDay();
		LocalDate end = impact.effectiveTo() != null ? impact.effectiveTo().latestDay()
				: impact.frequency() == Frequency.ONE_TIME ? impact.effectiveFrom().latestDay() : null;
		return !start.isAfter(to) && (end == null || !end.isBefore(from));
	}

	private static boolean isExpected(GoalImpactSummary impact) {
		return impact.state() != ImpactState.REALIZED;
	}

	private static boolean isRealised(GoalImpactSummary impact) {
		return impact.state() == ImpactState.REALIZED;
	}

	private static List<FreelanceSummaryIncome> list(List<GoalImpactSummary> impacts,
			Predicate<GoalImpactSummary> filter) {
		return impacts.stream().filter(filter).map(FreelanceSummaryIncome::of).toList();
	}

	private static List<MoneyJson> totals(List<GoalImpactSummary> impacts, Predicate<GoalImpactSummary> filter) {
		Map<String, Money> sums = new TreeMap<>();
		impacts.stream().filter(filter).map(impact -> impact.money().toMoney()).forEach(money -> sums
			.merge(money.currency().value(), money, Money::add));
		return sums.values().stream().map(MoneyJson::of).toList();
	}

}
