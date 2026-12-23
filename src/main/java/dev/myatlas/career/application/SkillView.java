package dev.myatlas.career.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.career.domain.Skill;
import dev.myatlas.career.domain.SkillAssessment;

/** A skill with its derived current level (the latest assessment) and gap to the target level. */
@Schema(name = "Skill")
public record SkillView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String category,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer targetLevel,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "Level of the latest assessment (by date, then entry)") Integer currentLevel,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "max(0, targetLevel - currentLevel); null unless both are known") Integer gap,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate lastAssessedOn,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Latest first") List<Assessment> assessments,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static SkillView of(Skill skill) {
		SkillAssessment latest = skill.latestAssessment().orElse(null);
		Integer current = latest == null ? null : latest.getLevel();
		Integer gap = current == null || skill.getTargetLevel() == null ? null
				: Math.max(0, skill.getTargetLevel() - current);
		return new SkillView(skill.getId(), skill.getName(), skill.getCategory(), skill.getTargetLevel(), current, gap,
				latest == null ? null : latest.getAssessedOn(), skill.getGoalLink().goalId(),
				skill.getGoalLink().nodeId(), skill.getNotes(),
				skill.getAssessments().stream().map(Assessment::of).toList(), skill.getCreatedAt(),
				skill.getUpdatedAt(), skill.getVersion());
	}

	/** A dated self-assessment. */
	@Schema(name = "SkillAssessment")
	public record Assessment(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) int level,
			@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate assessedOn,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
			@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt) {

		static Assessment of(SkillAssessment assessment) {
			return new Assessment(assessment.getId(), assessment.getLevel(), assessment.getAssessedOn(),
					assessment.getNotes(), assessment.getCreatedAt());
		}

	}

}
