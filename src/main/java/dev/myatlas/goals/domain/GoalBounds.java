package dev.myatlas.goals.domain;

/** Size bounds of a goal tree (PLAN-BACKEND B-12); exceeding them is {@code 422 GOAL_TOO_LARGE}. */
public final class GoalBounds {

	public static final int MAX_NODES = 500;

	/** Top-level nodes have depth 1. */
	public static final int MAX_DEPTH = 10;

	private GoalBounds() {
	}

}
