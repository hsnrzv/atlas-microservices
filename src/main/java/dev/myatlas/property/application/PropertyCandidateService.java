package dev.myatlas.property.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.property.domain.GoalLink;
import dev.myatlas.property.domain.PropertyCandidate;
import dev.myatlas.property.domain.PropertyCandidateRepository;
import dev.myatlas.property.domain.PropertyCandidateStage;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Candidate properties (BE-8.41): CRUD, filters and goal links. */
@Service
@Transactional
public class PropertyCandidateService {

	/** Filters of {@code GET /property/candidates}; {@code null} or empty means any. */
	public record CandidateFilter(List<PropertyCandidateStage> stages, UUID goalId) {
	}

	static final Map<String, String> SORT_FIELDS = Map.of("title", "title", "stage", "stage", "createdAt",
			"createdAt", "updatedAt", "updatedAt", "purchasePrice", "purchasePrice");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id"));

	private final PropertyCandidateRepository candidates;

	private final GoalLinks links;

	private final Clock clock;

	PropertyCandidateService(PropertyCandidateRepository candidates, GoalLinks links, Clock clock) {
		this.candidates = candidates;
		this.links = links;
		this.clock = clock;
	}

	public PropertyCandidateView create(OwnerId owner, PropertyCandidateRequest request) {
		PropertyCandidate candidate = new PropertyCandidate(owner.value(), values(owner, request, GoalLink.NONE),
				clock.instant());
		candidates.saveAndFlush(candidate);
		return PropertyCandidateView.of(candidate);
	}

	@Transactional(readOnly = true)
	public PageResponse<PropertyCandidateView> list(OwnerId owner, CandidateFilter filter, Integer page, Integer size,
			List<String> sort) {
		return PageResponse.of(candidates.findAll(specification(owner, filter),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)), PropertyCandidateView::of);
	}

	@Transactional(readOnly = true)
	public PropertyCandidateView get(OwnerId owner, UUID candidateId) {
		return PropertyCandidateView.of(load(owner, candidateId));
	}

	/** {@code PUT} ({@code If-Match} required). */
	public PropertyCandidateView replace(OwnerId owner, UUID candidateId, String ifMatch,
			PropertyCandidateRequest request) {
		PropertyCandidate candidate = load(owner, candidateId);
		ETags.requireMatch(ifMatch, candidate.getVersion());
		candidate.edit(values(owner, request, candidate.getGoalLink()), clock.instant());
		candidates.flush();
		return PropertyCandidateView.of(candidate);
	}

	/** {@code DELETE} ({@code If-Match} required). */
	public void delete(OwnerId owner, UUID candidateId, String ifMatch) {
		PropertyCandidate candidate = load(owner, candidateId);
		ETags.requireMatch(ifMatch, candidate.getVersion());
		candidates.delete(candidate);
		candidates.flush();
	}

	PropertyCandidate load(OwnerId owner, UUID candidateId) {
		return candidates.findByIdAndOwnerId(candidateId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Property candidate"));
	}

	private PropertyCandidate.Values values(OwnerId owner, PropertyCandidateRequest request, GoalLink current) {
		String currency = request.currency();
		List<FieldViolation> errors = new ArrayList<>();
		Decimals.checkAmount("purchasePrice", request.purchasePrice(), currency, errors);
		Decimals.checkAmount("expectedMonthlyRent", request.expectedMonthlyRent(), currency, errors);
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		GoalLink link = links.resolve(owner, request.goalId(), request.nodeId(), current);
		PropertyCandidateStage stage = request.stage() == null ? PropertyCandidateStage.IDEA : request.stage();
		return new PropertyCandidate.Values(request.title().strip(), GoalLinks.text(request.locationLabel()),
				GoalLinks.text(request.listingUrl()), stage, currency,
				Decimals.amount(request.purchasePrice(), currency), Decimals.scaled(request.livingAreaSqm(), 2),
				Decimals.amount(request.expectedMonthlyRent(), currency), Decimals.scaled(request.vacancyPercent(), 2),
				request.estimateDate(), link, GoalLinks.text(request.notes()));
	}

	private static Specification<PropertyCandidate> specification(OwnerId owner, CandidateFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.stages() != null && !filter.stages().isEmpty()) {
				predicates.add(root.get("stage").in(filter.stages()));
			}
			if (filter.goalId() != null) {
				predicates.add(cb.equal(root.get("goalId"), filter.goalId()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
