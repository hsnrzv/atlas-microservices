package dev.myatlas.goals;

/** Stored work status of a node (API-CONTRACT §9.6); locking is derived separately. */
public enum NodeStatus {

	NOT_STARTED, IN_PROGRESS, COMPLETED, SKIPPED, CANCELLED;

	/** Skipped and cancelled nodes are left out of progress (PLAN-DATABASE §8.1 rules 3 and 4). */
	public boolean isExcluded() {
		return this == SKIPPED || this == CANCELLED;
	}

	/** A prerequisite in this status no longer blocks (PLAN-DATABASE §8.2). */
	public boolean satisfiesDependency() {
		return this == COMPLETED || isExcluded();
	}

}
