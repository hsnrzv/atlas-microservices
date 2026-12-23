package dev.myatlas.career.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.career.domain.CareerProfileRepository;
import dev.myatlas.career.domain.LearningItemRepository;
import dev.myatlas.career.domain.SkillRepository;
import dev.myatlas.goals.GoalDeleted;
import dev.myatlas.goals.GoalNodesDeleted;

/**
 * Clears career references to deleted goals and nodes in the deleting transaction (BE-8.04); the profile, skills and
 * learning items themselves stay.
 */
@Component
@Transactional
class GoalCleanup {

	private final CareerProfileRepository profiles;

	private final SkillRepository skills;

	private final LearningItemRepository items;

	private final Clock clock;

	GoalCleanup(CareerProfileRepository profiles, SkillRepository skills, LearningItemRepository items, Clock clock) {
		this.profiles = profiles;
		this.skills = skills;
		this.items = items;
		this.clock = clock;
	}

	@EventListener
	void on(GoalDeleted event) {
		Instant now = clock.instant();
		profiles.findByOwnerIdAndGoalId(event.owner().value(), event.goalId())
			.ifPresent(profile -> profile.detachGoal(now));
		skills.findByOwnerIdAndGoalId(event.owner().value(), event.goalId()).forEach(skill -> skill.detachGoal(now));
		items.findByOwnerIdAndGoalId(event.owner().value(), event.goalId()).forEach(item -> item.detachGoal(now));
	}

	@EventListener
	void on(GoalNodesDeleted event) {
		Instant now = clock.instant();
		skills.findByOwnerIdAndNodeIdIn(event.owner().value(), event.nodeIds())
			.forEach(skill -> skill.detachNode(now));
		items.findByOwnerIdAndNodeIdIn(event.owner().value(), event.nodeIds())
			.forEach(item -> item.detachNode(now));
	}

}
