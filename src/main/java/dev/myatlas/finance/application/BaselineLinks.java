package dev.myatlas.finance.application;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import dev.myatlas.finance.application.GoalImpactView.BaselineItemRef;
import dev.myatlas.finance.application.GoalImpactView.BaselineItemType;
import dev.myatlas.shared.OwnerId;

/** Which actual baseline item realises which impact ({@code origin_impact_id}). */
@Component
class BaselineLinks {

	private final JdbcClient jdbc;

	BaselineLinks(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	Map<UUID, BaselineItemRef> of(OwnerId owner, Collection<UUID> impactIds) {
		Map<UUID, BaselineItemRef> links = new HashMap<>();
		if (impactIds.isEmpty()) {
			return links;
		}
		jdbc.sql("""
				select 'INCOME_SOURCE' as type, id, origin_impact_id from finance_income_source
				where owner_id = :owner and origin_impact_id in (:ids)
				union all
				select 'EXPENSE', id, origin_impact_id from finance_expense
				where owner_id = :owner and origin_impact_id in (:ids)
				union all
				select 'SAVING_POSITION', id, origin_impact_id from finance_saving_position
				where owner_id = :owner and origin_impact_id in (:ids)""")
			.param("owner", owner.value())
			.param("ids", impactIds)
			.query((rs, row) -> Map.entry(rs.getObject("origin_impact_id", UUID.class), new BaselineItemRef(
					BaselineItemType.valueOf(rs.getString("type")), rs.getObject("id", UUID.class))))
			.list()
			.forEach(entry -> links.put(entry.getKey(), entry.getValue()));
		return links;
	}

	BaselineItemRef of(OwnerId owner, UUID impactId) {
		return of(owner, List.of(impactId)).get(impactId);
	}

}
