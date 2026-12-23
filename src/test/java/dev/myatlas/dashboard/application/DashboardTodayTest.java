package dev.myatlas.dashboard.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.myatlas.capacity.CapacityQueries;
import dev.myatlas.capacity.CapacitySummary;
import dev.myatlas.finance.FinanceQueries;
import dev.myatlas.finance.GoalImpactSummary;
import dev.myatlas.finance.MoneySnapshot;
import dev.myatlas.goals.AvailabilityState;
import dev.myatlas.goals.GoalQueries;
import dev.myatlas.goals.GoalQueries.GoalSnapshot;
import dev.myatlas.goals.GoalQueries.NodeSnapshot;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.NodeType;
import dev.myatlas.ikigai.IkigaiArea;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.ikigai.LifeDimensions;
import dev.myatlas.profile.MeasurementSystem;
import dev.myatlas.profile.Preferences;
import dev.myatlas.profile.Theme;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.time.PlannedDate;

/**
 * "Today" and the upcoming-deadline boundary follow the owner's timezone, including the 2027 DST changes in
 * Europe/Berlin and a UTC−X zone (PLAN-DATABASE §10).
 */
class DashboardTodayTest {

	private static final OwnerId OWNER = new OwnerId(UUID.randomUUID());

	@ParameterizedTest
	@CsvSource({
			// Berlin springs forward on 2027-03-28 at 01:00 UTC (CET +1 → CEST +2)
			"Europe/Berlin, 2027-03-27T22:59:59Z, 2027-03-27", "Europe/Berlin, 2027-03-27T23:00:00Z, 2027-03-28",
			"Europe/Berlin, 2027-03-28T21:59:59Z, 2027-03-28", "Europe/Berlin, 2027-03-28T22:00:00Z, 2027-03-29",
			// Berlin falls back on 2027-10-31 at 01:00 UTC (CEST +2 → CET +1)
			"Europe/Berlin, 2027-10-30T21:59:59Z, 2027-10-30", "Europe/Berlin, 2027-10-30T22:00:00Z, 2027-10-31",
			"Europe/Berlin, 2027-10-31T22:59:59Z, 2027-10-31", "Europe/Berlin, 2027-10-31T23:00:00Z, 2027-11-01",
			// UTC−X: Los Angeles (PDT −7 since 2027-03-14) is still on the previous day
			"America/Los_Angeles, 2027-03-28T06:59:59Z, 2027-03-27",
			"America/Los_Angeles, 2027-03-28T07:00:00Z, 2027-03-28", "UTC, 2027-03-28T00:00:00Z, 2027-03-28" })
	void todayIsTheOwnersLocalDate(String zone, Instant now, LocalDate today) {
		assertThat(service(zone, now, List.of()).dashboard(OWNER, 30).today()).isEqualTo(today);
	}

	@ParameterizedTest
	@CsvSource({ "Europe/Berlin, 2027-10-30T21:59:59Z, true", "Europe/Berlin, 2027-10-30T22:00:00Z, false",
			"America/Los_Angeles, 2027-10-31T06:59:59Z, true", "America/Los_Angeles, 2027-10-31T07:00:00Z, false" })
	void aDeadlineIsUpcomingUntilTheEndOfItsLocalDay(String zone, Instant now, boolean upcoming) {
		GoalSnapshot goal = goalWithNodeDue(LocalDate.of(2027, 10, 30));

		DashboardView dashboard = service(zone, now, List.of(goal)).dashboard(OWNER, 1);

		assertThat(dashboard.upcomingDeadlines()).hasSize(upcoming ? 1 : 0);
	}

	private static GoalSnapshot goalWithNodeDue(LocalDate due) {
		NodeSnapshot node = new NodeSnapshot(UUID.randomUUID(), null, 1, NodeType.TASK, "Hand in thesis",
				NodeStatus.NOT_STARTED, PlannedDate.day(due), AvailabilityState.AVAILABLE, null, null, null,
				Instant.EPOCH);
		return new GoalSnapshot(UUID.randomUUID(), "Degree", GoalStatus.ACTIVE, IkigaiAreaKey.CAREER, List.of(), null,
				Instant.EPOCH, null, node, null, List.of(node), null);
	}

	private static DashboardService service(String zone, Instant now, List<GoalSnapshot> goals) {
		GoalQueries goalQueries = new GoalQueries() {

			@Override
			public List<GoalSnapshot> snapshots(OwnerId owner, Set<GoalStatus> statuses) {
				return goals;
			}

			@Override
			public Optional<GoalRef> goal(OwnerId owner, UUID goalId) {
				return Optional.empty();
			}

			@Override
			public boolean hasNode(OwnerId owner, UUID goalId, UUID nodeId) {
				return false;
			}

			@Override
			public List<NoteSnapshot> notes(OwnerId owner, Collection<UUID> goalIds) {
				return List.of();
			}

		};
		LifeDimensions lifeDimensions = new LifeDimensions() {

			@Override
			public List<IkigaiArea> areas(OwnerId owner) {
				return List.of();
			}

			@Override
			public void setFocused(OwnerId owner, Set<IkigaiAreaKey> keys) {
			}

		};
		Preferences preferences = new Preferences("de-DE", zone, "EUR", DayOfWeek.MONDAY, MeasurementSystem.METRIC,
				Theme.SYSTEM);
		FinanceQueries finance = new FinanceQueries() {

			@Override
			public MoneySnapshot monthSnapshot(OwnerId owner, YearMonth month) {
				return null;
			}

			@Override
			public List<GoalImpactSummary> goalImpacts(OwnerId owner) {
				return List.of();
			}

		};
		CapacityQueries capacity = (owner, weekStart) -> new CapacitySummary(weekStart, weekStart.plusDays(6), null,
				null, 0, null, 0, List.of(), List.of(), List.of(), List.of());
		return new DashboardService(goalQueries, lifeDimensions, owner -> preferences, finance, capacity,
				Clock.fixed(now, ZoneOffset.UTC));
	}

}
