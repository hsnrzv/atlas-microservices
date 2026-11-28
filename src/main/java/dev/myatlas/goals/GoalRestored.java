package dev.myatlas.goals;

import java.util.UUID;

import dev.myatlas.shared.OwnerId;

/** Published when an archived goal is restored. */
public record GoalRestored(OwnerId owner, UUID goalId) {
}
