package dev.myatlas.export.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import dev.myatlas.goals.NodeType;
import dev.myatlas.ikigai.IkigaiAreaKey;

/** The data options of an export (project-instruction §14.3 {@code ExportOptions}); rendering options stay local. */
public final class ExportOptions {

	private ExportOptions() {
	}

	/**
	 * Roadmap options. {@code goalIds} and {@code areaKeys} select goals (empty: every non-archived goal); a goal
	 * matches an area through its primary or a secondary Life Dimension.
	 */
	public record Roadmap(List<UUID> goalIds, List<IkigaiAreaKey> areaKeys, LocalDate from, LocalDate to,
			DetailLevel detailLevel, boolean includeRewards, boolean includeNotes, boolean includeFinancialImpacts) {

		public Roadmap {
			goalIds = goalIds == null ? List.of() : List.copyOf(goalIds);
			areaKeys = areaKeys == null ? List.of() : List.copyOf(areaKeys);
			detailLevel = detailLevel == null ? DetailLevel.KEY_MILESTONES : detailLevel;
		}

	}

	/** Calendar options; {@code nodeTypes} empty means the Waypoints. */
	public record Calendar(List<UUID> goalIds, List<IkigaiAreaKey> areaKeys, LocalDate from, LocalDate to,
			List<NodeType> nodeTypes, boolean includeRewards) {

		public Calendar {
			goalIds = goalIds == null ? List.of() : List.copyOf(goalIds);
			areaKeys = areaKeys == null ? List.of() : List.copyOf(areaKeys);
			nodeTypes = nodeTypes == null ? List.of() : List.copyOf(nodeTypes);
		}

	}

}
