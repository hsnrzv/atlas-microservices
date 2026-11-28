package dev.myatlas.goals;

/** {@code MILESTONE} and {@code CHECKPOINT} are Waypoints in the UI, {@code TASK} is a Step (ADR-0006). */
public enum NodeType {

	MILESTONE, CHECKPOINT, TASK;

	public boolean isWaypoint() {
		return this != TASK;
	}

}
