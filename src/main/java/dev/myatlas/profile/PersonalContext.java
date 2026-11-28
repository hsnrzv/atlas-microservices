package dev.myatlas.profile;

import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;

/** Optional, minimal personal context; every field may be {@code null} (API-CONTRACT §9.2, project §6.1). */
public record PersonalContext(@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Valid Height height,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) @Valid Weight weight,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) RelationshipStatus relationshipStatus) {

	public static final PersonalContext EMPTY = new PersonalContext(null, null, null);

	@JsonIgnore
	public boolean isEmpty() {
		return height == null && weight == null && relationshipStatus == null;
	}

}
