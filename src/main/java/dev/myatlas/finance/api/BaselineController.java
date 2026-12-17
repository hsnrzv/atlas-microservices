package dev.myatlas.finance.api;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.finance.FinancialBaselineRequest;
import dev.myatlas.finance.application.BaselineService;
import dev.myatlas.finance.application.FinancialBaselineView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/finance/baseline")
@Tag(name = "Finance")
class BaselineController {

	private final BaselineService baseline;

	private final CurrentOwner currentOwner;

	BaselineController(BaselineService baseline, CurrentOwner currentOwner) {
		this.baseline = baseline;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getFinancialBaseline", summary = "The actual income, expenses and saving positions")
	ResponseEntity<FinancialBaselineView> get() {
		return withETag(baseline.get(currentOwner.get()));
	}

	@PutMapping
	@Operation(operationId = "replaceFinancialBaseline",
			summary = "Replace the actual baseline; items with an id are updated, items left out are removed",
			description = "Requires If-Match with the baseline ETag (\"0\" before the first write).")
	ResponseEntity<FinancialBaselineView> replace(
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody FinancialBaselineRequest request) {
		return withETag(baseline.replace(currentOwner.get(), ifMatch, request));
	}

	private static ResponseEntity<FinancialBaselineView> withETag(FinancialBaselineView view) {
		return ResponseEntity.ok().header(HttpHeaders.ETAG, ETags.of(view.version())).body(view);
	}

}
