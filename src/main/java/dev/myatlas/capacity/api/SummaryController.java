package dev.myatlas.capacity.api;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import dev.myatlas.capacity.CapacitySummary;
import dev.myatlas.capacity.application.CapacitySummaryService;
import dev.myatlas.shared.CurrentOwner;

/** The weekly capacity summary (API-CONTRACT §9.9, BE-6.13). */
@RestController
@RequestMapping("/api/v1/capacity/summary")
@Tag(name = "Capacity summary")
class SummaryController {

	private final CapacitySummaryService summaries;

	private final CurrentOwner currentOwner;

	SummaryController(CapacitySummaryService summaries, CurrentOwner currentOwner) {
		this.summaries = summaries;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getCapacitySummary",
			summary = "Available, committed, free and planned time of a week, with conflicts")
	CapacitySummary get(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
	@Parameter(description = "First day of the week (the client's week start); "
			+ "default the Monday of the current ISO week (UTC)") LocalDate weekOf) {
		return summaries.summary(currentOwner.get(), weekOf);
	}

}
