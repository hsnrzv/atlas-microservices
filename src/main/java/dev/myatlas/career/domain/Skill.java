package dev.myatlas.career.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import dev.myatlas.shared.Ids;

/**
 * A skill or competency with an optional self-assessed target level (1–5) and its assessment history. The current
 * level is the latest assessment (by date, then by entry); it is derived, never stored.
 */
@Entity
@Table(name = "career_skill")
public class Skill {

	/** Latest first: by assessment date, then by when it was entered. */
	public static final Comparator<SkillAssessment> LATEST_FIRST = Comparator
		.comparing(SkillAssessment::getAssessedOn)
		.thenComparing(SkillAssessment::getCreatedAt)
		.thenComparing(SkillAssessment::getId)
		.reversed();

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String name;

	private String category;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer targetLevel;

	private UUID goalId;

	private UUID nodeId;

	private String notes;

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
	@JoinColumn(name = "skill_id", nullable = false, updatable = false)
	private List<SkillAssessment> assessments = new ArrayList<>();

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected Skill() {
	}

	public Skill(UUID ownerId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		apply(values);
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public String getName() {
		return name;
	}

	public String getCategory() {
		return category;
	}

	public Integer getTargetLevel() {
		return targetLevel;
	}

	public GoalLink getGoalLink() {
		return new GoalLink(goalId, nodeId);
	}

	public String getNotes() {
		return notes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public long getVersion() {
		return version == null ? 0 : version;
	}

	/** The assessment history, latest first. */
	public List<SkillAssessment> getAssessments() {
		return assessments.stream().sorted(LATEST_FIRST).toList();
	}

	/** The latest assessment, if any; its level is the current level. */
	public Optional<SkillAssessment> latestAssessment() {
		return assessments.stream().min(LATEST_FIRST);
	}

	public int assessmentCount() {
		return assessments.size();
	}

	public Values values() {
		return new Values(name, category, targetLevel, getGoalLink(), notes);
	}

	public void edit(Values values, Instant now) {
		apply(values);
		touch(now);
	}

	public SkillAssessment assess(int level, LocalDate assessedOn, String notes, Instant now) {
		SkillAssessment assessment = new SkillAssessment(level, assessedOn, notes, now);
		assessments.add(assessment);
		touch(now);
		return assessment;
	}

	/** Removes the assessment; {@code false} if the skill has no such assessment. */
	public boolean removeAssessment(UUID assessmentId, Instant now) {
		boolean removed = assessments.removeIf(assessment -> assessment.getId().equals(assessmentId));
		if (removed) {
			touch(now);
		}
		return removed;
	}

	/** Clears the goal (and node) link when the goal is deleted. */
	public void detachGoal(Instant now) {
		this.goalId = null;
		this.nodeId = null;
		touch(now);
	}

	/** Clears the node link when the node is deleted; the goal link stays. */
	public void detachNode(Instant now) {
		this.nodeId = null;
		touch(now);
	}

	private void apply(Values values) {
		this.name = values.name();
		this.category = values.category();
		this.targetLevel = values.targetLevel();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.notes = values.notes();
	}

	private void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	/** The editable state of a skill. */
	public record Values(String name, String category, Integer targetLevel, GoalLink link, String notes) {
	}

}
