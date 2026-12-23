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
import dev.myatlas.tradinglearning.application.TradingJournalEntryRequest;
import dev.myatlas.tradinglearning.application.TradingJournalEntryView;
import dev.myatlas.tradinglearning.application.TradingJournalService;
import dev.myatlas.tradinglearning.application.TradingJournalService.JournalFilter;
import dev.myatlas.tradinglearning.domain.JournalEntryKind;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/trading/journal")
@Tag(name = "Trading learning")
class TradingJournalController {

	private final TradingJournalService journal;

	private final CurrentOwner currentOwner;

	TradingJournalController(TradingJournalService journal, CurrentOwner currentOwner) {
		this.journal = journal;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listTradingJournalEntries",
			summary = "The owner's trading journal (default sort: occurredOn desc; from/to inclusive)")
	PageResponse<TradingJournalEntryView> list(@RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to, @RequestParam(required = false) List<JournalEntryKind> kind,
			@RequestParam(required = false) UUID tradingTopicId, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return journal.list(currentOwner.get(), new JournalFilter(from, to, kind, tradingTopicId), page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createTradingJournalEntry", summary = "Add a study note, reflection or rule change")
	ResponseEntity<TradingJournalEntryView> create(@Valid @RequestBody TradingJournalEntryRequest request) {
		TradingJournalEntryView entry = journal.create(currentOwner.get(), request);
		return Locations.created(entry.id(), entry.version(), entry);
	}

	@GetMapping("/{journalEntryId}")
	@Operation(operationId = "getTradingJournalEntry", summary = "A journal entry")
	ResponseEntity<TradingJournalEntryView> get(@PathVariable UUID journalEntryId) {
		TradingJournalEntryView entry = journal.get(currentOwner.get(), journalEntryId);
		return Locations.ok(entry.version(), entry);
	}

	@PutMapping("/{journalEntryId}")
	@Operation(operationId = "replaceTradingJournalEntry", summary = "Replace a journal entry")
	ResponseEntity<TradingJournalEntryView> replace(@PathVariable UUID journalEntryId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody TradingJournalEntryRequest request) {
		TradingJournalEntryView entry = journal.replace(currentOwner.get(), journalEntryId, ifMatch, request);
		return Locations.ok(entry.version(), entry);
	}

	@DeleteMapping("/{journalEntryId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteTradingJournalEntry", summary = "Delete a journal entry")
	void delete(@PathVariable UUID journalEntryId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		journal.delete(currentOwner.get(), journalEntryId, ifMatch);
	}

}
