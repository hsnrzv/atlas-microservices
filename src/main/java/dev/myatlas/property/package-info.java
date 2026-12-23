/**
 * Property (project-instruction §6.3, Phase 8, extension 5): candidate properties the owner compares with their own
 * assumptions (price, one-off and running costs, financing options, expected rent and vacancy) and a transparent,
 * deterministic evaluation of them. It is not a second goal system and not part of finance: the purchase plan is a
 * goal with nodes that candidates link to through {@link dev.myatlas.goals.GoalQueries}, and money that should count
 * (down payment, loan, rental income) is a finance goal impact the owner enters on that goal. Evaluations never
 * create or change finance data and are not advice: no valuation, market data, tax or legal calculation. References
 * are cleared on {@link dev.myatlas.goals.GoalDeleted} and {@link dev.myatlas.goals.GoalNodesDeleted}.
 */
@ApplicationModule(displayName = "Property", allowedDependencies = { "shared", "goals" })
package dev.myatlas.property;

import org.springframework.modulith.ApplicationModule;
