package dev.myatlas.goals;

import java.util.UUID;

import dev.myatlas.shared.OwnerId;

/** Published in the deleting transaction before the goal is removed for good (A-1). */
public record GoalDeleted(OwnerId owner, UUID goalId) {
}
