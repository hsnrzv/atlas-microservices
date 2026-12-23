package dev.myatlas.relationship.application;

import java.util.UUID;

import org.springframework.stereotype.Component;

import dev.myatlas.goals.GoalQueries;
import dev.myatlas.goals.GoalQueries.GoalRef;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.relationship.domain.GoalLink;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;

/** Checks goal and node references against the goals module's published API. */
@Component("relationshipGoalLinks")
class GoalLinks {

	private final GoalQueries goals;

	GoalLinks(GoalQueries goals) {
		this.goals = goals;
	}

	/**
	 * The requested link, checked: a node needs its goal ({@code 400}), the goal and node must be the owner's
	 * ({@code 404}) and a new link to an archived goal is refused ({@code 422}); an unchanged link stays valid.
	 */
	GoalLink resolve(OwnerId owner, UUID goalId, UUID nodeId, GoalLink current) {
		if (nodeId != null && goalId == null) {
			throw AtlasException.validation("goalId", "NotNull", "must not be null when nodeId is set");
		}
		if (goalId == null) {
			return GoalLink.NONE;
		}
		GoalLink requested = new GoalLink(goalId, nodeId);
		if (requested.equals(current)) {
			return requested;
		}
		GoalRef goal = goals.goal(owner, goalId).orElseThrow(() -> AtlasException.notFound("Goal"));
		if (!goalId.equals(current.goalId()) && goal.status() == GoalStatus.ARCHIVED) {
			throw AtlasException.rule("An archived goal cannot get new links; restore it first.");
		}
		if (nodeId != null && !goals.hasNode(owner, goalId, nodeId)) {
			throw AtlasException.notFound("Node");
		}
		return requested;
	}

	static String text(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
