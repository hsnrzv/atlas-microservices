package dev.myatlas.tradinglearning.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.tradinglearning.domain.TradingRiskReview;
import dev.myatlas.tradinglearning.domain.TradingRiskReviewRepository;

/** Risk reviews (BE-8.65): did the owner follow their own rules over a period. */
@Service
@Transactional
public class TradingRiskReviewService {

	static final Map<String, String> SORT_FIELDS = Map.of("reviewedOn", "reviewedOn", "periodFrom", "periodFrom",
			"createdAt", "createdAt", "updatedAt", "updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("reviewedOn"), Sort.Order.desc("createdAt"));

	private final TradingRiskReviewRepository reviews;

	private final Inputs inputs;

	private final Clock clock;

	TradingRiskReviewService(TradingRiskReviewRepository reviews, Inputs inputs, Clock clock) {
		this.reviews = reviews;
		this.inputs = inputs;
		this.clock = clock;
	}

	public TradingRiskReviewView create(OwnerId owner, TradingRiskReviewRequest request) {
		TradingRiskReview review = new TradingRiskReview(owner.value(), values(request), clock.instant());
		reviews.saveAndFlush(review);
		return TradingRiskReviewView.of(review);
	}

	@Transactional(readOnly = true)
	public PageResponse<TradingRiskReviewView> list(OwnerId owner, Integer page, Integer size, List<String> sort) {
		return PageResponse.of(
				reviews.findByOwnerId(owner.value(), PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)),
				TradingRiskReviewView::of);
	}

	@Transactional(readOnly = true)
	public TradingRiskReviewView get(OwnerId owner, UUID reviewId) {
		return TradingRiskReviewView.of(load(owner, reviewId));
	}

	/** {@code PUT} ({@code If-Match} required). */
	public TradingRiskReviewView replace(OwnerId owner, UUID reviewId, String ifMatch,
			TradingRiskReviewRequest request) {
		TradingRiskReview review = load(owner, reviewId);
		ETags.requireMatch(ifMatch, review.getVersion());
		review.edit(values(request), clock.instant());
		reviews.flush();
		return TradingRiskReviewView.of(review);
	}

	/** {@code DELETE} ({@code If-Match} required). */
	public void delete(OwnerId owner, UUID reviewId, String ifMatch) {
		TradingRiskReview review = load(owner, reviewId);
		ETags.requireMatch(ifMatch, review.getVersion());
		reviews.delete(review);
		reviews.flush();
	}

	private TradingRiskReview load(OwnerId owner, UUID reviewId) {
		return reviews.findByIdAndOwnerId(reviewId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Risk review"));
	}

	private TradingRiskReview.Values values(TradingRiskReviewRequest request) {
		List<FieldViolation> errors = new ArrayList<>();
		inputs.notInFuture(errors, "reviewedOn", request.reviewedOn());
		inputs.notInFuture(errors, "periodFrom", request.periodFrom());
		inputs.notInFuture(errors, "periodTo", request.periodTo());
		if (request.periodTo().isBefore(request.periodFrom())) {
			errors.add(FieldViolation.of("periodTo", "InvalidRange", "must not be before periodFrom"));
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		return new TradingRiskReview.Values(request.reviewedOn(), request.periodFrom(), request.periodTo(),
				request.rulesFollowed(), percent(request.maxRiskPerTradePercent()), Inputs.text(request.notes()));
	}

	private static BigDecimal percent(BigDecimal value) {
		return value == null ? null : value.setScale(2, RoundingMode.UNNECESSARY);
	}

}
