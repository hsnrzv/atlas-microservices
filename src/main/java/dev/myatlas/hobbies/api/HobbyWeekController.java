package dev.myatlas.hobbies.api;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import dev.myatlas.hobbies.application.HobbyWeek;
import dev.myatlas.hobbies.application.HobbyWeekService;
import dev.myatlas.shared.CurrentOwner;

@RestController
@RequestMapping("/api/v1/hobbies/week")
@Tag(name = "Hobbies")
class HobbyWeekController {

	private final HobbyWeekService weeks;

	private final CurrentOwner currentOwner;

	HobbyWeekController(HobbyWeekService weeks, CurrentOwner currentOwner) {
		this.weeks = weeks;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getHobbyWeek",
			summary = "Practice of the active hobbies in a week against their cadence and the capacity plan of their goal",
			description = "Read only: nothing is written or rescheduled.")
	HobbyWeek get(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Parameter(
			description = "Any day of the ISO week (Monday–Sunday); default today (UTC)") LocalDate weekOf) {
		return weeks.week(currentOwner.get(), weekOf);
	}

}
