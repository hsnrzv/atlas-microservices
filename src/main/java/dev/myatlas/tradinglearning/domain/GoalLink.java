package dev.myatlas.tradinglearning.domain;

import java.util.UUID;

/** An optional reference to one of the owner's goals and, within it, a node; a node needs its goal. */
public record GoalLink(UUID goalId, UUID nodeId) {

	public static final GoalLink NONE = new GoalLink(null, null);

	public GoalLink {
		if (nodeId != null && goalId == null) {
			throw new IllegalArgumentException("A node link needs its goal");
		}
	}

}
