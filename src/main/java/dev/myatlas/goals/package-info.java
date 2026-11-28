/**
 * Goals (UI: Destinations), their node trees (Waypoints and Steps), dependencies, progress, rewards (Milestone
 * Awards), notes, links and change log (API-CONTRACT §9.5–§9.7a). The base package is the published API: the status
 * enums, {@link dev.myatlas.goals.Progress} and the read-only {@link dev.myatlas.goals.GoalQueries} used by the
 * dashboard.
 */
@ApplicationModule(displayName = "Goals", allowedDependencies = { "shared", "ikigai" })
package dev.myatlas.goals;

import org.springframework.modulith.ApplicationModule;
