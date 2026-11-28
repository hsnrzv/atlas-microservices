package dev.myatlas.goals.application;

import java.time.Instant;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import dev.myatlas.goals.GoalNodeCompleted;
import dev.myatlas.goals.GoalNodeReopened;
import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.domain.GoalNode;
import dev.myatlas.goals.domain.GoalTree;
import dev.myatlas.goals.domain.Reward;
import dev.myatlas.shared.OwnerId;

/**
 * The common tail of every tree write: Waypoint statuses follow their Steps (FQ-18), rewards follow completion
 * (FQ-10), the change log and events record it and the goal version is incremented.
 */
@Component
class TreeWrites {

	static final String NODE_STATUS_CHANGED = "NODE_STATUS_CHANGED";

	private final ChangeLog changeLog;

	private final ApplicationEventPublisher events;

	TreeWrites(ChangeLog changeLog, ApplicationEventPublisher events) {
		this.changeLog = changeLog;
		this.events = events;
	}

	/** Changes a node's status on the owner's request and records it (not the derived follow-ups). */
	void changeStatus(OwnerId actor, GoalState state, GoalNode node, NodeStatus next, Instant now) {
		NodeStatus previous = node.getStatus();
		if (previous == next) {
			return;
		}
		node.changeStatus(next, now);
		changeLog.record(actor, node.getGoalId(), node.getId(), NODE_STATUS_CHANGED, now, "from", previous, "to",
				next);
		statusChanged(actor, state, node, previous, next, now, false);
	}

	/** Derives Waypoint statuses, then increments the goal version. Call after every tree write. */
	void finish(OwnerId owner, GoalState state, Instant now) {
		state.tree().invalidate();
		for (GoalTree.StatusChange change : state.tree().deriveWaypointStatuses(now)) {
			GoalNode node = change.node();
			changeLog.system(node.getGoalId(), node.getId(), NODE_STATUS_CHANGED, now, "from", change.from(), "to",
					change.to());
			statusChanged(owner, state, node, change.from(), change.to(), now, true);
		}
		state.goal().touch(now);
	}

	private void statusChanged(OwnerId owner, GoalState state, GoalNode node, NodeStatus from, NodeStatus to,
			Instant now, boolean system) {
		if (to == NodeStatus.COMPLETED) {
			state.nodeReward(node.getId()).filter(reward -> reward.earn(now)).ifPresent(reward -> log(owner, node,
					"REWARD_EARNED", reward, now, system));
			events.publishEvent(new GoalNodeCompleted(owner, node.getGoalId(), node.getId()));
		}
		else if (from == NodeStatus.COMPLETED) {
			state.nodeReward(node.getId()).filter(reward -> reward.unearn(now)).ifPresent(reward -> log(owner, node,
					"REWARD_REVERTED", reward, now, system));
			events.publishEvent(new GoalNodeReopened(owner, node.getGoalId(), node.getId()));
		}
	}

	private void log(OwnerId owner, GoalNode node, String type, Reward reward, Instant now, boolean system) {
		changeLog.record(system ? null : owner, node.getGoalId(), node.getId(), type, now, "description",
				reward.getDescription());
	}

}
