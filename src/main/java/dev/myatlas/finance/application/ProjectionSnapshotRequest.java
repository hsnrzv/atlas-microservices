package dev.myatlas.finance.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** {@code POST /finance/projection-snapshots}: the projection parameters (as for the projection) and a label. */
@Schema(name = "ProjectionSnapshotRequest")
public record ProjectionSnapshotRequest(@Schema(nullable = true) UUID scenarioId,
		@Schema(nullable = true, example = "2027-01", description = "YYYY-MM, default the current month") String from,
		@Schema(nullable = true, description = "1 to 120, default 12") Integer months,
		@Schema(nullable = true, maxLength = 200, example = "Before the move") @Size(max = 200) String label) {
}
