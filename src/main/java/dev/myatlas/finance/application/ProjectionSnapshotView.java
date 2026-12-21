package dev.myatlas.finance.application;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** A stored projection with its provenance; {@code projection} is only part of the single-snapshot response. */
@Schema(name = "ProjectionSnapshot")
public record ProjectionSnapshotView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(nullable = true) String label,
		@Schema(nullable = true, description = "null without a scenario or after it was deleted") UUID scenarioId,
		@Schema(nullable = true, description = "The scenario's name when the snapshot was taken") String scenarioName,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "2027-01") String from,
		@Schema(requiredMode = RequiredMode.REQUIRED) int months,
		@Schema(requiredMode = RequiredMode.REQUIRED) String calculationVersion,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant generatedAt,
		@Schema(nullable = true, description = "The stored projection (not included in lists)") ProjectionView projection) {
}
