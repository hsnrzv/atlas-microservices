package dev.myatlas.export.application;

import io.swagger.v3.oas.annotations.media.Schema;

/** How many nodes a roadmap export shows (project-instruction §14.1). */
@Schema(name = "ExportDetailLevel", description = "OVERVIEW: goals only; KEY_MILESTONES: goals and Waypoints "
		+ "(MILESTONE, CHECKPOINT); DETAILED: every node")
public enum DetailLevel {

	OVERVIEW, KEY_MILESTONES, DETAILED

}
