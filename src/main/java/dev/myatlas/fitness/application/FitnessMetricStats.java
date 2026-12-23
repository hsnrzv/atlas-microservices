package dev.myatlas.fitness.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import dev.myatlas.fitness.domain.MetricProgressCalculator.Reading;

/** Reads the entry count and the first and latest entry of metrics in one query (inputs of the progress). */
@Component
class FitnessMetricStats {

	record Stats(long count, Reading first, Reading latest) {

		static final Stats NONE = new Stats(0, null, null);

	}

	private final JdbcClient jdbc;

	FitnessMetricStats(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Metrics without entries are absent from the result. */
	Map<UUID, Stats> of(Collection<UUID> metricIds) {
		Map<UUID, Stats> stats = new HashMap<>();
		if (metricIds.isEmpty()) {
			return stats;
		}
		jdbc.sql("""
				select c.metric_id, c.entries, f.measured_on as first_on, f.value as first_value,
				       l.measured_on as latest_on, l.value as latest_value
				  from (select metric_id, count(*) as entries from fitness_metric_entry
				         where metric_id in (:ids) group by metric_id) c
				  cross join lateral (select measured_on, value from fitness_metric_entry e
				         where e.metric_id = c.metric_id order by measured_on, created_at, id limit 1) f
				  cross join lateral (select measured_on, value from fitness_metric_entry e
				         where e.metric_id = c.metric_id order by measured_on desc, created_at desc, id desc limit 1) l
				""")
			.param("ids", metricIds)
			.query((rs, row) -> {
				stats.put(rs.getObject("metric_id", UUID.class),
						new Stats(rs.getLong("entries"),
								new Reading(rs.getObject("first_on", LocalDate.class),
										rs.getObject("first_value", BigDecimal.class)),
								new Reading(rs.getObject("latest_on", LocalDate.class),
										rs.getObject("latest_value", BigDecimal.class))));
				return null;
			})
			.list();
		return stats;
	}

	Stats of(UUID metricId) {
		return of(java.util.List.of(metricId)).getOrDefault(metricId, Stats.NONE);
	}

}
