/**
 * Hobbies (project-instruction §6.8, Phase 8 extension 2): hobbies the owner practises and wants to improve, with
 * priority, status, desired outcome, target level and a cadence target, dated self-assessments of the current level
 * and a log of practice sessions. It is not a second goal system: plans and milestones are a goal and its nodes that
 * a hobby links to through {@link dev.myatlas.goals.GoalQueries}; planned weekly time is a capacity time plan on that
 * goal (read, never written, through {@link dev.myatlas.capacity.CapacityQueries}); equipment and courses are finance
 * goal impacts. The module stores no money. References are cleared on {@link dev.myatlas.goals.GoalDeleted} and
 * {@link dev.myatlas.goals.GoalNodesDeleted}.
 */
@ApplicationModule(displayName = "Hobbies", allowedDependencies = { "shared", "goals", "capacity" })
package dev.myatlas.hobbies;

import org.springframework.modulith.ApplicationModule;
