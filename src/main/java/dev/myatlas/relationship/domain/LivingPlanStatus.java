package dev.myatlas.relationship.domain;

import io.swagger.v3.oas.annotations.media.Schema;

/** Where the owner is with a living plan. */
@Schema(name = "RelationshipLivingPlanStatus", enumAsRef = true)
public enum LivingPlanStatus {

	EXPLORING, PLANNED, IN_PROGRESS, DONE, DROPPED

}
