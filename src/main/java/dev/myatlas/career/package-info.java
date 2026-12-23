/**
 * Career (project-instruction §6.2, Phase 8): the first domain extension. The owner's current and target role,
 * skills with self-assessed levels and their history, and learning items (books, courses, certifications, practice
 * projects) with user-supplied links. It is not a second goal system: learning milestones are goal nodes, and
 * skills, items and the profile attach to the owner's goals and nodes through {@link dev.myatlas.goals.GoalQueries};
 * study time is planned with capacity time plans and money with finance goal impacts for the same goal. References
 * are cleared on {@link dev.myatlas.goals.GoalDeleted} and {@link dev.myatlas.goals.GoalNodesDeleted}. Nothing is
 * looked up, suggested or claimed: every link, level and cost is what the owner entered.
 */
@ApplicationModule(displayName = "Career", allowedDependencies = { "shared", "goals" })
package dev.myatlas.career;

import org.springframework.modulith.ApplicationModule;
