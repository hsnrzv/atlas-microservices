package dev.myatlas.fitness.api;

import java.time.LocalDate;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import dev.myatlas.fitness.application.FitnessWeekService;
import dev.myatlas.fitness.application.FitnessWeekView;
import dev.myatlas.shared.CurrentOwner;

@RestController
@Tag(name = "Fitness")
class FitnessWeekController {

	private final FitnessWeekService weeks;

	private final CurrentOwner currentOwner;

	FitnessWeekController(FitnessWeekService weeks, CurrentOwner currentOwner) {
		this.weeks = weeks;
		this.currentOwner = currentOwner;
	}

	@GetMapping("/api/v1/fitness/week")
	@Operation(operationId = "getFitnessWeek",
			summary = "Sessions and minutes of an ISO week against the cadence target, with planned time and conflicts",
			description = "weekOf is any day of the week (default: today in UTC); the week runs Monday to Sunday.")
	FitnessWeekView week(@RequestParam(required = false) LocalDate weekOf) {
		return weeks.week(currentOwner.get(), weekOf);
	}

}
