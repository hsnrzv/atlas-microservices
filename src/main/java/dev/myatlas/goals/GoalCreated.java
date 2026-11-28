package dev.myatlas.goals;

import java.util.UUID;

import dev.myatlas.shared.OwnerId;

/** Published after a goal was created. */
public record GoalCreated(OwnerId owner, UUID goalId) {
}
