package dev.myatlas.dashboard.application;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.goals.GoalQueries;
import dev.myatlas.goals.GoalQueries.GoalSnapshot;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.OwnerId;

/**
 * Computes the Connections read model per request from the published goal queries (B-13). It lives in
 * {@code dashboard} because Phase 6 adds the possible impacts of {@code finance}, which {@code goals} must not read.
 */
@Service
@Transactional(readOnly = true)
public class ConnectionsService {

	private final GoalQueries goals;

	ConnectionsService(GoalQueries goals) {
		this.goals = goals;
	}

	/** The non-archived goals in plan order, each with its primary, then its secondary Life Dimensions. */
	public List<ConnectionView> connections(OwnerId owner) {
		return goals.snapshots(owner, EnumSet.complementOf(EnumSet.of(GoalStatus.ARCHIVED)))
			.stream()
			.flatMap(ConnectionsService::associations)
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

}
