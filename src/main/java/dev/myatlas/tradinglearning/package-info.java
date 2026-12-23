/**
 * Trading learning (project-instruction §6.7, Phase 8 extension 7): a learning workspace for trading. Topics the
 * owner studies with one self-assessed level, a journal with study minutes, a log of paper trades (or real trades
 * written down for review) with deterministic results, and periodic risk reviews against the owner's own rules. It is
 * not a second goal system: learning milestones are goal nodes, and topics attach to the owner's goals and nodes
 * through {@link dev.myatlas.goals.GoalQueries}; references are cleared on {@link dev.myatlas.goals.GoalDeleted} and
 * {@link dev.myatlas.goals.GoalNodesDeleted}. Instruments are free text; nothing is fetched, priced, signalled or
 * recommended, and trade results are information only: they never reach finance.
 */
@ApplicationModule(displayName = "Trading learning", allowedDependencies = { "shared", "goals" })
package dev.myatlas.tradinglearning;

import org.springframework.modulith.ApplicationModule;
