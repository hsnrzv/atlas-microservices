package dev.myatlas.relationship.domain;

import io.swagger.v3.oas.annotations.media.Schema;

/** How the owner lives, now or after the planned change. */
@Schema(name = "RelationshipArrangement", enumAsRef = true)
public enum LivingArrangement {

	LIVING_ALONE, WITH_PARTNER, WITH_FAMILY, SHARED_FLAT, OTHER

}
