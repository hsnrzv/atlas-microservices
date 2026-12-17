package dev.myatlas.capacity;

import java.time.LocalDate;

import dev.myatlas.shared.OwnerId;

/** Published read API of the capacity module (BE-6.13) for read models in other modules, e.g. the dashboard. */
public interface CapacityQueries {

	/** The capacity of the seven days starting at {@code weekStart}, exactly as {@code GET /capacity/summary}. */
	CapacitySummary weekSummary(OwnerId owner, LocalDate weekStart);

}
