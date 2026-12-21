package dev.myatlas.finance.application;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.finance.FinanceQueries;
import dev.myatlas.finance.GoalImpactSummary;
import dev.myatlas.finance.ImpactState;
import dev.myatlas.finance.MoneySnapshot;
import dev.myatlas.finance.application.ProjectionView.CurrencyProjection;
import dev.myatlas.finance.application.ProjectionView.ProjectionFigures;
import dev.myatlas.finance.domain.GoalImpact;
import dev.myatlas.finance.domain.GoalImpactRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.money.CurrencyCode;
import dev.myatlas.shared.money.Money;
import dev.myatlas.shared.money.MoneyJson;

@Service
@Transactional(readOnly = true)
class FinanceQueryService implements FinanceQueries {

	private static final Set<ImpactState> PLANNED = Set.of(ImpactState.PLANNED, ImpactState.SCENARIO);

	private final ProjectionService projections;

	private final GoalImpactRepository impacts;

	FinanceQueryService(ProjectionService projections, GoalImpactRepository impacts) {
		this.projections = projections;
		this.impacts = impacts;
	}

	@Override
	public MoneySnapshot monthSnapshot(OwnerId owner, YearMonth month) {
		Set<UUID> planned = impacts.findByOwnerIdOrderByEffectiveFromAscCreatedAtAsc(owner.value())
			.stream()
			.filter(impact -> PLANNED.contains(impact.getState()))
			.map(GoalImpact::getId)
			.collect(Collectors.toSet());
		ProjectionView actual = projections.compute(owner, null, Set.of(), month, 1);
		ProjectionView withPlanned = planned.isEmpty() ? actual : projections.compute(owner, null, planned, month, 1);
		Map<String, ProjectionFigures> base = figures(actual);
		Map<String, ProjectionFigures> all = figures(withPlanned);
		Set<String> currencies = new TreeSet<>(base.keySet());
		currencies.addAll(all.keySet());
		if (currencies.isEmpty()) {
			return null;
		}
		return new MoneySnapshot(month.toString(), actual.baselineVersion(),
				currencies.stream().map(currency -> currencyMonth(currency, base.get(currency), all.get(currency)))
					.toList());
	}

	@Override
	public List<GoalImpactSummary> goalImpacts(OwnerId owner) {
		return impacts.findByOwnerIdOrderByEffectiveFromAscCreatedAtAsc(owner.value())
			.stream()
			.map(impact -> new GoalImpactSummary(impact.getId(), impact.getGoalId(), impact.getTitle(),
					impact.getCategory(), impact.getState(), MoneyJson.of(impact.getMoney()), impact.getFrequency(),
					impact.getEffectiveFrom(), impact.getEffectiveTo(), impact.getNotes()))
			.toList();
	}

	private static Map<String, ProjectionFigures> figures(ProjectionView projection) {
		return projection.currencies()
			.stream()
			.collect(Collectors.toMap(CurrencyProjection::currency, currency -> currency.months().get(0).figures()));
	}

	private static MoneySnapshot.CurrencyMonth currencyMonth(String currency, ProjectionFigures base,
			ProjectionFigures all) {
		CurrencyCode code = CurrencyCode.of(currency);
		MoneyJson zero = MoneyJson.of(new Money(BigDecimal.ZERO, code));
		ProjectionFigures actual = base != null ? base
				: new ProjectionFigures(zero, zero, zero, zero, zero, zero, zero);
		Function<Function<ProjectionFigures, MoneyJson>, MoneyJson> planned = line -> MoneyJson.of(new Money(
				amount(line.apply(all)).subtract(amount(line.apply(actual))), code));
		return new MoneySnapshot.CurrencyMonth(currency, actual.income(), actual.expenses(), actual.savings(),
				actual.goalIncome(), actual.goalCosts(), actual.net(), actual.netAfterSavings(),
				new MoneySnapshot.Planned(planned.apply(ProjectionFigures::goalIncome),
						planned.apply(ProjectionFigures::goalCosts), planned.apply(ProjectionFigures::savings)));
	}

	private static BigDecimal amount(MoneyJson money) {
		return money.amount();
	}

}
