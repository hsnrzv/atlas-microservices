package dev.myatlas.capacity.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.capacity.domain.GoalPlan;
import dev.myatlas.capacity.domain.GoalPlanRepository;
import dev.myatlas.capacity.domain.TimePlan;
import dev.myatlas.capacity.domain.TimePlanRepository;
import dev.myatlas.goals.GoalDeleted;
import dev.myatlas.goals.GoalNodesDeleted;
import dev.myatlas.goals.GoalQueries;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;

/**
 * Time plans per goal (BE-6.12). The root row is created on the first write; a {@code PUT} replaces all entries.
 * Goal and node deletions in the goals module remove the plan or the node entries in the same transaction.
 */
@Service
@Transactional
public class PlanService {

	static final int MAX_ENTRIES = 100;

	private final GoalPlanRepository plans;

	private final TimePlanRepository entries;

	private final GoalQueries goals;

	private final JdbcClient jdbc;

	private final Clock clock;

	PlanService(GoalPlanRepository plans, TimePlanRepository entries, GoalQueries goals, JdbcClient jdbc,
			Clock clock) {
		this.plans = plans;
		this.entries = entries;
		this.goals = goals;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public PlanView get(OwnerId owner, UUID goalId) {
		requireGoal(owner, goalId);
		long version = plans.findByGoalIdAndOwnerId(goalId, owner.value()).map(GoalPlan::getVersion).orElse(0L);
		return view(goalId, version);
	}

	/** {@code PUT /capacity/plans/{goalId}} ({@code If-Match} required; {@code "0"} before the first write). */
	public PlanView replace(OwnerId owner, UUID goalId, String ifMatch, PlanRequest request) {
		requireGoal(owner, goalId);
		ensureRoot(owner, goalId);
		GoalPlan plan = plans.findByGoalIdAndOwnerId(goalId, owner.value()).orElseThrow();
		ETags.requireMatch(ifMatch, plan.getVersion());
		validate(owner, goalId, request.entries());
		entries.deleteByGoalId(goalId);
		entries.saveAll(request.entries()
			.stream()
			.map(entry -> new TimePlan(goalId, entry.nodeId(), entry.minutesPerWeek(), entry.periodFrom(),
					entry.periodTo(), entry.notes()))
			.toList());
		plan.touch(clock.instant());
		plans.flush();
		return view(goalId, plan.getVersion());
	}

	@EventListener
	public void on(GoalDeleted event) {
		plans.deleteByGoalIdAndOwnerId(event.goalId(), event.owner().value());
	}

	@EventListener
	public void on(GoalNodesDeleted event) {
		if (event.nodeIds().isEmpty() || entries.deleteByGoalIdAndNodeIdIn(event.goalId(), event.nodeIds()) == 0) {
			return;
		}
		plans.findByGoalIdAndOwnerId(event.goalId(), event.owner().value())
			.ifPresent(plan -> plan.touch(clock.instant()));
		plans.flush();
	}

	private void validate(OwnerId owner, UUID goalId, List<PlanEntryRequest> requested) {
		List<FieldViolation> errors = new ArrayList<>();
		Map<UUID, Boolean> nodes = new HashMap<>();
		for (int i = 0; i < requested.size(); i++) {
			PlanEntryRequest entry = requested.get(i);
			String path = "entries[" + i + "]";
			if (entry.periodTo() != null && entry.periodTo().isBefore(entry.periodFrom())) {
				errors.add(FieldViolation.of(path + ".periodTo", "InvalidRange", "must not be before periodFrom"));
			}
			if (entry.nodeId() != null
					&& !nodes.computeIfAbsent(entry.nodeId(), node -> goals.hasNode(owner, goalId, node))) {
				errors.add(FieldViolation.of(path + ".nodeId", "NotFound", "is not a node of the goal"));
			}
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
	}

	private void requireGoal(OwnerId owner, UUID goalId) {
		if (goals.goal(owner, goalId).isEmpty()) {
			throw AtlasException.notFound("Goal");
		}
	}

	private PlanView view(UUID goalId, long version) {
		return new PlanView(goalId, entries.findByGoalId(goalId).stream().map(PlanView.Entry::of).toList(), version);
	}

	private void ensureRoot(OwnerId owner, UUID goalId) {
		Timestamp now = Timestamp.from(clock.instant());
		jdbc.sql("""
				insert into capacity_goal_plan (goal_id, owner_id, created_at, updated_at, version)
				values (:goal, :owner, :now, :now, 0)
				on conflict (goal_id) do nothing""")
			.param("goal", goalId)
			.param("owner", owner.value())
			.param("now", now)
			.update();
	}

}
