package dev.myatlas.goals.application;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import dev.myatlas.goals.domain.ChangeLogEntry;
import dev.myatlas.goals.domain.ChangeLogRepository;
import dev.myatlas.shared.OwnerId;

/** Writes the append-only goal history (PLAN-DATABASE §5.10); {@code actor null} marks a derived change. */
@Component
class ChangeLog {

	private static final TypeReference<Map<String, Object>> DETAILS = new TypeReference<>() {
	};

	private final ChangeLogRepository entries;

	private final JsonMapper json;

	ChangeLog(ChangeLogRepository entries, JsonMapper json) {
		this.entries = entries;
		this.json = json;
	}

	void record(OwnerId actor, UUID goalId, UUID nodeId, String changeType, Instant now, Object... details) {
		Map<String, Object> map = new LinkedHashMap<>();
		for (int i = 0; i + 1 < details.length; i += 2) {
			Object value = details[i + 1];
			map.put((String) details[i], value instanceof Enum<?> e ? e.name() : value);
		}
		entries.save(new ChangeLogEntry(goalId, nodeId, changeType, json.writeValueAsString(map),
				actor == null ? null : actor.value(), now));
	}

	void system(UUID goalId, UUID nodeId, String changeType, Instant now, Object... details) {
		record(null, goalId, nodeId, changeType, now, details);
	}

	HistoryEntryView view(ChangeLogEntry entry) {
		Map<String, Object> details = entry.getDetails() == null ? Map.of()
				: json.readValue(entry.getDetails(), DETAILS);
		return new HistoryEntryView(entry.getId(), entry.getNodeId(), entry.getChangeType(), details,
				entry.isSystem(), entry.getOccurredAt());
	}

}
