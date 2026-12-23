/**
 * Export data (API-CONTRACT §9.10, project-instruction §14): filtered, presentation-ready models for the roadmap
 * wallpaper/poster and the calendar PDF, which the frontend renders on the device. Computed per request from the
 * published queries of the goals, ikigai, profile and finance modules; no tables of its own. Private notes and
 * financial details are only included on the owner's explicit request. Account export (Phase 9) is a different
 * feature owned by {@code profile}.
 */
@ApplicationModule(displayName = "Export", allowedDependencies = { "shared", "goals", "ikigai", "profile", "finance" })
package dev.myatlas.export;

import org.springframework.modulith.ApplicationModule;
