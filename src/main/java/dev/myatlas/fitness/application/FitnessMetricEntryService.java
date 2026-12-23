package dev.myatlas.fitness.application;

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

import dev.myatlas.fitness.domain.FitnessMetric;
import dev.myatlas.fitness.domain.FitnessMetricEntry;
import dev.myatlas.fitness.domain.FitnessMetricEntryRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** The dated entries of a fitness metric (BE-8.23); each change bumps the metric's version. */
@Service
@Transactional
public class FitnessMetricEntryService {

	static final int MAX_ENTRIES = 1000;

	static final Map<String, String> SORT_FIELDS = Map.of("measuredOn", "measuredOn", "createdAt", "createdAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("measuredOn"), Sort.Order.desc("createdAt"));

	private final FitnessMetricService metrics;

	private final FitnessMetricEntryRepository entries;

	private final Clock clock;

	FitnessMetricEntryService(FitnessMetricService metrics, FitnessMetricEntryRepository entries, Clock clock) {
		this.metrics = metrics;
		this.entries = entries;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public PageResponse<FitnessMetricEntryView> list(OwnerId owner, UUID metricId, LocalDate from, LocalDate to,
			Integer page, Integer size, List<String> sort) {
		Inputs.requireRange(from, to);
		FitnessMetric metric = metrics.load(owner, metricId);
		return PageResponse.of(entries.findAll(specification(metric, from, to),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)),
				entry -> FitnessMetricEntryView.of(entry, metric.getUnit()));
	}

	/** Records an entry; no {@code If-Match} needed since it only adds history. Returns the metric. */
	public FitnessMetricView add(OwnerId owner, UUID metricId, FitnessMetricEntryRequest request) {
		FitnessMetric metric = metrics.load(owner, metricId);
		Inputs.requireNotInFuture("measuredOn", request.measuredOn(), clock);
		if (entries.countByMetricId(metric.getId()) >= MAX_ENTRIES) {
			throw AtlasException.rule("A metric keeps at most " + MAX_ENTRIES + " entries; delete old ones first.");
		}
		entries.save(new FitnessMetricEntry(metric, request.measuredOn(), request.value(),
				Inputs.text(request.note()), clock.instant()));
		metric.entriesChanged(clock.instant());
		entries.flush();
		return metrics.view(metric);
	}

	/** Removes an entry ({@code If-Match} of the metric required). */
	public void delete(OwnerId owner, UUID metricId, UUID entryId, String ifMatch) {
		FitnessMetric metric = metrics.load(owner, metricId);
		ETags.requireMatch(ifMatch, metric.getVersion());
		FitnessMetricEntry entry = entries.findByIdAndMetricIdAndOwnerId(entryId, metric.getId(), owner.value())
			.orElseThrow(() -> AtlasException.notFound("Fitness metric entry"));
		entries.delete(entry);
		metric.entriesChanged(clock.instant());
		entries.flush();
	}

	private static Specification<FitnessMetricEntry> specification(FitnessMetric metric, LocalDate from,
			LocalDate to) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("metricId"), metric.getId()));
			if (from != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("measuredOn"), from));
			}
			if (to != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("measuredOn"), to));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
