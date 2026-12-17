package dev.myatlas.finance.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.finance.ImpactState;
import dev.myatlas.finance.SavingKind;
import dev.myatlas.finance.application.ProjectionCalculator.Due;
import dev.myatlas.finance.application.ProjectionView.CurrencyProjection;
import dev.myatlas.finance.application.ProjectionView.ExclusionReason;
import dev.myatlas.finance.application.ProjectionView.MonthAmount;
import dev.myatlas.finance.application.ProjectionView.ProjectionFigures;
import dev.myatlas.finance.application.ProjectionView.ProjectionInput;
import dev.myatlas.finance.application.ProjectionView.ProjectionInputType;
import dev.myatlas.finance.application.ProjectionView.ProjectionLine;
import dev.myatlas.finance.application.ProjectionView.ProjectionMonth;
import dev.myatlas.finance.application.ProjectionView.ScenarioRef;
import dev.myatlas.finance.domain.BaselineItem;
import dev.myatlas.finance.domain.FinanceBaseline;
import dev.myatlas.finance.domain.FinanceBaselineRepository;
import dev.myatlas.finance.domain.GoalImpact;
import dev.myatlas.finance.domain.GoalImpactRepository;
import dev.myatlas.finance.domain.SavingPosition;
import dev.myatlas.finance.domain.Scenario;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.money.CurrencyCode;
import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.Money;
import dev.myatlas.shared.money.MoneyJson;

/**
 * Monthly cash-flow projections (BE-6.05, §7.3): the actual baseline plus the goal impacts that count, per currency.
 * Without a scenario only {@code COMMITTED} impacts count; a scenario adds its selected {@code PLANNED} and
 * {@code SCENARIO} impacts. Realised impacts never count (their baseline item does).
 */
@Service
@Transactional(readOnly = true)
public class ProjectionService {

	public static final int DEFAULT_MONTHS = 12;

	public static final int MAX_MONTHS = 120;

	static final List<String> ASSUMPTIONS = List.of(
			"Amounts are projected as entered: no inflation, raises, interest, returns or taxes are applied.",
			"Each currency is projected separately; amounts in different currencies are never converted or added.",
			"Recurring amounts occur on their start date and every week, month, quarter or year after it (month ends "
					+ "are clamped) until their end date; CUSTOM impacts occur on their scheduled due dates.",
			"Goal impacts count when COMMITTED or selected by the scenario; realised impacts count only through "
					+ "their baseline item.",
			"Income counts with the basis it was entered with (gross, net or unknown); nothing is converted.",
			"Saving balances, assets and liabilities are stock values and not part of the cash flow.",
			"This is not a tax calculation, investment advice or a guaranteed forecast.");

	private record Candidate(ProjectionInputType type, UUID id, String name, String category, UUID goalId,
			ImpactState state, Money money, Frequency frequency, LocalDate from, LocalDate to, List<Due> schedule,
			long version, ProjectionLine line, ExclusionReason excluded) {
	}

	private final FinanceBaselineRepository baselines;

	private final GoalImpactRepository impacts;

	private final ScenarioService scenarios;

	private final Clock clock;

	ProjectionService(FinanceBaselineRepository baselines, GoalImpactRepository impacts, ScenarioService scenarios,
			Clock clock) {
		this.baselines = baselines;
		this.impacts = impacts;
		this.scenarios = scenarios;
		this.clock = clock;
	}

	/**
	 * @param from {@code YYYY-MM}, default the current month (UTC)
	 * @param months 1 to {@value #MAX_MONTHS}, default {@value #DEFAULT_MONTHS}
	 */
	public ProjectionView project(OwnerId owner, UUID scenarioId, String from, Integer months) {
		YearMonth start = parseFrom(from);
		int count = months == null ? DEFAULT_MONTHS : months;
		if (count < 1 || count > MAX_MONTHS) {
			throw AtlasException.validation("months", "Range", "must be between 1 and " + MAX_MONTHS);
		}
		Scenario scenario = scenarioId == null ? null : scenarios.load(owner, scenarioId);
		return compute(owner, scenario, scenario == null ? Set.of() : new HashSet<>(scenario.getImpactIds()), start,
				count);
	}

	/**
	 * The projection with the baseline, committed impacts and the {@code selected} planned or scenario impacts
	 * ({@code scenario} only labels the result and the exclusion reasons).
	 */
	ProjectionView compute(OwnerId owner, Scenario scenario, Set<UUID> selected, YearMonth start, int count) {
		FinanceBaseline baseline = baselines.findById(owner.value()).orElse(null);
		long baselineVersion = baseline == null ? 0 : baseline.getVersion();
		List<Candidate> candidates = new ArrayList<>();
		if (baseline != null) {
			baseline.incomeSources().forEach(item -> candidates.add(baselineInput(item,
					ProjectionInputType.INCOME_SOURCE, item.getName(), item.getKind().name(), baselineVersion,
					ProjectionLine.INCOME, null)));
			baseline.expenses().forEach(item -> candidates.add(baselineInput(item, ProjectionInputType.EXPENSE,
					item.getName(), item.getCategory().name(), baselineVersion, ProjectionLine.EXPENSES, null)));
			baseline.savingPositions().forEach(item -> candidates.add(saving(item, baselineVersion)));
		}
		impacts.findByOwnerIdOrderByEffectiveFromAscCreatedAtAsc(owner.value())
			.forEach(impact -> candidates.add(impactInput(impact, scenario != null, selected)));

		Map<String, BigDecimal[][]> lines = new TreeMap<>();
		List<ProjectionInput> inputs = new ArrayList<>();
		for (Candidate candidate : candidates) {
			Map<YearMonth, BigDecimal> amounts = candidate.excluded() != null ? Map.of()
					: ProjectionCalculator.amounts(candidate.money().amount(), candidate.frequency(), candidate.from(),
							candidate.to(), candidate.schedule(), start, count);
			ExclusionReason excluded = candidate.excluded() != null ? candidate.excluded()
					: amounts.isEmpty() ? ExclusionReason.OUTSIDE_PERIOD : null;
			String currency = candidate.money().currency().value();
			if (excluded == null) {
				BigDecimal[] line = lines.computeIfAbsent(currency, c -> zeros(count))[candidate.line().ordinal()];
				amounts.forEach((month, amount) -> {
					int index = (int) start.until(month, ChronoUnit.MONTHS);
					line[index] = line[index].add(amount);
				});
			}
			inputs.add(new ProjectionInput(candidate.type(), candidate.id(), candidate.name(), candidate.category(),
					candidate.goalId(), candidate.state(), MoneyJson.of(candidate.money()), candidate.frequency(),
					candidate.from(), candidate.to(), candidate.version(), excluded == null ? candidate.line() : null,
					excluded, amounts.entrySet()
						.stream()
						.map(entry -> new MonthAmount(entry.getKey().toString(),
								MoneyJson.of(new Money(entry.getValue(), candidate.money().currency()))))
						.toList()));
		}

		List<CurrencyProjection> currencies = lines.entrySet()
			.stream()
			.map(entry -> currency(entry.getKey(), entry.getValue(), start, count))
			.toList();
		ScenarioRef scenarioRef = scenario == null ? null
				: new ScenarioRef(scenario.getId(), scenario.getName(), scenario.getAssumptionNotes(),
						scenario.getVersion());
		return new ProjectionView(start.toString(), count, scenarioRef, baselineVersion, ProjectionCalculator.VERSION,
				currencies, inputs, ASSUMPTIONS);
	}

	private YearMonth parseFrom(String from) {
		if (from == null || from.isBlank()) {
			return YearMonth.now(clock);
		}
		try {
			if (from.matches("\\d{4}-\\d{2}")) {
				return YearMonth.parse(from);
			}
		}
		catch (DateTimeParseException ex) {
			// reported below
		}
		throw AtlasException.validation("from", "Pattern", "must be a month as YYYY-MM");
	}

	private static Candidate baselineInput(BaselineItem item, ProjectionInputType type, String name,
			String category, long version, ProjectionLine line, ExclusionReason excluded) {
		Frequency frequency = item.getFrequency() == null ? null : item.getFrequency().toFrequency();
		return new Candidate(type, item.getId(), name, category, null, null, item.getMoney(), frequency,
				item.getEffectiveFrom(), item.getEffectiveTo(), List.of(), version, line, excluded);
	}

	private static Candidate saving(SavingPosition item, long version) {
		boolean balance = item.getKind() == SavingKind.BALANCE;
		return baselineInput(item, ProjectionInputType.SAVING_POSITION, item.getName(), item.getCategory().name(),
				version, ProjectionLine.SAVINGS, balance ? ExclusionReason.NOT_CASH_FLOW : null);
	}

	private static Candidate impactInput(GoalImpact impact, boolean withScenario, Set<UUID> selected) {
		ExclusionReason excluded = null;
		if (impact.getState() == ImpactState.REALIZED) {
			excluded = ExclusionReason.REALIZED;
		}
		else if (!impact.getCategory().isCashFlow()) {
			excluded = ExclusionReason.NOT_CASH_FLOW;
		}
		else if (impact.getState() != ImpactState.COMMITTED && !selected.contains(impact.getId())) {
			excluded = withScenario ? ExclusionReason.NOT_IN_SCENARIO : ExclusionReason.NOT_COMMITTED;
		}
		ProjectionLine line = switch (impact.getCategory()) {
			case INCOME -> ProjectionLine.GOAL_INCOME;
			case SAVINGS -> ProjectionLine.SAVINGS;
			default -> ProjectionLine.GOAL_COSTS;
		};
		List<Due> schedule = impact.getSchedule()
			.stream()
			.map(item -> new Due(item.getDueDate(), item.getMoney().amount()))
			.toList();
		return new Candidate(ProjectionInputType.GOAL_IMPACT, impact.getId(), impact.getTitle(),
				impact.getCategory().name(), impact.getGoalId(), impact.getState(), impact.getMoney(),
				impact.getFrequency(), impact.getEffectiveFrom().earliestDay(),
				impact.getEffectiveTo() == null ? null : impact.getEffectiveTo().latestDay(), schedule,
				impact.getVersion(), line, excluded);
	}

	private static BigDecimal[][] zeros(int months) {
		BigDecimal[][] lines = new BigDecimal[ProjectionLine.values().length][months];
		for (BigDecimal[] line : lines) {
			Arrays.fill(line, BigDecimal.ZERO);
		}
		return lines;
	}

	private static CurrencyProjection currency(String currency, BigDecimal[][] lines, YearMonth start, int months) {
		List<ProjectionMonth> result = new ArrayList<>();
		BigDecimal[] totals = new BigDecimal[ProjectionLine.values().length];
		Arrays.fill(totals, BigDecimal.ZERO);
		for (int i = 0; i < months; i++) {
			BigDecimal[] month = new BigDecimal[totals.length];
			for (int line = 0; line < totals.length; line++) {
				month[line] = lines[line][i];
				totals[line] = totals[line].add(month[line]);
			}
			result.add(new ProjectionMonth(start.plusMonths(i).toString(), figures(currency, month)));
		}
		return new CurrencyProjection(currency, result, figures(currency, totals));
	}

	private static ProjectionFigures figures(String currency, BigDecimal[] line) {
		Map<ProjectionLine, BigDecimal> values = new EnumMap<>(ProjectionLine.class);
		for (ProjectionLine name : ProjectionLine.values()) {
			values.put(name, line[name.ordinal()]);
		}
		BigDecimal net = values.get(ProjectionLine.INCOME)
			.subtract(values.get(ProjectionLine.EXPENSES))
			.subtract(values.get(ProjectionLine.GOAL_COSTS))
			.add(values.get(ProjectionLine.GOAL_INCOME));
		BigDecimal afterSavings = net.subtract(values.get(ProjectionLine.SAVINGS));
		return new ProjectionFigures(money(values.get(ProjectionLine.INCOME), currency),
				money(values.get(ProjectionLine.EXPENSES), currency), money(values.get(ProjectionLine.SAVINGS), currency),
				money(values.get(ProjectionLine.GOAL_INCOME), currency),
				money(values.get(ProjectionLine.GOAL_COSTS), currency), money(net, currency),
				money(afterSavings, currency));
	}

	private static MoneyJson money(BigDecimal amount, String currency) {
		return MoneyJson.of(new Money(amount, CurrencyCode.of(currency)));
	}

}
