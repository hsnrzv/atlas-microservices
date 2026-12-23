/**
 * Freelance (project-instruction §6.6, Phase 8 extension 4): the side-business pipeline. A profile with the target
 * monthly side income and the number and kinds of projects the owner wants, the projects themselves (lead to
 * completed or lost, an information-only estimated value) and the hours worked on them. It is not a second goal or
 * finance system: milestones are goal nodes, capacity is a capacity time plan, and money that counts stays in
 * finance (O-5). A project only stores links to finance {@code INCOME} goal impacts and reads them through
 * {@link dev.myatlas.finance.FinanceQueries} to show expected and realised income side by side; it never writes
 * finance. Goal references are checked through {@link dev.myatlas.goals.GoalQueries} and cleared on
 * {@link dev.myatlas.goals.GoalDeleted} and {@link dev.myatlas.goals.GoalNodesDeleted}.
 */
@ApplicationModule(displayName = "Freelance", allowedDependencies = { "shared", "goals", "finance" })
package dev.myatlas.freelance;

import org.springframework.modulith.ApplicationModule;
