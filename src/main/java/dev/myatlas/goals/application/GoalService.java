package dev.myatlas.goals.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.goals.GoalArchived;
import dev.myatlas.goals.GoalCreated;
import dev.myatlas.goals.GoalDeleted;
import dev.myatlas.goals.GoalRestored;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.GoalUpdated;
import dev.myatlas.goals.ProgressPolicy;
import dev.myatlas.goals.domain.AreaRole;
import dev.myatlas.goals.domain.ChangeLogRepository;
import dev.myatlas.goals.domain.Goal;
import dev.myatlas.goals.domain.GoalArea;
import dev.myatlas.goals.domain.GoalAreaRepository;
import dev.myatlas.goals.domain.GoalNode;
import dev.myatlas.goals.domain.GoalRepository;
import dev.myatlas.goals.domain.GoalTree;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.time.PlannedDate;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Goal use cases (API-CONTRACT §9.5, BE-3.30, BE-3.50, BE-3.61). */
@Service
@Transactional
public class GoalService {

	/** API sort field → entity property. */
	static final Map<String, String> SORT_FIELDS = Map.of("targetDate", "targetDate", "priority", "priorityRank",
			"title", "title", "createdAt", "createdAt", "updatedAt", "updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("targetDate"), Sort.Order.asc("createdAt"));

	private final GoalRepository goals;

	private final GoalAreaRepository areas;

	private final ChangeLogRepository history;

	private final GoalStateLoader loader;

	private final ChangeLog changeLog;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	GoalService(GoalRepository goals, GoalAreaRepository areas, ChangeLogRepository history, GoalStateLoader loader,
			ChangeLog changeLog, ApplicationEventPublisher events, Clock clock) {
		this.goals = goals;
		this.areas = areas;
		this.history = history;
		this.loader = loader;
		this.changeLog = changeLog;
		this.events = events;
		this.clock = clock;
	}

	/** Filters of {@code GET /goals}; all optional. */
	public record GoalFilter(List<GoalStatus> status, IkigaiAreaKey area, String q, LocalDate targetFrom,
			LocalDate targetTo) {
	}

	public GoalView create(OwnerId owner, GoalCreateRequest request) {
		Instant now = clock.instant();
		ProgressPolicy policy = request.progressPolicy() == null ? ProgressPolicy.DERIVED : request.progressPolicy();
		requireDateOrder(request.startDate(), request.targetDate(), "targetDate");
		requireManualPolicy(policy, request.manualProgressPercent());
		List<SecondaryArea> secondaries = request.secondaryAreas() == null ? List.of() : request.secondaryAreas();
		requireDistinctAreas(request.primaryAreaKey(), secondaries);
		GoalStatus status = request.status() == null ? GoalStatus.DRAFT : request.status().toStatus();
		Goal goal = new Goal(owner.value(), request.title().strip(), status, now);
		goal.setOutcome(request.outcome());
		goal.setDescription(request.description());
		goal.setPriority(request.priority());
		goal.setStartDate(request.startDate());
		goal.setTargetDate(request.targetDate());
		goal.setExpectedWeeklyEffortMinutes(request.expectedWeeklyEffortMinutes());
		goal.setProgress(policy, request.manualProgressPercent());
		goals.saveAndFlush(goal);
		writeAreas(goal.getId(), request.primaryAreaKey(), secondaries);
		changeLog.record(owner, goal.getId(), null, "GOAL_CREATED", now, "status", status);
		events.publishEvent(new GoalCreated(owner, goal.getId()));
		areas.flush();
		return loader.load(goal).toView();
	}

	@Transactional(readOnly = true)
	public PageResponse<GoalSummaryView> list(OwnerId owner, GoalFilter filter, Integer page, Integer size,
			List<String> sort) {
		Pageable pageable = PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT);
		Page<Goal> result = goals.findAll(specification(owner, filter), pageable);
		Map<UUID, GoalSummaryView> summaries = loader.loadAll(result.getContent())
			.stream()
			.map(GoalState::toSummary)
			.collect(Collectors.toMap(GoalSummaryView::id, Function.identity()));
		return PageResponse.of(result, goal -> summaries.get(goal.getId()));
	}

	@Transactional(readOnly = true)
	public GoalView get(OwnerId owner, UUID goalId) {
		return loader.load(owner, goalId).toView();
	}

	public GoalView patch(OwnerId owner, UUID goalId, String ifMatch, GoalPatch patch) {
		Goal goal = loader.goal(owner, goalId);
		ETags.requireMatch(ifMatch, goal.getVersion());
		List<FieldViolation> errors = new ArrayList<>();
		for (String field : List.of("title", "status", "progressPolicy", "primaryAreaKey")) {
			if (patch.has(field) && value(patch, field) == null) {
				errors.add(FieldViolation.of(field, "NotNull", "must not be null"));
			}
		}
		if (patch.has("title") && patch.getTitle() != null && patch.getTitle().isBlank()) {
			errors.add(FieldViolation.of("title", "NotBlank", "must not be blank"));
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		if (patch.isEmpty()) {
			return loader.load(goal).toView();
		}
		Instant now = clock.instant();
		PlannedDate start = patch.has("startDate") ? patch.getStartDate() : goal.getStartDate();
		PlannedDate target = patch.has("targetDate") ? patch.getTargetDate() : goal.getTargetDate();
		requireDateOrder(start, target, patch.has("targetDate") ? "targetDate" : "startDate");
		ProgressPolicy policy = patch.has("progressPolicy") ? patch.getProgressPolicy() : goal.getProgressPolicy();
		BigDecimal manual = patch.has("manualProgressPercent") ? patch.getManualProgressPercent()
				: policy == ProgressPolicy.MANUAL ? goal.getManualProgressPercent() : null;
		requireManualPolicy(policy, manual);
		updateAreas(goal.getId(), patch);

		if (patch.has("title")) {
			goal.setTitle(patch.getTitle().strip());
		}
		if (patch.has("outcome")) {
			goal.setOutcome(patch.getOutcome());
		}
		if (patch.has("description")) {
			goal.setDescription(patch.getDescription());
		}
		if (patch.has("priority")) {
			goal.setPriority(patch.getPriority());
		}
		if (patch.has("expectedWeeklyEffortMinutes")) {
			goal.setExpectedWeeklyEffortMinutes(patch.getExpectedWeeklyEffortMinutes());
		}
		if (!Objects.equals(start, goal.getStartDate()) || !Objects.equals(target, goal.getTargetDate())) {
			changeLog.record(owner, goalId, null, "GOAL_DATES_CHANGED", now, "startDate", start, "targetDate",
					target);
			goal.setStartDate(start);
			goal.setTargetDate(target);
		}
		if (policy != goal.getProgressPolicy() || !Objects.equals(manual, goal.getManualProgressPercent())) {
			changeLog.record(owner, goalId, null, "GOAL_PROGRESS_POLICY_CHANGED", now, "from",
					goal.getProgressPolicy(), "to", policy, "manualProgressPercent", manual);
			goal.setProgress(policy, manual);
		}
		if (patch.has("status") && patch.getStatus().toStatus() != goal.getStatus()) {
			GoalStatus previous = goal.getStatus();
			goal.changeStatus(patch.getStatus().toStatus());
			changeLog.record(owner, goalId, null, "GOAL_STATUS_CHANGED", now, "from", previous, "to",
					goal.getStatus());
		}
		goal.touch(now);
		events.publishEvent(new GoalUpdated(owner, goalId));
		goals.flush();
		return loader.load(goal).toView();
	}

	public GoalView archive(OwnerId owner, UUID goalId, String ifMatch) {
		Goal goal = loader.goal(owner, goalId);
		ETags.checkIfPresent(ifMatch, goal.getVersion());
		Instant now = clock.instant();
		if (goal.archive(now)) {
			changeLog.record(owner, goalId, null, "GOAL_ARCHIVED", now);
			goal.touch(now);
			events.publishEvent(new GoalArchived(owner, goalId));
			goals.flush();
		}
		return loader.load(goal).toView();
	}

	public GoalView restore(OwnerId owner, UUID goalId, String ifMatch) {
		Goal goal = loader.goal(owner, goalId);
		ETags.checkIfPresent(ifMatch, goal.getVersion());
		Instant now = clock.instant();
		if (goal.restore()) {
			changeLog.record(owner, goalId, null, "GOAL_RESTORED", now, "status", goal.getStatus());
			goal.touch(now);
			events.publishEvent(new GoalRestored(owner, goalId));
			goals.flush();
		}
		return loader.load(goal).toView();
	}

	/** Permanent deletion of the goal with its tree, notes, rewards, links and history (A-1). */
	public void delete(OwnerId owner, UUID goalId, String ifMatch) {
		Goal goal = loader.goal(owner, goalId);
		ETags.requireMatch(ifMatch, goal.getVersion());
		events.publishEvent(new GoalDeleted(owner, goalId));
		goals.delete(goal);
		goals.flush();
	}

	@Transactional(readOnly = true)
	public ProgressExplanationView progress(OwnerId owner, UUID goalId) {
		GoalState state = loader.load(owner, goalId);
		GoalTree tree = state.tree();
		List<ProgressExplanationView.NodeContribution> nodes = new ArrayList<>();
		for (GoalNode node : tree.nodesInTreeOrder()) {
			var contribution = tree.contribution(node);
			nodes.add(new ProgressExplanationView.NodeContribution(node.getId(), node.getParentId(),
					tree.depth(node.getId()), node.getNodeType(), node.getTitle(), node.getStatus(),
					node.getProgressPolicy(), node.getProgressWeight(), contribution.isPresent(),
					contribution.map(value -> GoalTree.percent(value, BigDecimal.ONE)).orElse(null)));
		}
		return new ProgressExplanationView(goalId, state.goal().getProgressPolicy(), tree.goalProgress(), nodes);
	}

	@Transactional(readOnly = true)
	public PageResponse<HistoryEntryView> history(OwnerId owner, UUID goalId, Integer page, Integer size) {
		loader.goal(owner, goalId);
		Pageable pageable = PageRequests.of(page, size, null, Map.of(), Sort.by(Sort.Order.desc("occurredAt")));
		return PageResponse.of(history.findByGoalId(goalId, pageable), changeLog::view);
	}

	// ---- areas --------------------------------------------------------------------------------------------

	private void updateAreas(UUID goalId, GoalPatch patch) {
		if (!patch.has("primaryAreaKey") && !patch.has("secondaryAreas")) {
			return;
		}
		List<GoalArea> rows = areas.findByGoalId(goalId);
		IkigaiAreaKey primary = patch.has("primaryAreaKey") ? patch.getPrimaryAreaKey()
				: rows.stream().filter(GoalArea::isPrimary).map(GoalArea::getAreaKey).findFirst().orElseThrow();
		List<SecondaryArea> secondaries;
		if (patch.has("secondaryAreas")) {
			secondaries = patch.getSecondaryAreas() == null ? List.of() : patch.getSecondaryAreas();
		}
		else {
			secondaries = rows.stream()
				.filter(row -> !row.isPrimary() && row.getAreaKey() != primary)
				.map(row -> new SecondaryArea(row.getAreaKey(), row.getWeight()))
				.toList();
		}
		requireDistinctAreas(primary, secondaries);
		areas.deleteAll(rows);
		areas.flush();
		writeAreas(goalId, primary, secondaries);
	}

	private void writeAreas(UUID goalId, IkigaiAreaKey primary, List<SecondaryArea> secondaries) {
		List<GoalArea> rows = new ArrayList<>();
		rows.add(new GoalArea(goalId, primary, AreaRole.PRIMARY, null));
		secondaries.forEach(area -> rows.add(new GoalArea(goalId, area.areaKey(), AreaRole.SECONDARY,
				area.weight())));
		areas.saveAll(rows);
	}

	// ---- rules --------------------------------------------------------------------------------------------

	private static void requireDistinctAreas(IkigaiAreaKey primary, List<SecondaryArea> secondaries) {
		Set<IkigaiAreaKey> seen = new HashSet<>(Set.of(primary));
		for (SecondaryArea area : secondaries) {
			if (!seen.add(area.areaKey())) {
				throw AtlasException.rule("Life Dimension " + area.areaKey()
						+ " is assigned twice; a secondary dimension must differ from the primary and the others.");
			}
		}
	}

	static void requireDateOrder(PlannedDate start, PlannedDate end, String field) {
		if (start != null && end != null && start.date().isAfter(end.date())) {
			throw AtlasException.rule("The start date must not be after the " + field + ".");
		}
	}

	static void requireManualPolicy(ProgressPolicy policy, BigDecimal manualPercent) {
		if (manualPercent != null && policy != ProgressPolicy.MANUAL) {
			throw AtlasException.rule("manualProgressPercent requires progressPolicy MANUAL.");
		}
	}

	private static Object value(GoalPatch patch, String field) {
		return switch (field) {
			case "title" -> patch.getTitle();
			case "status" -> patch.getStatus();
			case "progressPolicy" -> patch.getProgressPolicy();
			case "primaryAreaKey" -> patch.getPrimaryAreaKey();
			default -> throw new IllegalArgumentException(field);
		};
	}

	// ---- list filter --------------------------------------------------------------------------------------

	private static Specification<Goal> specification(OwnerId owner, GoalFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.status() == null || filter.status().isEmpty()) {
				predicates.add(cb.notEqual(root.get("status"), GoalStatus.ARCHIVED));
			}
			else {
				predicates.add(root.get("status").in(filter.status()));
			}
			if (filter.area() != null) {
				Subquery<UUID> assigned = query.subquery(UUID.class);
				var area = assigned.from(GoalArea.class);
				assigned.select(area.get("goalId"))
					.where(cb.equal(area.get("goalId"), root.get("id")), cb.equal(area.get("areaKey"), filter.area()));
				predicates.add(cb.exists(assigned));
			}
			if (filter.q() != null && !filter.q().isBlank()) {
				String pattern = "%" + escapeLike(filter.q().strip().toLowerCase(Locale.ROOT)) + "%";
				predicates.add(cb.or(cb.like(cb.lower(root.get("title")), pattern, '\\'),
						cb.like(cb.lower(root.get("outcome")), pattern, '\\'),
						cb.like(cb.lower(root.get("description")), pattern, '\\')));
			}
			if (filter.targetFrom() != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("targetDate"), filter.targetFrom()));
			}
			if (filter.targetTo() != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("targetDate"), filter.targetTo()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

	private static String escapeLike(String value) {
		return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
