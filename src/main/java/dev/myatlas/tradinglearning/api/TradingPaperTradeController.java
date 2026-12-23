package dev.myatlas.tradinglearning.api;

import java.time.LocalDate;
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
import dev.myatlas.tradinglearning.application.TradingPaperTradeRequest;
import dev.myatlas.tradinglearning.application.TradingPaperTradeService;
import dev.myatlas.tradinglearning.application.TradingPaperTradeService.TradeFilter;
import dev.myatlas.tradinglearning.application.TradingPaperTradeView;
import dev.myatlas.tradinglearning.application.TradingTradeSummaryView;
import dev.myatlas.tradinglearning.domain.TradeMode;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/trading/trades")
@Tag(name = "Trading learning")
class TradingPaperTradeController {

	private final TradingPaperTradeService trades;

	private final CurrentOwner currentOwner;

	TradingPaperTradeController(TradingPaperTradeService trades, CurrentOwner currentOwner) {
		this.trades = trades;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listTradingPaperTrades",
			summary = "The owner's trade log (default sort: openedOn desc; from/to apply to openedOn, inclusive)")
	PageResponse<TradingPaperTradeView> list(@RequestParam(required = false) TradeMode mode,
			@RequestParam(required = false) Boolean open, @RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return trades.list(currentOwner.get(), new TradeFilter(mode, open, from, to), page, size, sort);
	}

	@GetMapping("/summary")
	@Operation(operationId = "getTradingTradeSummary",
			summary = "Deterministic summary per currency (mode defaults to PAPER; from/to apply to openedOn); "
					+ "a learning record, not advice")
	TradingTradeSummaryView summary(@RequestParam(required = false) TradeMode mode,
			@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
		return trades.summary(currentOwner.get(), mode, from, to);
	}

	@PostMapping
	@Operation(operationId = "createTradingPaperTrade",
			summary = "Log a paper trade, or a real trade written down for review")
	ResponseEntity<TradingPaperTradeView> create(@Valid @RequestBody TradingPaperTradeRequest request) {
		TradingPaperTradeView trade = trades.create(currentOwner.get(), request);
		return Locations.created(trade.id(), trade.version(), trade);
	}

	@GetMapping("/{paperTradeId}")
	@Operation(operationId = "getTradingPaperTrade", summary = "A logged trade with its derived result")
	ResponseEntity<TradingPaperTradeView> get(@PathVariable UUID paperTradeId) {
		TradingPaperTradeView trade = trades.get(currentOwner.get(), paperTradeId);
		return Locations.ok(trade.version(), trade);
	}

	@PutMapping("/{paperTradeId}")
	@Operation(operationId = "replaceTradingPaperTrade", summary = "Replace a logged trade")
	ResponseEntity<TradingPaperTradeView> replace(@PathVariable UUID paperTradeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody TradingPaperTradeRequest request) {
		TradingPaperTradeView trade = trades.replace(currentOwner.get(), paperTradeId, ifMatch, request);
		return Locations.ok(trade.version(), trade);
	}

	@DeleteMapping("/{paperTradeId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteTradingPaperTrade", summary = "Delete a logged trade")
	void delete(@PathVariable UUID paperTradeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		trades.delete(currentOwner.get(), paperTradeId, ifMatch);
	}

}
