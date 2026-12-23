package dev.myatlas.tradinglearning.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.goals.GoalDeleted;
import dev.myatlas.goals.GoalNodesDeleted;
import dev.myatlas.tradinglearning.domain.TradingTopicRepository;

/**
 * Clears topic references to deleted goals and nodes in the deleting transaction (BE-8.66); the topics themselves
 * stay and their version increases.
 */
@Component
@Transactional
class TradingGoalCleanup {

	private final TradingTopicRepository topics;

	private final Clock clock;

	TradingGoalCleanup(TradingTopicRepository topics, Clock clock) {
		this.topics = topics;
		this.clock = clock;
	}

	@EventListener
	void on(GoalDeleted event) {
		Instant now = clock.instant();
		topics.findByOwnerIdAndGoalId(event.owner().value(), event.goalId()).forEach(topic -> topic.detachGoal(now));
	}

	@EventListener
	void on(GoalNodesDeleted event) {
		Instant now = clock.instant();
		topics.findByOwnerIdAndNodeIdIn(event.owner().value(), event.nodeIds())
			.forEach(topic -> topic.detachNode(now));
	}

}
