package dev.myatlas.goals;

import java.util.UUID;

import dev.myatlas.shared.OwnerId;

/** Published after a goal's own fields (not its tree) changed. */
public record GoalUpdated(OwnerId owner, UUID goalId) {
}
