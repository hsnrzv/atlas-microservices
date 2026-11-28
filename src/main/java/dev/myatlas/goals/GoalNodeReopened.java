package dev.myatlas.goals;

import java.util.UUID;

import dev.myatlas.shared.OwnerId;

/** Published when a completed node is reopened by the owner or derived (Waypoint, FQ-18). */
public record GoalNodeReopened(OwnerId owner, UUID goalId, UUID nodeId) {
}
