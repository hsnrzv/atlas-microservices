package dev.myatlas.relationship.domain;

import io.swagger.v3.oas.annotations.media.Schema;

/** What kind of precondition a living-plan requirement is. */
@Schema(name = "RelationshipRequirementCategory", enumAsRef = true)
public enum RequirementCategory {

	HOUSING, FINANCIAL, PRACTICAL, AGREEMENT, OTHER

}
