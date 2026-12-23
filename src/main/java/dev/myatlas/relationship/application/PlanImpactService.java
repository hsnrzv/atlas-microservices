package dev.myatlas.relationship.application;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.finance.FinanceQueries;
import dev.myatlas.relationship.domain.LivingPlan;
import dev.myatlas.shared.OwnerId;

/**
 * The finance impacts of a living plan's goal (BE-8.52): moving costs, deposit, new rent. Read only through
 * {@link FinanceQueries}; nothing is copied or written to finance.
 */
@Service
@Transactional(readOnly = true)
public class PlanImpactService {

	private final LivingPlanService plans;

	private final FinanceQueries finance;

	PlanImpactService(LivingPlanService plans, FinanceQueries finance) {
		this.plans = plans;
		this.finance = finance;
	}

	/** All categories and states, in finance's order (by effective date); empty without a goal. */
	public List<PlanImpactView> impacts(OwnerId owner, UUID livingPlanId) {
		LivingPlan plan = plans.load(owner, livingPlanId);
		UUID goalId = plan.getGoalLink().goalId();
		if (goalId == null) {
			return List.of();
		}
		return finance.goalImpacts(owner)
			.stream()
			.filter(impact -> goalId.equals(impact.goalId()))
			.map(PlanImpactView::of)
			.toList();
	}

}
