package dev.myatlas.goals;

import java.util.UUID;

import dev.myatlas.shared.OwnerId;

/** Published when a node is completed by the owner or derived (Waypoint, FQ-18). */
public record GoalNodeCompleted(OwnerId owner, UUID goalId, UUID nodeId) {
}
