package dev.myatlas.goals.application;

import dev.myatlas.goals.NodeStatus;

/** Node statuses {@code PATCH} may set (API-CONTRACT §9.6); {@code COMPLETED} uses the complete action. */
public enum SettableNodeStatus {

	NOT_STARTED, IN_PROGRESS, SKIPPED, CANCELLED;

	NodeStatus toStatus() {
		return NodeStatus.valueOf(name());
	}

}
