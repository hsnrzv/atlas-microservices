package dev.myatlas.goals.application;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.domain.GoalNode;
import dev.myatlas.goals.domain.GoalNodeRepository;
import dev.myatlas.goals.domain.Reward;
import dev.myatlas.goals.domain.RewardRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.web.ETags;

/**
 * Rewards (UI: Milestone Awards) of goals and nodes (API-CONTRACT §9.7, FQ-10). The version of the goal or node that
 * owns the reward is its {@code ETag}; every write increments it.
 */
@Service
@Transactional
public class RewardService {

	private final RewardRepository rewards;

	private final GoalNodeRepository nodes;

	private final GoalStateLoader loader;

	private final ChangeLog changeLog;

	private final Clock clock;

	RewardService(RewardRepository rewards, GoalNodeRepository nodes, GoalStateLoader loader, ChangeLog changeLog,
			Clock clock) {
		this.rewards = rewards;
		this.nodes = nodes;
		this.loader = loader;
		this.changeLog = changeLog;
		this.clock = clock;
	}

	/** Sets the goal reward; it is earned when the goal is completed. */
	public RewardView.Versioned putGoalReward(OwnerId owner, UUID goalId, String ifMatch, RewardRequest request) {
		GoalState state = loader.load(owner, goalId);
		ETags.requireMatch(ifMatch, state.goal().getVersion());
		Instant now = clock.instant();
		Reward reward = set(owner, goalId, null, state.goalReward().orElse(null), request, now);
		state.goal().touch(now);
		rewards.flush();
		return new RewardView.Versioned(RewardView.of(reward), state.goal().getVersion());
	}

	/** Sets a node reward; a completed node earns it at once. */
	public RewardView.Versioned putNodeReward(OwnerId owner, UUID goalId, UUID nodeId, String ifMatch,
			RewardRequest request) {
		GoalState state = loader.load(owner, goalId);
		GoalNode node = NodeService.node(state, nodeId);
		ETags.requireMatch(ifMatch, node.getVersion());
		Instant now = clock.instant();
		Reward reward = set(owner, goalId, nodeId, state.nodeReward(nodeId).orElse(null), request, now);
		if (node.getStatus() == NodeStatus.COMPLETED && reward.earn(now)) {
			changeLog.record(owner, goalId, nodeId, "REWARD_EARNED", now, "description", reward.getDescription());
		}
		node.touch(now);
		state.goal().touch(now);
		nodes.flush();
		return new RewardView.Versioned(RewardView.of(reward), node.getVersion());
	}

	public void deleteGoalReward(OwnerId owner, UUID goalId, String ifMatch) {
		GoalState state = loader.load(owner, goalId);
		ETags.requireMatch(ifMatch, state.goal().getVersion());
		Reward reward = state.goalReward().orElseThrow(() -> AtlasException.notFound("Reward"));
		Instant now = clock.instant();
		remove(owner, goalId, null, reward, now);
		state.goal().touch(now);
	}

	public void deleteNodeReward(OwnerId owner, UUID goalId, UUID nodeId, String ifMatch) {
		GoalState state = loader.load(owner, goalId);
		GoalNode node = NodeService.node(state, nodeId);
		ETags.requireMatch(ifMatch, node.getVersion());
		Reward reward = state.nodeReward(nodeId).orElseThrow(() -> AtlasException.notFound("Reward"));
		Instant now = clock.instant();
		remove(owner, goalId, nodeId, reward, now);
		node.touch(now);
		state.goal().touch(now);
	}

	/** {@code EARNED → REDEEMED}; repeating it returns the redeemed reward. */
	public RewardView.Versioned redeemGoalReward(OwnerId owner, UUID goalId, String ifMatch) {
		GoalState state = loader.load(owner, goalId);
		ETags.checkIfPresent(ifMatch, state.goal().getVersion());
		Reward reward = state.goalReward().orElseThrow(() -> AtlasException.notFound("Reward"));
		Instant now = clock.instant();
		if (redeem(owner, goalId, null, reward, now)) {
			state.goal().touch(now);
		}
		rewards.flush();
		return new RewardView.Versioned(RewardView.of(reward), state.goal().getVersion());
	}

	public RewardView.Versioned redeemNodeReward(OwnerId owner, UUID goalId, UUID nodeId, String ifMatch) {
		GoalState state = loader.load(owner, goalId);
		GoalNode node = NodeService.node(state, nodeId);
		ETags.checkIfPresent(ifMatch, node.getVersion());
		Reward reward = state.nodeReward(nodeId).orElseThrow(() -> AtlasException.notFound("Reward"));
		Instant now = clock.instant();
		if (redeem(owner, goalId, nodeId, reward, now)) {
			node.touch(now);
			state.goal().touch(now);
		}
		rewards.flush();
		return new RewardView.Versioned(RewardView.of(reward), node.getVersion());
	}

	private Reward set(OwnerId owner, UUID goalId, UUID nodeId, Reward existing, RewardRequest request, Instant now) {
		String description = request.description().strip();
		Reward reward = existing;
		if (reward == null) {
			reward = rewards.save(new Reward(goalId, nodeId, description, now));
		}
		else {
			reward.describe(description, now);
		}
		changeLog.record(owner, goalId, nodeId, "REWARD_SET", now, "description", description);
		return reward;
	}

	private void remove(OwnerId owner, UUID goalId, UUID nodeId, Reward reward, Instant now) {
		rewards.delete(reward);
		changeLog.record(owner, goalId, nodeId, "REWARD_REMOVED", now, "description", reward.getDescription());
	}

	private boolean redeem(OwnerId owner, UUID goalId, UUID nodeId, Reward reward, Instant now) {
		boolean redeemed = reward.redeem(now);
		if (redeemed) {
			changeLog.record(owner, goalId, nodeId, "REWARD_REDEEMED", now, "description", reward.getDescription());
		}
		return redeemed;
	}

}
