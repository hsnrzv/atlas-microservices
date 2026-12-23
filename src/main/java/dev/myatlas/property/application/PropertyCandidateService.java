package dev.myatlas.property.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.property.application.PropertyCandidateRequest.PropertyCostItemInput;
import dev.myatlas.property.application.PropertyCandidateRequest.PropertyFinancingOptionInput;
import dev.myatlas.property.domain.CostItem;
import dev.myatlas.property.domain.FinancingOption;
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

/**
 * Candidate properties (BE-8.41) with their cost items and financing options embedded in the candidate's {@code PUT}
 * (BE-8.42): CRUD, filters and goal links.
 */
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
		PropertyCandidate candidate = new PropertyCandidate(owner.value(),
				values(owner, request, GoalLink.NONE, Set.of(), Set.of()), clock.instant());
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
		PropertyCandidate.Values values = values(owner, request, candidate.getGoalLink(), candidate.costItemIds(),
				candidate.financingOptionIds());
		if (candidate.selectionChanges(values)) {
			candidate.clearSelection();
			candidates.flush();
		}
		candidate.edit(values, clock.instant());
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

	/**
	 * The evaluation with {@code financingOptionId}, or by default the selected option or none (BE-8.43). Reads only;
	 * never creates or changes finance data.
	 */
	@Transactional(readOnly = true)
	public PropertyEvaluationView evaluate(OwnerId owner, UUID candidateId, UUID financingOptionId) {
		PropertyCandidate candidate = load(owner, candidateId);
		FinancingOption option = candidate.getFinancingOptions()
			.stream()
			.filter(financingOptionId == null ? FinancingOption::isSelected
					: o -> o.getId().equals(financingOptionId))
			.findFirst()
			.orElse(null);
		if (financingOptionId != null && option == null) {
			throw AtlasException.notFound("Financing option");
		}
		PropertyEvaluator.Loan loan = option == null ? null
				: new PropertyEvaluator.Loan(option.getPrincipal(), option.getAnnualInterestPercent(),
						option.getTermMonths(), option.getRepayment());
		List<PropertyEvaluator.Cost> costs = candidate.getCostItems()
			.stream()
			.map(item -> new PropertyEvaluator.Cost(item.getKind(), item.getAmount()))
			.toList();
		PropertyEvaluator.Result result = PropertyEvaluator.evaluate(new PropertyEvaluator.Input(
				candidate.getPurchasePrice(), candidate.getExpectedMonthlyRent(), candidate.getVacancyPercent(), costs,
				loan));
		return PropertyEvaluationView.of(candidate, option, result);
	}

	PropertyCandidate load(OwnerId owner, UUID candidateId) {
		return candidates.findByIdAndOwnerId(candidateId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Property candidate"));
	}

	private PropertyCandidate.Values values(OwnerId owner, PropertyCandidateRequest request, GoalLink current,
			Set<UUID> costItemIds, Set<UUID> financingOptionIds) {
		String currency = request.currency();
		List<PropertyCostItemInput> costItems = request.costItems() == null ? List.of() : request.costItems();
		List<PropertyFinancingOptionInput> options = request.financingOptions() == null ? List.of()
				: request.financingOptions();
		if (costItems.size() > PropertyCandidateRequest.MAX_COST_ITEMS) {
			throw AtlasException
				.rule("A candidate has at most " + PropertyCandidateRequest.MAX_COST_ITEMS + " cost items.");
		}
		if (options.size() > PropertyCandidateRequest.MAX_FINANCING_OPTIONS) {
			throw AtlasException.rule(
					"A candidate has at most " + PropertyCandidateRequest.MAX_FINANCING_OPTIONS + " financing options.");
		}
		List<FieldViolation> errors = new ArrayList<>();
		Decimals.checkAmount("purchasePrice", request.purchasePrice(), currency, errors);
		Decimals.checkAmount("expectedMonthlyRent", request.expectedMonthlyRent(), currency, errors);
		checkIds("costItems", costItems, PropertyCostItemInput::id, costItemIds, errors);
		for (int i = 0; i < costItems.size(); i++) {
			Decimals.checkAmount("costItems[" + i + "].amount", costItems.get(i).amount(), currency, errors);
		}
		checkIds("financingOptions", options, PropertyFinancingOptionInput::id, financingOptionIds, errors);
		boolean selected = false;
		for (int i = 0; i < options.size(); i++) {
			PropertyFinancingOptionInput option = options.get(i);
			Decimals.checkAmount("financingOptions[" + i + "].principal", option.principal(), currency, errors);
			if (Boolean.TRUE.equals(option.selected())) {
				if (selected) {
					errors.add(FieldViolation.of("financingOptions[" + i + "].selected", "SingleSelection",
							"only one financing option can be selected"));
				}
				selected = true;
			}
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		GoalLink link = links.resolve(owner, request.goalId(), request.nodeId(), current);
		PropertyCandidateStage stage = request.stage() == null ? PropertyCandidateStage.IDEA : request.stage();
		return new PropertyCandidate.Values(request.title().strip(), GoalLinks.text(request.locationLabel()),
				GoalLinks.text(request.listingUrl()), stage, currency,
				Decimals.amount(request.purchasePrice(), currency), Decimals.scaled(request.livingAreaSqm(), 2),
				Decimals.amount(request.expectedMonthlyRent(), currency), Decimals.scaled(request.vacancyPercent(), 2),
				request.estimateDate(), link, GoalLinks.text(request.notes()),
				costItems.stream()
					.map(item -> new CostItem.Values(item.id(), item.label().strip(), item.kind(),
							Decimals.amount(item.amount(), currency)))
					.toList(),
				options.stream()
					.map(option -> new FinancingOption.Values(option.id(), option.label().strip(),
							Decimals.amount(option.principal(), currency),
							Decimals.scaled(option.annualInterestPercent(), 3), option.termMonths(),
							option.repayment(), Boolean.TRUE.equals(option.selected())))
					.toList());
	}

	private static <I> void checkIds(String list, List<I> inputs, Function<I, UUID> idOf, Set<UUID> existing,
			List<FieldViolation> errors) {
		Set<UUID> seen = new HashSet<>();
		for (int i = 0; i < inputs.size(); i++) {
			UUID id = idOf.apply(inputs.get(i));
			if (id == null) {
				continue;
			}
			String field = list + "[" + i + "].id";
			if (!existing.contains(id)) {
				errors.add(FieldViolation.of(field, "Unknown", "is not an entry of this candidate; omit it to add one"));
			}
			else if (!seen.add(id)) {
				errors.add(FieldViolation.of(field, "Duplicate", "is listed more than once"));
			}
		}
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
