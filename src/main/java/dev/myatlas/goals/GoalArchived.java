package dev.myatlas.goals;

import java.util.UUID;

import dev.myatlas.shared.OwnerId;

/** Published when a goal is archived (finance/capacity reference clean-up, DOMAIN-MODULES §4). */
public record GoalArchived(OwnerId owner, UUID goalId) {
}
