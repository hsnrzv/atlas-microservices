package dev.myatlas.freelance.api;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import dev.myatlas.freelance.application.FreelanceSummary;
import dev.myatlas.freelance.application.FreelanceSummaryService;
import dev.myatlas.shared.CurrentOwner;

@RestController
@RequestMapping("/api/v1/freelance/summary")
@Tag(name = "Freelance")
class FreelanceSummaryController {

	private final FreelanceSummaryService summaries;

	private final CurrentOwner currentOwner;

	FreelanceSummaryController(FreelanceSummaryService summaries, CurrentOwner currentOwner) {
		this.summaries = summaries;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getFreelanceSummary",
			summary = "The side business in a period: target, pipeline, time and income (default: the current month)",
			description = "Income comes from finance INCOME goal impacts only (linked to a project, or of the profile's "
					+ "goal and unassigned), each listed once and split into expected and realised; monthly totals per "
					+ "currency. The estimated project value is never part of it.")
	FreelanceSummary get(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return summaries.summary(currentOwner.get(), from, to);
	}

}
