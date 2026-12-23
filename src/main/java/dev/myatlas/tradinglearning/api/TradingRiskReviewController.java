package dev.myatlas.tradinglearning.api;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;
import dev.myatlas.tradinglearning.application.TradingRiskReviewRequest;
import dev.myatlas.tradinglearning.application.TradingRiskReviewService;
import dev.myatlas.tradinglearning.application.TradingRiskReviewView;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/trading/risk-reviews")
@Tag(name = "Trading learning")
class TradingRiskReviewController {

	private final TradingRiskReviewService reviews;

	private final CurrentOwner currentOwner;

	TradingRiskReviewController(TradingRiskReviewService reviews, CurrentOwner currentOwner) {
		this.reviews = reviews;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listTradingRiskReviews", summary = "The owner's risk reviews (default sort: reviewedOn desc)")
	PageResponse<TradingRiskReviewView> list(@RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return reviews.list(currentOwner.get(), page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createTradingRiskReview", summary = "Record a review of the owner's own risk rules")
	ResponseEntity<TradingRiskReviewView> create(@Valid @RequestBody TradingRiskReviewRequest request) {
		TradingRiskReviewView review = reviews.create(currentOwner.get(), request);
		return Locations.created(review.id(), review.version(), review);
	}

	@GetMapping("/{riskReviewId}")
	@Operation(operationId = "getTradingRiskReview", summary = "A risk review")
	ResponseEntity<TradingRiskReviewView> get(@PathVariable UUID riskReviewId) {
		TradingRiskReviewView review = reviews.get(currentOwner.get(), riskReviewId);
		return Locations.ok(review.version(), review);
	}

	@PutMapping("/{riskReviewId}")
	@Operation(operationId = "replaceTradingRiskReview", summary = "Replace a risk review")
	ResponseEntity<TradingRiskReviewView> replace(@PathVariable UUID riskReviewId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody TradingRiskReviewRequest request) {
		TradingRiskReviewView review = reviews.replace(currentOwner.get(), riskReviewId, ifMatch, request);
		return Locations.ok(review.version(), review);
	}

	@DeleteMapping("/{riskReviewId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteTradingRiskReview", summary = "Delete a risk review")
	void delete(@PathVariable UUID riskReviewId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		reviews.delete(currentOwner.get(), riskReviewId, ifMatch);
	}

}
