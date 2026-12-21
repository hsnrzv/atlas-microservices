package dev.myatlas.goals;

import java.util.Set;
import java.util.UUID;

import dev.myatlas.shared.OwnerId;

/**
 * Published in the deleting transaction before a node and its subtree are removed; {@code nodeIds} are the node and
 * all its descendants (finance/capacity reference clean-up, DOMAIN-MODULES §4).
 */
public record GoalNodesDeleted(OwnerId owner, UUID goalId, Set<UUID> nodeIds) {
}
