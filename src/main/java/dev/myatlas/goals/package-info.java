/**
 * Goals (UI: Destinations), their node trees (Waypoints and Steps), dependencies, progress, rewards (Milestone
 * Awards), notes, links and change log (API-CONTRACT §9.5–§9.7a). The base package is the published API: the status
 * enums, {@link dev.myatlas.goals.Progress} and the read-only {@link dev.myatlas.goals.GoalQueries} used by the
 * dashboard. Depends on {@code profile} only for the {@link dev.myatlas.profile.OwnerRegistered} event that seeds
 * the demo goal (B-11).
 */
@ApplicationModule(displayName = "Goals", allowedDependencies = { "shared", "ikigai", "profile" })
package dev.myatlas.goals;

import org.springframework.modulith.ApplicationModule;
