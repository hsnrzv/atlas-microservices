package dev.myatlas.goals;

/** Goal lifecycle (API-CONTRACT §9.5); {@code PATCH} sets only {@code DRAFT}, {@code ACTIVE} and {@code PAUSED}. */
public enum GoalStatus {

	DRAFT, ACTIVE, PAUSED, COMPLETED, ARCHIVED

}
