package dev.myatlas.relationship.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.relationship.domain.GoalLink;
import dev.myatlas.relationship.domain.LivingArrangement;
import dev.myatlas.relationship.domain.LivingPlan;
import dev.myatlas.relationship.domain.LivingPlanRepository;
import dev.myatlas.relationship.domain.LivingPlanStatus;
import dev.myatlas.relationship.domain.Requirement;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.time.DatePrecision;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Living plans with their embedded requirements (BE-8.51). */
@Service
@Transactional
public class LivingPlanService {

	/** Filters of {@code GET /relationship/living-plans}; {@code null} or empty means any. */
	public record PlanFilter(List<LivingPlanStatus> statuses, UUID goalId) {
	}

	static final Map<String, String> SORT_FIELDS = Map.of("title", "title", "createdAt", "createdAt", "updatedAt",
			"updatedAt", "targetDate", "targetDate");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id"));

	private final LivingPlanRepository plans;

	private final GoalLinks links;

	private final Clock clock;

	LivingPlanService(LivingPlanRepository plans, GoalLinks links, Clock clock) {
		this.plans = plans;
		this.links = links;
		this.clock = clock;
	}

	public LivingPlanView create(OwnerId owner, LivingPlanRequest request) {
		LivingPlan plan = new LivingPlan(owner.value(), values(owner, request, GoalLink.NONE), clock.instant());
		plans.saveAndFlush(plan);
		return LivingPlanView.of(plan);
	}

	@Transactional(readOnly = true)
	public PageResponse<LivingPlanView> list(OwnerId owner, PlanFilter filter, Integer page, Integer size,
			List<String> sort) {
		return PageResponse.of(
				plans.findAll(specification(owner, filter), PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)),
				LivingPlanView::of);
	}

	@Transactional(readOnly = true)
	public LivingPlanView get(OwnerId owner, UUID livingPlanId) {
		return LivingPlanView.of(load(owner, livingPlanId));
	}

	/** {@code PUT} ({@code If-Match} required); replaces the requirements too. */
	public LivingPlanView replace(OwnerId owner, UUID livingPlanId, String ifMatch, LivingPlanRequest request) {
		LivingPlan plan = load(owner, livingPlanId);
		ETags.requireMatch(ifMatch, plan.getVersion());
		plan.edit(values(owner, request, plan.getGoalLink()), clock.instant());
		plans.flush();
		return LivingPlanView.of(plan);
	}

	/** {@code DELETE} ({@code If-Match} required); the requirements go with the plan. */
	public void delete(OwnerId owner, UUID livingPlanId, String ifMatch) {
		LivingPlan plan = load(owner, livingPlanId);
		ETags.requireMatch(ifMatch, plan.getVersion());
		plans.delete(plan);
		plans.flush();
	}

	LivingPlan load(OwnerId owner, UUID livingPlanId) {
		return plans.findByIdAndOwnerId(livingPlanId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Living plan"));
	}

	private LivingPlan.Values values(OwnerId owner, LivingPlanRequest request, GoalLink current) {
		List<FieldViolation> errors = new ArrayList<>();
		if (request.currentArrangement() == request.targetArrangement()
				&& request.targetArrangement() != LivingArrangement.OTHER) {
			errors.add(FieldViolation.of("targetArrangement", "Different",
					"must differ from currentArrangement unless either is OTHER"));
		}
		if (request.targetDate() != null && request.targetDate().precision() == DatePrecision.APPROXIMATE) {
			errors.add(FieldViolation.of("targetDate.precision", "InvalidEnum",
					"must be one of DAY, MONTH, QUARTER, YEAR"));
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		List<RequirementJson> requirements = request.requirements() == null ? List.of() : request.requirements();
		if (requirements.size() > LivingPlan.MAX_REQUIREMENTS) {
			throw AtlasException.rule("A living plan has at most " + LivingPlan.MAX_REQUIREMENTS + " requirements.");
		}
		GoalLink link = links.resolve(owner, request.goalId(), request.nodeId(), current);
		LivingPlanStatus status = request.status() == null ? LivingPlanStatus.EXPLORING : request.status();
		List<Requirement.Item> items = requirements.stream().map(RequirementJson::toItem).toList();
		return new LivingPlan.Values(request.title().strip(), request.currentArrangement(),
				request.targetArrangement(), request.targetDate(), status, link, GoalLinks.text(request.notes()),
				items);
	}

	private static Specification<LivingPlan> specification(OwnerId owner, PlanFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.goalId() != null) {
				predicates.add(cb.equal(root.get("goalId"), filter.goalId()));
			}
			if (filter.statuses() != null && !filter.statuses().isEmpty()) {
				predicates.add(root.get("status").in(filter.statuses()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
