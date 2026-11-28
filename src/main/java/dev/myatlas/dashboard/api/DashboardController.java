package dev.myatlas.dashboard.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import dev.myatlas.dashboard.application.DashboardService;
import dev.myatlas.dashboard.application.DashboardView;
import dev.myatlas.shared.CurrentOwner;

/** The "My Atlas" dashboard (API-CONTRACT §9.1). */
@RestController
@Tag(name = "Dashboard")
class DashboardController {

	private final DashboardService dashboard;

	private final CurrentOwner currentOwner;

	DashboardController(DashboardService dashboard, CurrentOwner currentOwner) {
		this.dashboard = dashboard;
		this.currentOwner = currentOwner;
	}

	@GetMapping("/api/v1/dashboard")
	@Operation(operationId = "getDashboard", summary = "The dashboard view model, computed per request")
	DashboardView dashboard(@Parameter(description = "Deadline horizon in days, 1–365") @RequestParam(
			defaultValue = "" + DashboardService.DEFAULT_HORIZON_DAYS) int horizonDays) {
		return dashboard.dashboard(currentOwner.get(), horizonDays);
	}

}
