package dev.myatlas.dashboard.application;

import java.math.BigDecimal;
import java.util.EnumSet;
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
import dev.myatlas.finance.ImpactState;
import dev.myatlas.goals.GoalQueries;
import dev.myatlas.goals.GoalQueries.GoalSnapshot;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.OwnerId;

/**
 * Computes the Connections read model per request from the published goal and finance queries (B-13). It lives in
 * {@code dashboard} because the possible impacts come from {@code finance}, which {@code goals} must not read.
 */
@Service
@Transactional(readOnly = true)
public class ConnectionsService {

	private static final Set<ImpactState> CONFIRMED = EnumSet.of(ImpactState.COMMITTED, ImpactState.REALIZED);

	private final GoalQueries goals;

	private final FinanceQueries finance;

	ConnectionsService(GoalQueries goals, FinanceQueries finance) {
		this.goals = goals;
		this.finance = finance;
	}

	/**
	 * The non-archived goals in plan order, each with its primary, then its secondary Life Dimensions, then its
	 * financial impacts by effective date.
	 */
	public List<ConnectionView> connections(OwnerId owner) {
		Map<UUID, List<GoalImpactSummary>> impacts = finance.goalImpacts(owner)
			.stream()
			.collect(Collectors.groupingBy(GoalImpactSummary::goalId));
		return goals.snapshots(owner, EnumSet.complementOf(EnumSet.of(GoalStatus.ARCHIVED)))
			.stream()
			.flatMap(goal -> Stream.concat(associations(goal),
					impacts.getOrDefault(goal.id(), List.of()).stream().map(impact -> possibleImpact(goal, impact))))
			.toList();
	}

	private static Stream<ConnectionView> associations(GoalSnapshot goal) {
		return Stream.concat(Stream.of(association(goal, goal.primaryAreaKey(), true, null)),
				goal.secondaryAreas().stream().map(area -> association(goal, area.areaKey(), false, area.weight())));
	}

	private static ConnectionView association(GoalSnapshot goal, IkigaiAreaKey areaKey, boolean primary,
			BigDecimal weight) {
		return new ConnectionView(goal.id() + ":" + areaKey, goal.id(), goal.title(), areaKey,
				ConnectionView.Kind.ASSOCIATION, primary, true, weight, null);
	}

	/** A financial impact affects the Finance dimension; it is verified once committed or realised. */
	private static ConnectionView possibleImpact(GoalSnapshot goal, GoalImpactSummary impact) {
		return new ConnectionView(goal.id() + ":IMPACT:" + impact.impactId(), goal.id(), goal.title(),
				IkigaiAreaKey.FINANCE, ConnectionView.Kind.POSSIBLE_IMPACT, false, CONFIRMED.contains(impact.state()),
				null, impact);
	}

}
