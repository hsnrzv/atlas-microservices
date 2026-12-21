/**
 * Dashboard ("My Atlas") and Connections: read models computed per request from the published queries of the goals,
 * ikigai, profile, finance and capacity modules (API-CONTRACT §9.1, §9.7b, PLAN-BACKEND B-13); no tables of its own.
 */
@ApplicationModule(displayName = "Dashboard",
		allowedDependencies = { "shared", "goals", "ikigai", "profile", "finance", "capacity" })
package dev.myatlas.dashboard;

import org.springframework.modulith.ApplicationModule;
