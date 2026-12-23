package dev.myatlas.fitness.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.fitness.domain.FitnessMetric;
import dev.myatlas.fitness.domain.FitnessMetricEntryRepository;
import dev.myatlas.fitness.domain.FitnessMetricKind;
import dev.myatlas.fitness.domain.FitnessMetricRepository;
import dev.myatlas.fitness.domain.GoalLink;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Fitness metrics (BE-8.22) with their derived progress (BE-8.23). */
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

	private final FitnessMetricEntryRepository entries;

	private final FitnessMetricStats stats;

	private final FitnessGoalLinks links;

	private final Clock clock;

	FitnessMetricService(FitnessMetricRepository metrics, FitnessMetricEntryRepository entries,
			FitnessMetricStats stats, FitnessGoalLinks links, Clock clock) {
		this.metrics = metrics;
		this.entries = entries;
		this.stats = stats;
		this.links = links;
		this.clock = clock;
	}

	public FitnessMetricView create(OwnerId owner, FitnessMetricRequest request) {
		FitnessMetric metric = new FitnessMetric(owner.value(), values(owner, null, request, GoalLink.NONE),
				clock.instant());
		metrics.saveAndFlush(metric);
		return FitnessMetricView.of(metric, FitnessMetricStats.Stats.NONE);
	}

	@Transactional(readOnly = true)
	public PageResponse<FitnessMetricView> list(OwnerId owner, MetricFilter filter, Integer page, Integer size,
			List<String> sort) {
		Page<FitnessMetric> found = metrics.findAll(specification(owner, filter),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT));
		Map<UUID, FitnessMetricStats.Stats> pageStats = stats.of(found.map(FitnessMetric::getId).getContent());
		return PageResponse.of(found, metric -> FitnessMetricView.of(metric,
				pageStats.getOrDefault(metric.getId(), FitnessMetricStats.Stats.NONE)));
	}

	@Transactional(readOnly = true)
	public FitnessMetricView get(OwnerId owner, UUID metricId) {
		return view(load(owner, metricId));
	}

	/** {@code PUT} ({@code If-Match} required); the entries stay, so their unit cannot change. */
	public FitnessMetricView replace(OwnerId owner, UUID metricId, String ifMatch, FitnessMetricRequest request) {
		FitnessMetric metric = load(owner, metricId);
		ETags.requireMatch(ifMatch, metric.getVersion());
		FitnessMetric.Values values = values(owner, metric.getId(), request, metric.getGoalLink());
		if (values.unit() != metric.getUnit() && entries.existsByMetricId(metric.getId())) {
			throw AtlasException.rule("The unit of a metric with entries cannot change; values are never converted.");
		}
		metric.edit(values, clock.instant());
		metrics.flush();
		return view(metric);
	}

	/** {@code DELETE} ({@code If-Match} required); the entries are deleted with it. */
	public void delete(OwnerId owner, UUID metricId, String ifMatch) {
		FitnessMetric metric = load(owner, metricId);
		ETags.requireMatch(ifMatch, metric.getVersion());
		metrics.delete(metric);
		metrics.flush();
	}

	/** The view with the current progress; call after flushing pending entry changes. */
	FitnessMetricView view(FitnessMetric metric) {
		return FitnessMetricView.of(metric, stats.of(metric.getId()));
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
