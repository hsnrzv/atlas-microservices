package dev.myatlas.finance.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.criteria.Predicate;

import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.finance.ImpactCategory;
import dev.myatlas.finance.ImpactState;
import dev.myatlas.finance.application.GoalImpactView.BaselineItemRef;
import dev.myatlas.finance.domain.FinanceBaseline;
import dev.myatlas.finance.domain.GoalImpact;
import dev.myatlas.finance.domain.GoalImpact.Values;
import dev.myatlas.finance.domain.GoalImpactRepository;
import dev.myatlas.finance.domain.ScheduleItem;
import dev.myatlas.goals.GoalDeleted;
import dev.myatlas.goals.GoalNodesDeleted;
import dev.myatlas.goals.GoalQueries;
import dev.myatlas.goals.GoalQueries.GoalRef;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.money.Money;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Goal financial impacts (BE-6.02): planned money effects that never change the actual baseline by themselves. */
@Service
@Transactional
public class ImpactService {

	static final Map<String, String> SORT_FIELDS = Map.of("effectiveFrom", "effectiveFrom", "title", "title",
			"createdAt", "createdAt", "updatedAt", "updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("effectiveFrom"), Sort.Order.asc("createdAt"));

	/** List filters; {@code null} or empty means any. */
	public record ImpactFilter(UUID goalId, List<ImpactState> states, List<ImpactCategory> categories) {
	}

	private final GoalImpactRepository impacts;

	private final GoalQueries goals;

	private final BaselineLinks links;

	private final BaselineService baseline;

	private final Clock clock;

	ImpactService(GoalImpactRepository impacts, GoalQueries goals, BaselineLinks links, BaselineService baseline,
			Clock clock) {
		this.impacts = impacts;
		this.goals = goals;
		this.links = links;
		this.baseline = baseline;
		this.clock = clock;
	}

	public GoalImpactView create(OwnerId owner, GoalImpactCreateRequest request) {
		GoalRef goal = goals.goal(owner, request.goalId()).orElseThrow(() -> AtlasException.notFound("Goal"));
		if (goal.status() == GoalStatus.ARCHIVED) {
			throw AtlasException.rule("An archived goal cannot get new financial impacts; restore it first.");
		}
		requireNode(owner, goal.id(), request.nodeId());
		List<FieldViolation> errors = GoalImpactRules.inputViolations(request.money(), request.confidence(),
				request.schedule());
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		Values values = new Values(request.nodeId(), request.title().strip(), request.category(),
				request.money().toMoney(), low(request.confidence()), high(request.confidence()), request.frequency(),
				schedule(request.schedule()), request.effectiveFrom(), request.effectiveTo(),
				request.state() == null ? ImpactState.PLANNED : request.state().toState(), blankToNull(request.notes()),
				request.accountCategory());
		GoalImpactRules.check(values);
		Instant now = clock.instant();
		GoalImpact impact = new GoalImpact(UUID.randomUUID(), owner.value(), goal.id(), now);
		impact.update(values, now);
		impacts.saveAndFlush(impact);
		return GoalImpactView.of(impact, null);
	}

	@Transactional(readOnly = true)
	public PageResponse<GoalImpactView> list(OwnerId owner, ImpactFilter filter, Integer page, Integer size,
			List<String> sort) {
		Pageable pageable = PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT);
		Page<GoalImpact> result = impacts.findAll(specification(owner, filter), pageable);
		Map<UUID, BaselineItemRef> realized = links.of(owner,
				result.getContent().stream().filter(i -> i.getState() == ImpactState.REALIZED).map(GoalImpact::getId)
					.toList());
		return PageResponse.of(result, impact -> GoalImpactView.of(impact, realized.get(impact.getId())));
	}

	@Transactional(readOnly = true)
	public GoalImpactView get(OwnerId owner, UUID impactId) {
		return view(owner, load(owner, impactId));
	}

	/** {@code PATCH} ({@code If-Match} required); a realised impact is frozen. */
	public GoalImpactView patch(OwnerId owner, UUID impactId, String ifMatch, GoalImpactPatch patch) {
		GoalImpact impact = load(owner, impactId);
		ETags.requireMatch(ifMatch, impact.getVersion());
		if (impact.getState() == ImpactState.REALIZED) {
			throw AtlasException.rule("A realised impact cannot be changed; edit the baseline item instead.");
		}
		List<FieldViolation> errors = new ArrayList<>();
		for (String field : List.of("title", "category", "money", "frequency", "effectiveFrom", "state")) {
			if (patch.has(field) && isNull(patch, field)) {
				errors.add(FieldViolation.of(field, "NotNull", "must not be null"));
			}
		}
		errors.addAll(GoalImpactRules.inputViolations(patch.has("money") ? patch.getMoney() : null,
				patch.has("confidence") ? patch.getConfidence() : null,
				patch.has("schedule") ? patch.getSchedule() : null));
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		if (patch.has("nodeId")) {
			requireNode(owner, impact.getGoalId(), patch.getNodeId());
		}
		Values current = impact.values();
		Values values = new Values(patch.has("nodeId") ? patch.getNodeId() : current.nodeId(),
				patch.has("title") ? patch.getTitle().strip() : current.title(),
				patch.has("category") ? patch.getCategory() : current.category(),
				patch.has("money") ? patch.getMoney().toMoney() : current.money(),
				patch.has("confidence") ? low(patch.getConfidence()) : current.low(),
				patch.has("confidence") ? high(patch.getConfidence()) : current.high(),
				patch.has("frequency") ? patch.getFrequency() : current.frequency(),
				patch.has("schedule") ? schedule(patch.getSchedule()) : current.schedule(),
				patch.has("effectiveFrom") ? patch.getEffectiveFrom() : current.effectiveFrom(),
				patch.has("effectiveTo") ? patch.getEffectiveTo() : current.effectiveTo(),
				patch.has("state") ? patch.getState().toState() : current.state(),
				patch.has("notes") ? blankToNull(patch.getNotes()) : current.notes(),
				patch.has("accountCategory") ? patch.getAccountCategory() : current.accountCategory());
		GoalImpactRules.check(values);
		impact.update(values, clock.instant());
		impacts.flush();
		return GoalImpactView.of(impact, null);
	}

	/**
	 * Realises an impact ({@code If-Match} required): links or creates the actual baseline item, marks the impact
	 * {@code REALIZED} (frozen from then on) and changes the baseline's version. One-time costs and liabilities have
	 * no baseline item.
	 */
	public GoalImpactView realize(OwnerId owner, UUID impactId, String ifMatch, RealizeImpactRequest request) {
		GoalImpact impact = load(owner, impactId);
		ETags.requireMatch(ifMatch, impact.getVersion());
		if (impact.getState() == ImpactState.REALIZED) {
			throw AtlasException.rule("The impact is already realised.");
		}
		UUID itemId = request == null ? null : request.baselineItemId();
		BaselineItemRef item = RealizedItems.typeOf(impact.getCategory()).map(type -> {
			FinanceBaseline actual = baseline.load(owner);
			BaselineItemRef ref = itemId == null ? RealizedItems.create(actual, impact, type)
					: RealizedItems.link(actual, impact, type, itemId);
			actual.touch(clock.instant());
			return ref;
		}).orElse(null);
		if (item == null && itemId != null) {
			throw AtlasException.validation("baselineItemId", "Null",
					"must be null: " + impact.getCategory() + " impacts have no baseline item");
		}
		impact.realize(clock.instant());
		impacts.flush();
		return GoalImpactView.of(impact, item);
	}

	/**
	 * {@code DELETE} ({@code If-Match} required). Deleting a realised impact keeps its baseline item (it is actual)
	 * and only clears the link, which changes the baseline's version.
	 */
	public void delete(OwnerId owner, UUID impactId, String ifMatch) {
		GoalImpact impact = load(owner, impactId);
		ETags.requireMatch(ifMatch, impact.getVersion());
		remove(owner, List.of(impact));
	}

	@EventListener
	void on(GoalDeleted event) {
		remove(event.owner(), impacts.findByOwnerIdAndGoalId(event.owner().value(), event.goalId()));
	}

	@EventListener
	void on(GoalNodesDeleted event) {
		Instant now = clock.instant();
		impacts.findByOwnerIdAndNodeIdIn(event.owner().value(), event.nodeIds())
			.forEach(impact -> impact.detachNode(now));
	}

	GoalImpact load(OwnerId owner, UUID impactId) {
		return impacts.findByIdAndOwnerId(impactId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Goal impact"));
	}

	GoalImpactView view(OwnerId owner, GoalImpact impact) {
		return GoalImpactView.of(impact,
				impact.getState() == ImpactState.REALIZED ? links.of(owner, impact.getId()) : null);
	}

	private void remove(OwnerId owner, List<GoalImpact> removed) {
		if (removed.isEmpty()) {
			return;
		}
		if (removed.stream().anyMatch(impact -> impact.getState() == ImpactState.REALIZED)) {
			baseline.load(owner).touch(clock.instant());
		}
		impacts.deleteAll(removed);
		impacts.flush();
	}

	private void requireNode(OwnerId owner, UUID goalId, UUID nodeId) {
		if (nodeId != null && !goals.hasNode(owner, goalId, nodeId)) {
			throw AtlasException.notFound("Node");
		}
	}

	private static boolean isNull(GoalImpactPatch patch, String field) {
		return switch (field) {
			case "title" -> patch.getTitle() == null;
			case "category" -> patch.getCategory() == null;
			case "money" -> patch.getMoney() == null;
			case "frequency" -> patch.getFrequency() == null;
			case "effectiveFrom" -> patch.getEffectiveFrom() == null;
			default -> patch.getState() == null;
		};
	}

	private static Money low(MoneyRangeJson range) {
		return range == null ? null : range.low().toMoney();
	}

	private static Money high(MoneyRangeJson range) {
		return range == null ? null : range.high().toMoney();
	}

	private static List<ScheduleItem> schedule(List<ScheduleItemJson> items) {
		return items == null ? List.of()
				: items.stream().map(item -> new ScheduleItem(item.date(), item.money().toMoney())).toList();
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

	private static Specification<GoalImpact> specification(OwnerId owner, ImpactFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.goalId() != null) {
				predicates.add(cb.equal(root.get("goalId"), filter.goalId()));
			}
			if (filter.states() != null && !filter.states().isEmpty()) {
				predicates.add(root.get("state").in(filter.states()));
			}
			if (filter.categories() != null && !filter.categories().isEmpty()) {
				predicates.add(root.get("category").in(filter.categories()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
