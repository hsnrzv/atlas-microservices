/**
 * Relationship and living arrangement (project-instruction §6.4, Phase 8, extension 6): living plans that describe a
 * planned change of the owner's living arrangement and the requirements that must be true first. Private and
 * optional: there are no partner profiles, contacts or data about other people, only the owner's own free text. It is
 * not a second goal system: the steps are nodes of the linked goal (checked through
 * {@link dev.myatlas.goals.GoalQueries}), and moving costs, deposit and rent are finance goal impacts on that goal,
 * which a plan only lists through {@link dev.myatlas.finance.FinanceQueries#goalImpacts}. References are cleared on
 * {@link dev.myatlas.goals.GoalDeleted} and {@link dev.myatlas.goals.GoalNodesDeleted}. The data is sensitive: it is
 * never logged, exported or shown on the dashboard.
 */
@ApplicationModule(displayName = "Relationship", allowedDependencies = { "shared", "goals", "finance" })
package dev.myatlas.relationship;

import org.springframework.modulith.ApplicationModule;
