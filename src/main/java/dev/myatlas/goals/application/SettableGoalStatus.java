package dev.myatlas.goals.application;

import dev.myatlas.goals.GoalStatus;

/** Goal statuses a client may set directly (API-CONTRACT §9.5); {@code ARCHIVED} uses archive/restore. */
public enum SettableGoalStatus {

	DRAFT, ACTIVE, PAUSED;

	GoalStatus toStatus() {
		return GoalStatus.valueOf(name());
	}

}
