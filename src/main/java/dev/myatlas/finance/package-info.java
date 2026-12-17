/**
 * Finance (API-CONTRACT §9.8): the owner's actual baseline (income, expenses, saving positions), goal financial
 * impacts with their state (planned, scenario, committed, realised), scenarios, the deterministic monthly projection
 * and stored projection snapshots. Planned impacts never change the actual baseline; realising one creates or links
 * the baseline item (project-instruction §7.2). The base package is the published API: the baseline request types,
 * {@link dev.myatlas.finance.FinanceOnboarding} for the wizard and {@link dev.myatlas.finance.FinanceQueries} for the
 * dashboard. Reads goals only through {@link dev.myatlas.goals.GoalQueries} and cleans up its goal references on
 * {@link dev.myatlas.goals.GoalDeleted} and {@link dev.myatlas.goals.GoalNodesDeleted}.
 */
@ApplicationModule(displayName = "Finance", allowedDependencies = { "shared", "goals" })
package dev.myatlas.finance;

import org.springframework.modulith.ApplicationModule;
