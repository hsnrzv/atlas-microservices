package dev.myatlas.fitness.application;

import java.math.BigDecimal;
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

import dev.myatlas.fitness.domain.FitnessMetric;
import dev.myatlas.fitness.domain.FitnessMetricKind;
import dev.myatlas.fitness.domain.FitnessMetricRepository;
import dev.myatlas.fitness.domain.GoalLink;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Fitness metrics (BE-8.22). */
@Service
@Transactional
public class FitnessMetricService {

	/** Filters of {@code GET /fitness/metrics}; {@code null} or empty means any. */
	public record MetricFilter(List<FitnessMetricKind> kinds, UUID goalId) {
	}

	static final Map<String, String> SORT_FIELDS = Map.of("name", "name", "createdAt", "createdAt", "updatedAt",
			"updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("name").ignoreCase());

	private final FitnessMetricRepository metrics;

	private final FitnessGoalLinks links;

	private final Clock clock;

	FitnessMetricService(FitnessMetricRepository metrics, FitnessGoalLinks links, Clock clock) {
		this.metrics = metrics;
		this.links = links;
		this.clock = clock;
	}

	public FitnessMetricView create(OwnerId owner, FitnessMetricRequest request) {
		FitnessMetric metric = new FitnessMetric(owner.value(), values(owner, null, request, GoalLink.NONE),
				clock.instant());
		metrics.saveAndFlush(metric);
		return FitnessMetricView.of(metric);
	}

	@Transactional(readOnly = true)
	public PageResponse<FitnessMetricView> list(OwnerId owner, MetricFilter filter, Integer page, Integer size,
			List<String> sort) {
		return PageResponse.of(metrics.findAll(specification(owner, filter),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)), FitnessMetricView::of);
	}

	@Transactional(readOnly = true)
	public FitnessMetricView get(OwnerId owner, UUID metricId) {
		return FitnessMetricView.of(load(owner, metricId));
	}

	/** {@code PUT} ({@code If-Match} required); the entries stay. */
	public FitnessMetricView replace(OwnerId owner, UUID metricId, String ifMatch, FitnessMetricRequest request) {
		FitnessMetric metric = load(owner, metricId);
		ETags.requireMatch(ifMatch, metric.getVersion());
		metric.edit(values(owner, metric.getId(), request, metric.getGoalLink()), clock.instant());
		metrics.flush();
		return FitnessMetricView.of(metric);
	}

	/** {@code DELETE} ({@code If-Match} required); the entries are deleted with it. */
	public void delete(OwnerId owner, UUID metricId, String ifMatch) {
		FitnessMetric metric = load(owner, metricId);
		ETags.requireMatch(ifMatch, metric.getVersion());
		metrics.delete(metric);
		metrics.flush();
	}

	FitnessMetric load(OwnerId owner, UUID metricId) {
		return metrics.findByIdAndOwnerId(metricId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Fitness metric"));
	}

	private FitnessMetric.Values values(OwnerId owner, UUID metricId, FitnessMetricRequest request,
			GoalLink current) {
		String name = request.name().strip();
		if (metrics.existsByOwnerIdAndNameIgnoreCaseAndIdNot(owner.value(), name,
				metricId == null ? new UUID(0, 0) : metricId)) {
			throw AtlasException.rule("A metric with this name already exists.");
		}
		GoalLink link = links.resolve(owner, request.goalId(), request.nodeId(), current);
		BigDecimal target = request.targetValue();
		return new FitnessMetric.Values(name, request.kind(), request.unit(), request.direction(), target,
				request.targetDate(), link, Inputs.text(request.notes()));
	}

	private static Specification<FitnessMetric> specification(OwnerId owner, MetricFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.goalId() != null) {
				predicates.add(cb.equal(root.get("goalId"), filter.goalId()));
			}
			if (filter.kinds() != null && !filter.kinds().isEmpty()) {
				predicates.add(root.get("kind").in(filter.kinds()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
