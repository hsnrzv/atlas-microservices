package dev.myatlas.tradinglearning.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.tradinglearning.domain.JournalEntryKind;
import dev.myatlas.tradinglearning.domain.TradingJournalEntry;
import dev.myatlas.tradinglearning.domain.TradingJournalEntryRepository;

/** The trading journal (BE-8.62): study notes, reflections and rule changes with study minutes. */
@Service
@Transactional
public class TradingJournalService {

	/** Filters of {@code GET /trading/journal}; {@code null} or empty means any; dates are inclusive. */
	public record JournalFilter(LocalDate from, LocalDate to, List<JournalEntryKind> kinds, UUID tradingTopicId) {
	}

	static final Map<String, String> SORT_FIELDS = Map.of("occurredOn", "occurredOn", "title", "title", "createdAt",
			"createdAt", "updatedAt", "updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("occurredOn"), Sort.Order.desc("createdAt"));

	private final TradingJournalEntryRepository entries;

	private final Inputs inputs;

	private final Clock clock;

	TradingJournalService(TradingJournalEntryRepository entries, Inputs inputs, Clock clock) {
		this.entries = entries;
		this.inputs = inputs;
		this.clock = clock;
	}

	public TradingJournalEntryView create(OwnerId owner, TradingJournalEntryRequest request) {
		TradingJournalEntry entry = new TradingJournalEntry(owner.value(), values(owner, request), clock.instant());
		entries.saveAndFlush(entry);
		return TradingJournalEntryView.of(entry);
	}

	@Transactional(readOnly = true)
	public PageResponse<TradingJournalEntryView> list(OwnerId owner, JournalFilter filter, Integer page, Integer size,
			List<String> sort) {
		Inputs.requireRange(filter.from(), filter.to());
		return PageResponse.of(entries.findAll(specification(owner, filter),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)), TradingJournalEntryView::of);
	}

	@Transactional(readOnly = true)
	public TradingJournalEntryView get(OwnerId owner, UUID entryId) {
		return TradingJournalEntryView.of(load(owner, entryId));
	}

	/** {@code PUT} ({@code If-Match} required). */
	public TradingJournalEntryView replace(OwnerId owner, UUID entryId, String ifMatch,
			TradingJournalEntryRequest request) {
		TradingJournalEntry entry = load(owner, entryId);
		ETags.requireMatch(ifMatch, entry.getVersion());
		entry.edit(values(owner, request), clock.instant());
		entries.flush();
		return TradingJournalEntryView.of(entry);
	}

	/** {@code DELETE} ({@code If-Match} required). */
	public void delete(OwnerId owner, UUID entryId, String ifMatch) {
		TradingJournalEntry entry = load(owner, entryId);
		ETags.requireMatch(ifMatch, entry.getVersion());
		entries.delete(entry);
		entries.flush();
	}

	private TradingJournalEntry load(OwnerId owner, UUID entryId) {
		return entries.findByIdAndOwnerId(entryId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Journal entry"));
	}

	private TradingJournalEntry.Values values(OwnerId owner, TradingJournalEntryRequest request) {
		List<FieldViolation> errors = new ArrayList<>();
		inputs.notInFuture(errors, "occurredOn", request.occurredOn());
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		inputs.requireTopic(owner, request.tradingTopicId());
		return new TradingJournalEntry.Values(request.occurredOn(), request.kind(), request.title().strip(),
				Inputs.text(request.body()), request.studyMinutes(), request.tradingTopicId());
	}

	private static Specification<TradingJournalEntry> specification(OwnerId owner, JournalFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.from() != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("occurredOn"), filter.from()));
			}
			if (filter.to() != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("occurredOn"), filter.to()));
			}
			if (filter.kinds() != null && !filter.kinds().isEmpty()) {
				predicates.add(root.get("kind").in(filter.kinds()));
			}
			if (filter.tradingTopicId() != null) {
				predicates.add(cb.equal(root.get("topicId"), filter.tradingTopicId()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
