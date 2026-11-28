package dev.myatlas.goals;

import java.util.UUID;

import dev.myatlas.shared.OwnerId;

/** Published when a dependency, unlock condition or lock override of a goal changed. */
public record GoalDependencyChanged(OwnerId owner, UUID goalId) {
}
