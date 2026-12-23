package dev.myatlas.export.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.finance.FinanceQueries;
import dev.myatlas.finance.GoalImpactSummary;
import dev.myatlas.goals.GoalQueries;
import dev.myatlas.goals.GoalQueries.AreaShare;
import dev.myatlas.goals.GoalQueries.GoalSnapshot;
import dev.myatlas.goals.GoalQueries.NodeSnapshot;
import dev.myatlas.goals.GoalQueries.NoteSnapshot;
import dev.myatlas.goals.GoalReward;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.NodeType;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.ikigai.LifeDimensions;
import dev.myatlas.profile.Preferences;
import dev.myatlas.profile.ProfileQueries;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.time.DatePrecision;
import dev.myatlas.shared.time.PlannedDate;

/**
 * Builds the export data models per request from the published module queries (project-instruction §14). Private
 * notes and financial details are only read when the owner asks for them (§14.1). Not read-only, because reading
 * the Life Dimensions creates an owner's default areas on first use.
 */
@Service
@Transactional
public class ExportService {

	/** Calendar months when no range is given. */
	static final int DEFAULT_CALENDAR_MONTHS = 12;

	/** Upper bound of calendar pages. */
	static final int MAX_CALENDAR_MONTHS = 60;

	private static final List<NodeType> WAYPOINTS = List.of(NodeType.MILESTONE, NodeType.CHECKPOINT);

	private static final Set<GoalStatus> VISIBLE = EnumSet.complementOf(EnumSet.of(GoalStatus.ARCHIVED));

	private final GoalQueries goals;

	private final LifeDimensions lifeDimensions;

	private final ProfileQueries profile;

	private final FinanceQueries finance;

	private final Clock clock;

	ExportService(GoalQueries goals, LifeDimensions lifeDimensions, ProfileQueries profile, FinanceQueries finance,
			Clock clock) {
		this.goals = goals;
		this.lifeDimensions = lifeDimensions;
		this.profile = profile;
		this.finance = finance;
		this.clock = clock;
	}

	/**
	 * The roadmap: {@code from}/{@code to} keep dated nodes whose period overlaps them and undated nodes; a goal is
	 * kept if its target date overlaps the range, it is undated, or one of its dated nodes overlaps the range (at any
	 * detail level). Cancelled and skipped nodes are never exported.
	 */
	public RoadmapExportView roadmap(OwnerId owner, ExportOptions.Roadmap options) {
		requireOrdered(options.from(), options.to());
		LocalDate from = options.from();
		LocalDate to = options.to();
		List<RoadmapExportView.Goal> exported = new ArrayList<>();
		Map<UUID, Set<UUID>> exportedNodeIds = new HashMap<>();
		for (GoalSnapshot goal : select(owner, options.goalIds(), options.areaKeys())) {
			boolean datedNodeInRange = goal.nodes()
				.stream()
				.anyMatch(node -> !node.status().isExcluded() && node.dueDate() != null
						&& overlaps(node.dueDate(), from, to));
			if (!overlaps(goal.targetDate(), from, to) && !datedNodeInRange) {
				continue;
			}
			List<RoadmapExportView.Node> nodes = nodes(goal, options, from, to);
			exportedNodeIds.put(goal.id(),
					nodes.stream().map(RoadmapExportView.Node::id).collect(Collectors.toUnmodifiableSet()));
			exported.add(new RoadmapExportView.Goal(goal.id(), goal.title(), goal.status(), goal.primaryAreaKey(),
					goal.secondaryAreas().stream().map(AreaShare::areaKey).toList(), goal.targetDate(),
					goal.progress(), options.includeRewards() ? goal.reward() : null, nodes,
					goal.nodes().size() - nodes.size(), null, null));
		}
		if (options.includeNotes() || options.includeFinancialImpacts()) {
			exported = withPrivateDetails(owner, exported, exportedNodeIds, options);
		}
		List<IkigaiAreaKey> usedAreas = exported.stream()
			.flatMap(goal -> Stream.concat(Stream.of(goal.primaryAreaKey()), goal.secondaryAreaKeys().stream()))
			.toList();
		return new RoadmapExportView(context(owner, usedAreas), options.detailLevel(), from, to,
				options.includeRewards(), options.includeNotes(), options.includeFinancialImpacts(),
				dateSpan(exported), exported);
	}

	/**
	 * The calendar: without a range, the current month and the following ones ({@value #DEFAULT_CALENDAR_MONTHS}
	 * months); with only {@code from} or {@code to}, {@value #DEFAULT_CALENDAR_MONTHS} months from or up to it. A
	 * deadline is in the range when the last day of its period is.
	 */
	public CalendarExportView calendar(OwnerId owner, ExportOptions.Calendar options) {
		requireOrdered(options.from(), options.to());
		Preferences preferences = profile.preferences(owner);
		LocalDate today = LocalDate.now(clock.withZone(ZoneId.of(preferences.timezone())));
		LocalDate from = options.from();
		LocalDate to = options.to();
		if (from == null && to == null) {
			from = today.withDayOfMonth(1);
		}
		if (to == null) {
			to = YearMonth.from(from).plusMonths(DEFAULT_CALENDAR_MONTHS - 1L).atEndOfMonth();
		}
		if (from == null) {
			from = YearMonth.from(to).minusMonths(DEFAULT_CALENDAR_MONTHS - 1L).atDay(1);
		}
		YearMonth first = YearMonth.from(from);
		long monthCount = ChronoUnit.MONTHS.between(first, YearMonth.from(to)) + 1;
		if (monthCount > MAX_CALENDAR_MONTHS) {
			throw AtlasException.validation("to", "InvalidRange",
					"must be at most " + MAX_CALENDAR_MONTHS + " months after from");
		}
		List<NodeType> nodeTypes = options.nodeTypes().isEmpty() ? WAYPOINTS
				: EnumSet.copyOf(options.nodeTypes()).stream().toList();
		Map<YearMonth, List<CalendarExportView.Entry>> byMonth = new LinkedHashMap<>();
		for (int i = 0; i < monthCount; i++) {
			byMonth.put(first.plusMonths(i), new ArrayList<>());
		}
		List<IkigaiAreaKey> usedAreas = new ArrayList<>();
		for (GoalSnapshot goal : select(owner, options.goalIds(), options.areaKeys())) {
			List<CalendarExportView.Entry> entries = new ArrayList<>();
			if (endsWithin(goal.targetDate(), from, to)) {
				entries.add(entry(goal, null, null, goal.title(), goal.status().name(), goal.targetDate(),
						options.includeRewards() ? goal.reward() : null));
			}
			for (NodeSnapshot node : goal.nodes()) {
				if (!node.status().isExcluded() && nodeTypes.contains(node.nodeType())
						&& endsWithin(node.dueDate(), from, to)) {
					entries.add(entry(goal, node.id(), node.nodeType(), node.title(), node.status().name(),
							node.dueDate(), options.includeRewards() ? node.reward() : null));
				}
			}
			if (!entries.isEmpty()) {
				usedAreas.add(goal.primaryAreaKey());
			}
			entries.forEach(entry -> byMonth.get(YearMonth.from(entry.date().latestDay())).add(entry));
		}
		Comparator<CalendarExportView.Entry> byDay = Comparator.comparing(CalendarExportView.Entry::day,
				Comparator.nullsLast(Comparator.naturalOrder()));
		List<CalendarExportView.Month> months = byMonth.entrySet()
			.stream()
			.map(month -> new CalendarExportView.Month(month.getKey().toString(),
					month.getValue().stream().sorted(byDay).toList()))
			.toList();
		return new CalendarExportView(context(owner, preferences, today, usedAreas), from, to, nodeTypes,
				options.includeRewards(), months);
	}

	private List<GoalSnapshot> select(OwnerId owner, List<UUID> goalIds, List<IkigaiAreaKey> areaKeys) {
		Set<GoalStatus> statuses = goalIds.isEmpty() ? VISIBLE : EnumSet.allOf(GoalStatus.class);
		return goals.snapshots(owner, statuses)
			.stream()
			.filter(goal -> goalIds.isEmpty() || goalIds.contains(goal.id()))
			.filter(goal -> areaKeys.isEmpty() || areaKeys.contains(goal.primaryAreaKey())
					|| goal.secondaryAreas().stream().anyMatch(area -> areaKeys.contains(area.areaKey())))
			.toList();
	}

	/** The nodes of the detail level in the range, re-parented to their nearest exported ancestor. */
	private static List<RoadmapExportView.Node> nodes(GoalSnapshot goal, ExportOptions.Roadmap options,
			LocalDate from, LocalDate to) {
		Map<UUID, NodeSnapshot> all = new HashMap<>();
		goal.nodes().forEach(node -> all.put(node.id(), node));
		Map<UUID, Integer> exportedDepth = new HashMap<>();
		List<RoadmapExportView.Node> exported = new ArrayList<>();
		for (NodeSnapshot node : goal.nodes()) {
			if (node.status().isExcluded() || !inDetailLevel(node.nodeType(), options.detailLevel())
					|| !overlaps(node.dueDate(), from, to)) {
				continue;
			}
			UUID parentId = node.parentId();
			while (parentId != null && !exportedDepth.containsKey(parentId)) {
				NodeSnapshot parent = all.get(parentId);
				parentId = parent == null ? null : parent.parentId();
			}
			int depth = parentId == null ? 1 : exportedDepth.get(parentId) + 1;
			exportedDepth.put(node.id(), depth);
			exported.add(new RoadmapExportView.Node(node.id(), parentId, depth, node.nodeType(), node.title(),
					node.status(), node.dueDate(), node.availability(), node.progress(),
					options.includeRewards() ? node.reward() : null, node.completedAt()));
		}
		return exported;
	}

	private static boolean inDetailLevel(NodeType type, DetailLevel level) {
		return switch (level) {
			case OVERVIEW -> false;
			case KEY_MILESTONES -> type.isWaypoint();
			case DETAILED -> true;
		};
	}

	/** Notes and financial impacts of the exported goals, read only when requested. */
	private List<RoadmapExportView.Goal> withPrivateDetails(OwnerId owner, List<RoadmapExportView.Goal> exported,
			Map<UUID, Set<UUID>> exportedNodeIds, ExportOptions.Roadmap options) {
		Map<UUID, List<RoadmapExportView.Note>> notes = options.includeNotes()
				? goals.notes(owner, exportedNodeIds.keySet())
					.stream()
					.filter(note -> note.nodeId() == null
							|| exportedNodeIds.getOrDefault(note.goalId(), Set.of()).contains(note.nodeId()))
					.collect(Collectors.groupingBy(NoteSnapshot::goalId,
							Collectors.mapping(ExportService::note, Collectors.toList())))
				: Map.of();
		Map<UUID, List<GoalImpactSummary>> impacts = options.includeFinancialImpacts()
				? finance.goalImpacts(owner)
					.stream()
					.filter(impact -> exportedNodeIds.containsKey(impact.goalId()))
					.map(impact -> options.includeNotes() ? impact : withoutNotes(impact))
					.collect(Collectors.groupingBy(GoalImpactSummary::goalId))
				: Map.of();
		return exported.stream()
			.map(goal -> new RoadmapExportView.Goal(goal.id(), goal.title(), goal.status(), goal.primaryAreaKey(),
					goal.secondaryAreaKeys(), goal.targetDate(), goal.progress(), goal.reward(), goal.nodes(),
					goal.omittedNodeCount(), options.includeNotes() ? notes.getOrDefault(goal.id(), List.of()) : null,
					options.includeFinancialImpacts() ? impacts.getOrDefault(goal.id(), List.of()) : null))
			.toList();
	}

	private static RoadmapExportView.Note note(NoteSnapshot note) {
		return new RoadmapExportView.Note(note.id(), note.nodeId(), note.body(), note.format(), note.createdAt());
	}

	private static GoalImpactSummary withoutNotes(GoalImpactSummary impact) {
		return new GoalImpactSummary(impact.impactId(), impact.goalId(), impact.title(), impact.category(),
				impact.state(), impact.money(), impact.frequency(), impact.effectiveFrom(), impact.effectiveTo(),
				null);
	}

	private static RoadmapExportView.DateSpan dateSpan(List<RoadmapExportView.Goal> exported) {
		List<PlannedDate> dates = exported.stream()
			.flatMap(goal -> Stream.concat(Stream.of(goal.targetDate()),
					goal.nodes().stream().map(RoadmapExportView.Node::dueDate)))
			.filter(date -> date != null)
			.toList();
		if (dates.isEmpty()) {
			return null;
		}
		return new RoadmapExportView.DateSpan(
				dates.stream().map(PlannedDate::earliestDay).min(Comparator.naturalOrder()).orElseThrow(),
				dates.stream().map(PlannedDate::latestDay).max(Comparator.naturalOrder()).orElseThrow());
	}

	private static CalendarExportView.Entry entry(GoalSnapshot goal, UUID nodeId, NodeType nodeType, String title,
			String status, PlannedDate date, GoalReward reward) {
		boolean dayPrecise = date.precision() == DatePrecision.DAY || date.precision() == DatePrecision.APPROXIMATE;
		return new CalendarExportView.Entry(goal.id(), goal.title(), nodeId, nodeType, title, status,
				goal.primaryAreaKey(), date, dayPrecise ? date.date().getDayOfMonth() : null, reward);
	}

	/** Undated items always overlap; a dated one overlaps when its period meets the range. */
	private static boolean overlaps(PlannedDate date, LocalDate from, LocalDate to) {
		return date == null || ((from == null || !date.latestDay().isBefore(from))
				&& (to == null || !date.earliestDay().isAfter(to)));
	}

	private static boolean endsWithin(PlannedDate date, LocalDate from, LocalDate to) {
		return date != null && !date.latestDay().isBefore(from) && !date.latestDay().isAfter(to);
	}

	private static void requireOrdered(LocalDate from, LocalDate to) {
		if (from != null && to != null && from.isAfter(to)) {
			throw AtlasException.validation("to", "InvalidRange", "must not be before from");
		}
	}

	private ExportContextView context(OwnerId owner, List<IkigaiAreaKey> usedAreas) {
		Preferences preferences = profile.preferences(owner);
		return context(owner, preferences, LocalDate.now(clock.withZone(ZoneId.of(preferences.timezone()))),
				usedAreas);
	}

	private ExportContextView context(OwnerId owner, Preferences preferences, LocalDate today,
			List<IkigaiAreaKey> usedAreas) {
		List<ExportContextView.Area> areas = lifeDimensions.areas(owner)
			.stream()
			.filter(area -> usedAreas.contains(area.key()))
			.map(area -> new ExportContextView.Area(area.key(), area.label(), area.colorToken()))
			.toList();
		return new ExportContextView(clock.instant(), today, preferences.locale(), preferences.timezone(),
				preferences.weekStart(), preferences.theme(), areas);
	}

}
