package dev.myatlas.relationship.application;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.relationship.domain.Requirement;
import dev.myatlas.relationship.domain.RequirementCategory;

/** A requirement of a living plan, in the plan's request and response; the list order is kept. */
@Schema(name = "RelationshipRequirement")
public record RequirementJson(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 300,
				example = "Flat with two rooms") @NotBlank @Size(max = 300) String text,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull RequirementCategory category,
		@Schema(description = "Ticked off by the owner; default false, always set in responses") Boolean met) {

	static RequirementJson of(Requirement.Item item) {
		return new RequirementJson(item.text(), item.category(), item.met());
	}

	Requirement.Item toItem() {
		return new Requirement.Item(text.strip(), category, Boolean.TRUE.equals(met));
	}

}
