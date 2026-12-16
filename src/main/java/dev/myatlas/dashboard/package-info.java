/**
 * Dashboard ("My Atlas") and Connections: read models computed per request from the published queries of the goals,
 * ikigai and profile modules (API-CONTRACT §9.1, §9.7b, PLAN-BACKEND B-13); no tables of its own.
 */
@ApplicationModule(displayName = "Dashboard", allowedDependencies = { "shared", "goals", "ikigai", "profile" })
package dev.myatlas.dashboard;

import org.springframework.modulith.ApplicationModule;
