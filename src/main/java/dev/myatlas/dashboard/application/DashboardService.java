package dev.myatlas.dashboard.application;

import static java.time.DayOfWeek.MONDAY;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.capacity.CapacityQueries;
import dev.myatlas.capacity.CapacitySummary;
import dev.myatlas.finance.FinanceQueries;
import dev.myatlas.goals.AvailabilityState;
import dev.myatlas.goals.GoalQueries;
import dev.myatlas.goals.GoalQueries.GoalSnapshot;
import dev.myatlas.goals.GoalQueries.NodeSnapshot;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.Progress;
import dev.myatlas.ikigai.IkigaiArea;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.ikigai.LifeDimensions;
import dev.myatlas.profile.ProfileQueries;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;

/** Computes the dashboard per request from the published module queries (B-13). */
@Service
@Transactional
public class DashboardService {

	public static final int DEFAULT_HORIZON_DAYS = 30;

	static final int MAX_HORIZON_DAYS = 365;

	static final int MAX_KEY_DATES = 5;

	static final int MAX_IN_PROGRESS = 10;

	static final int MAX_ACHIEVEMENTS = 10;

	static final String NEXT_AVAILABLE_NODE = "NEXT_AVAILABLE_NODE";

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private final GoalQueries goals;

	private final LifeDimensions lifeDimensions;

	private final ProfileQueries profile;

	private final FinanceQueries finance;

	private final CapacityQueries capacity;

	private final Clock clock;

	DashboardService(GoalQueries goals, LifeDimensions lifeDimensions, ProfileQueries profile, FinanceQueries finance,
			CapacityQueries capacity, Clock clock) {
		this.goals = goals;
		this.lifeDimensions = lifeDimensions;
		this.profile = profile;
		this.finance = finance;
		this.capacity = capacity;
		this.clock = clock;
	}

	public DashboardView dashboard(OwnerId owner, int horizonDays) {
		if (horizonDays < 1 || horizonDays > MAX_HORIZON_DAYS) {
			throw AtlasException.validation("horizonDays", "Range",
					"must be between 1 and " + MAX_HORIZON_DAYS);
		}
		LocalDate today = LocalDate.now(clock.withZone(ZoneId.of(profile.preferences(owner).timezone())));
		List<GoalSnapshot> visible = goals.snapshots(owner, EnumSet.complementOf(EnumSet.of(GoalStatus.ARCHIVED)));
		List<GoalSnapshot> active = visible.stream().filter(goal -> goal.status() == GoalStatus.ACTIVE).toList();
		List<DashboardView.ActiveGoal> activeGoals = active.stream().map(DashboardService::activeGoal).toList();
		return new DashboardView(today, focus(active),
				new DashboardView.Summary(active.size(),
						activeGoals.stream().mapToInt(DashboardView.ActiveGoal::achievedWaypoints).sum()),
				lifeBalance(owner, active), activeGoals, deadlines(active, today, today.plusDays(horizonDays)),
				inProgress(active), finance.monthSnapshot(owner, YearMonth.from(today)),
				timeCapacity(capacity.weekSummary(owner, today.with(TemporalAdjusters.previousOrSame(MONDAY)))),
				achievements(visible));
	}

	/** The week's capacity, or {@code null} while there is nothing to show (no availability, commitments or plans). */
	private static DashboardView.TimeCapacity timeCapacity(CapacitySummary week) {
		if (week.availableMinutes() == null && week.commitments().isEmpty() && week.plans().isEmpty()
				&& week.unplannedEstimates().isEmpty()) {
			return null;
		}
		return new DashboardView.TimeCapacity(week.weekStart(), week.weekEnd(), week.availableMinutes(),
				week.committedMinutes(), week.plannedMinutes(), week.freeMinutes(),
				week.unplannedEstimates()
					.stream()
					.mapToInt(CapacitySummary.UnplannedEstimate::expectedWeeklyEffortMinutes)
					.sum(),
				week.conflicts());
	}

	/** The next node of the first active goal (plan order) that is not locked, else of the first one. */
	private static DashboardView.Focus focus(List<GoalSnapshot> active) {
		List<GoalSnapshot> withNext = active.stream().filter(goal -> goal.nextNode() != null).toList();
		return withNext.stream()
			.filter(goal -> goal.nextNode().availability() != AvailabilityState.LOCKED)
			.findFirst()
			.or(() -> withNext.stream().findFirst())
			.map(goal -> new DashboardView.Focus(goal.id(), goal.nextNode().id(), goal.nextNode().title(),
					NEXT_AVAILABLE_NODE))
			.orElse(null);
	}

	private static DashboardView.ActiveGoal activeGoal(GoalSnapshot goal) {
		NodeSnapshot next = goal.nextNode();
		DashboardView.NextNode nextNode = next == null ? null
				: new DashboardView.NextNode(next.id(), next.title(), next.nodeType(), next.status(),
						new DashboardView.Availability(next.availability()), next.dueDate(), next.progress());
		List<DashboardView.KeyDate> keyDates = goal.nodes()
			.stream()
			.filter(node -> node.depth() == 1 && node.nodeType().isWaypoint() && isOpen(node))
			.limit(MAX_KEY_DATES)
			.map(node -> new DashboardView.KeyDate(node.id(), node.title(), node.dueDate()))
			.toList();
		return new DashboardView.ActiveGoal(goal.id(), goal.title(), goal.primaryAreaKey(), goal.progress(),
				achievedWaypoints(goal), nextNode, keyDates, goal.targetDate(), goal.reward());
	}

	private static int achievedWaypoints(GoalSnapshot goal) {
		return (int) goal.nodes()
			.stream()
			.filter(node -> node.nodeType().isWaypoint() && node.status() == NodeStatus.COMPLETED)
			.count();
	}

	/** Visible areas in display order; progress is the weighted average of measurable active goals (FQ-2). */
	private List<DashboardView.LifeBalanceEntry> lifeBalance(OwnerId owner, List<GoalSnapshot> active) {
		List<DashboardView.LifeBalanceEntry> entries = new ArrayList<>();
		for (IkigaiArea area : lifeDimensions.areas(owner)) {
			if (area.hidden()) {
				continue;
			}
			int count = 0;
			BigDecimal weighted = BigDecimal.ZERO;
			BigDecimal weights = BigDecimal.ZERO;
			for (GoalSnapshot goal : active) {
				BigDecimal weight = weight(goal, area.key());
				if (weight == null) {
					continue;
				}
				count++;
				if (goal.progress() != null) {
					weighted = weighted.add(goal.progress().percent().multiply(weight));
					weights = weights.add(weight);
				}
			}
			Progress progress = weights.signum() == 0 ? null
					: Progress.percentOnly(weighted.divide(weights, 1, RoundingMode.HALF_EVEN).min(HUNDRED));
			entries.add(new DashboardView.LifeBalanceEntry(area.key(), area.label(), count, progress));
		}
		return entries;
	}

	/** The goal's weight in the area: 1 as primary, the secondary weight (default 1), or {@code null}. */
	private static BigDecimal weight(GoalSnapshot goal, IkigaiAreaKey key) {
		if (goal.primaryAreaKey() == key) {
			return BigDecimal.ONE;
		}
		return goal.secondaryAreas()
			.stream()
			.filter(share -> share.areaKey() == key)
			.findFirst()
			.map(share -> share.weight() == null ? BigDecimal.ONE : share.weight())
			.orElse(null);
	}

	/** Open nodes of active goals whose due period overlaps {@code [today, until]}, earliest first. */
	private static List<DashboardView.Deadline> deadlines(List<GoalSnapshot> active, LocalDate today,
			LocalDate until) {
		List<DashboardView.Deadline> deadlines = new ArrayList<>();
		for (GoalSnapshot goal : active) {
			for (NodeSnapshot node : goal.nodes()) {
				if (isOpen(node) && node.dueDate() != null && !node.dueDate().latestDay().isBefore(today)
						&& !node.dueDate().earliestDay().isAfter(until)) {
					deadlines.add(new DashboardView.Deadline(goal.id(), node.id(), node.title(), node.dueDate()));
				}
			}
		}
		deadlines.sort(Comparator.comparing((DashboardView.Deadline deadline) -> deadline.dueDate().earliestDay())
			.thenComparing(deadline -> deadline.dueDate().latestDay()));
		return deadlines;
	}

	/** Steps in progress of active goals, newest change first (FQ-4). */
	private static List<DashboardView.NodeRef> inProgress(List<GoalSnapshot> active) {
		record Candidate(GoalSnapshot goal, NodeSnapshot node) {
		}
		return active.stream()
			.flatMap(goal -> goal.nodes().stream().map(node -> new Candidate(goal, node)))
			.filter(candidate -> candidate.node().nodeType() == NodeType.TASK
					&& candidate.node().status() == NodeStatus.IN_PROGRESS)
			.sorted(Comparator.comparing((Candidate candidate) -> candidate.node().updatedAt()).reversed())
			.limit(MAX_IN_PROGRESS)
			.map(candidate -> new DashboardView.NodeRef(candidate.goal().id(), candidate.node().id(),
					candidate.node().title(), candidate.node().nodeType()))
			.toList();
	}

	/** Completed nodes of non-archived goals, newest first. */
	private static List<DashboardView.Achievement> achievements(List<GoalSnapshot> visible) {
		return visible.stream()
			.flatMap(goal -> goal.nodes()
				.stream()
				.filter(node -> node.status() == NodeStatus.COMPLETED && node.completedAt() != null)
				.map(node -> new DashboardView.Achievement(goal.id(), node.id(), node.title(), node.nodeType(),
						node.completedAt())))
			.sorted(Comparator.comparing(DashboardView.Achievement::completedAt).reversed())
			.limit(MAX_ACHIEVEMENTS)
			.toList();
	}

	private static boolean isOpen(NodeSnapshot node) {
		return !node.status().satisfiesDependency();
	}

}
