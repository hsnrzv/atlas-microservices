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
import dev.myatlas.tradinglearning.domain.TradeDirection;
import dev.myatlas.tradinglearning.domain.TradeMode;
import dev.myatlas.tradinglearning.domain.TradeSummaryCalculator;
import dev.myatlas.tradinglearning.domain.TradingPaperTrade;
import dev.myatlas.tradinglearning.domain.TradingPaperTradeRepository;

/** The trade log (BE-8.63) and its deterministic summary (BE-8.64). Results never reach finance. */
@Service
@Transactional
public class TradingPaperTradeService {

	/**
	 * Filters of {@code GET /trading/trades}; {@code null} means any. {@code open} selects trades without
	 * ({@code true}) or with ({@code false}) a {@code closedOn}; {@code from}/{@code to} apply to {@code openedOn}
	 * (inclusive).
	 */
	public record TradeFilter(TradeMode mode, Boolean open, LocalDate from, LocalDate to) {
	}

	/** Most trades a summary reads; above it the owner narrows the period ({@code 422}). */
	static final int MAX_SUMMARY_TRADES = 10_000;

	static final Map<String, String> SORT_FIELDS = Map.of("openedOn", "openedOn", "closedOn", "closedOn",
			"instrument", "instrument", "createdAt", "createdAt", "updatedAt", "updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("openedOn"), Sort.Order.desc("createdAt"));

	private final TradingPaperTradeRepository trades;

	private final Inputs inputs;

	private final Clock clock;

	TradingPaperTradeService(TradingPaperTradeRepository trades, Inputs inputs, Clock clock) {
		this.trades = trades;
		this.inputs = inputs;
		this.clock = clock;
	}

	public TradingPaperTradeView create(OwnerId owner, TradingPaperTradeRequest request) {
		TradingPaperTrade trade = new TradingPaperTrade(owner.value(), values(owner, request), clock.instant());
		trades.saveAndFlush(trade);
		return TradingPaperTradeView.of(trade);
	}

	@Transactional(readOnly = true)
	public PageResponse<TradingPaperTradeView> list(OwnerId owner, TradeFilter filter, Integer page, Integer size,
			List<String> sort) {
		Inputs.requireRange(filter.from(), filter.to());
		return PageResponse.of(trades.findAll(specification(owner, filter),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)), TradingPaperTradeView::of);
	}

	@Transactional(readOnly = true)
	public TradingPaperTradeView get(OwnerId owner, UUID tradeId) {
		return TradingPaperTradeView.of(load(owner, tradeId));
	}

	/** {@code PUT} ({@code If-Match} required). */
	public TradingPaperTradeView replace(OwnerId owner, UUID tradeId, String ifMatch,
			TradingPaperTradeRequest request) {
		TradingPaperTrade trade = load(owner, tradeId);
		ETags.requireMatch(ifMatch, trade.getVersion());
		trade.edit(values(owner, request), clock.instant());
		trades.flush();
		return TradingPaperTradeView.of(trade);
	}

	/** {@code DELETE} ({@code If-Match} required). */
	public void delete(OwnerId owner, UUID tradeId, String ifMatch) {
		TradingPaperTrade trade = load(owner, tradeId);
		ETags.requireMatch(ifMatch, trade.getVersion());
		trades.delete(trade);
		trades.flush();
	}

	/** {@code GET /trading/trades/summary}: per currency, {@code mode} defaults to {@code PAPER}. */
	@Transactional(readOnly = true)
	public TradingTradeSummaryView summary(OwnerId owner, TradeMode mode, LocalDate from, LocalDate to) {
		Inputs.requireRange(from, to);
		TradeMode selected = mode == null ? TradeMode.PAPER : mode;
		Specification<TradingPaperTrade> specification = specification(owner,
				new TradeFilter(selected, null, from, to));
		if (trades.count(specification) > MAX_SUMMARY_TRADES) {
			throw AtlasException.rule("A summary covers at most " + MAX_SUMMARY_TRADES
					+ " trades; choose a shorter period with from and to.");
		}
		List<TradingPaperTrade> selectedTrades = trades.findAll(specification);
		return TradingTradeSummaryView.of(selected, from, to, TradeSummaryCalculator.summarise(selectedTrades));
	}

	private TradingPaperTrade load(OwnerId owner, UUID tradeId) {
		return trades.findByIdAndOwnerId(tradeId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Paper trade"));
	}

	private TradingPaperTrade.Values values(OwnerId owner, TradingPaperTradeRequest request) {
		List<FieldViolation> errors = new ArrayList<>();
		inputs.notInFuture(errors, "openedOn", request.openedOn());
		inputs.notInFuture(errors, "closedOn", request.closedOn());
		if (request.closedOn() != null && request.exitPrice() == null) {
			errors.add(FieldViolation.of("exitPrice", "NotNull", "must not be null when closedOn is set"));
		}
		if (request.closedOn() == null && request.exitPrice() != null) {
			errors.add(FieldViolation.of("closedOn", "NotNull", "must not be null when exitPrice is set"));
		}
		if (request.closedOn() != null && request.closedOn().isBefore(request.openedOn())) {
			errors.add(FieldViolation.of("closedOn", "InvalidRange", "must not be before openedOn"));
		}
		if (request.stopPrice() != null) {
			int side = request.stopPrice().compareTo(request.entryPrice());
			if (request.direction() == TradeDirection.LONG && side >= 0) {
				errors.add(FieldViolation.of("stopPrice", "InvalidRange", "must be below entryPrice for LONG"));
			}
			if (request.direction() == TradeDirection.SHORT && side <= 0) {
				errors.add(FieldViolation.of("stopPrice", "InvalidRange", "must be above entryPrice for SHORT"));
			}
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		inputs.requireTopic(owner, request.tradingTopicId());
		TradeMode mode = request.mode() == null ? TradeMode.PAPER : request.mode();
		return new TradingPaperTrade.Values(mode, request.instrument().strip(), request.direction(),
				request.openedOn(), request.closedOn(), request.entryPrice(), request.exitPrice(), request.quantity(),
				request.stopPrice(), request.fees(), request.currency(), Inputs.text(request.setup()),
				Inputs.text(request.rationale()), Inputs.text(request.lessons()), request.tradingTopicId());
	}

	private static Specification<TradingPaperTrade> specification(OwnerId owner, TradeFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.mode() != null) {
				predicates.add(cb.equal(root.get("mode"), filter.mode()));
			}
			if (filter.open() != null) {
				predicates.add(filter.open() ? cb.isNull(root.get("closedOn")) : cb.isNotNull(root.get("closedOn")));
			}
			if (filter.from() != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("openedOn"), filter.from()));
			}
			if (filter.to() != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("openedOn"), filter.to()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
