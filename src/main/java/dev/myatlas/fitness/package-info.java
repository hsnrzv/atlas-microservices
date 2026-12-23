/**
 * Fitness (project-instruction §6.5, Phase 8): the third domain extension. A profile with the owner's training
 * cadence, metrics the owner chooses (body weight, 5 km time, push-ups…) with a target and a dated history, a log of
 * training sessions and notes on products and supplements. It is not a second goal system: plans and milestones are
 * goals and nodes that the profile and metrics link to through {@link dev.myatlas.goals.GoalQueries}; weekly training
 * time is a capacity time plan, read through {@link dev.myatlas.capacity.CapacityQueries}; money that should count is
 * a finance item. References are cleared on {@link dev.myatlas.goals.GoalDeleted} and
 * {@link dev.myatlas.goals.GoalNodesDeleted}. The data is sensitive: it is never logged, and nothing is inferred
 * from it (no BMI, no recommendations); progress is plain arithmetic on the owner's own numbers.
 */
@ApplicationModule(displayName = "Fitness", allowedDependencies = { "shared", "goals", "capacity" })
package dev.myatlas.fitness;

import org.springframework.modulith.ApplicationModule;
