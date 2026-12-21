package dev.myatlas.finance.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Optional body of {@code POST /finance/goal-impacts/{impactId}/realize}. */
@Schema(name = "RealizeImpactRequest")
public record RealizeImpactRequest(@Schema(nullable = true,
		description = "An existing, unlinked baseline item of the matching list to link instead of creating one") UUID baselineItemId) {

	public static final RealizeImpactRequest NONE = new RealizeImpactRequest(null);

}
