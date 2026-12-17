package dev.myatlas.capacity.application;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code PUT /capacity/availability}: replaces all entries; {@code effectiveFrom} is unique per entry. */
@Schema(name = "CapacityAvailabilityRequest")
public record AvailabilityRequest(@Schema(requiredMode = RequiredMode.REQUIRED)
		@NotNull @Size(max = AvailabilityService.MAX_ENTRIES) List<@NotNull @Valid AvailabilityEntryRequest> entries) {
}
