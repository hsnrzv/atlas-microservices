package dev.myatlas.goals;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** Minimal node reference, e.g. {@code nextAvailableNode} or a breadcrumb. */
public record GoalNodeRef(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title) {
}
