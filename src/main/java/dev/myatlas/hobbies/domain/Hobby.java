package dev.myatlas.hobbies.domain;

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
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import dev.myatlas.shared.Ids;

/**
 * A hobby the owner practises and wants to improve: priority (1 highest to 5), status, desired outcome, an optional
 * target level (1–5) and cadence target (sessions per week), free-text time windows, an optional goal/node link and
 * the history of self-assessed levels. The current level is the latest assessment (by date, then by entry); it is
 * derived, never stored.
 */
@Entity
@Table(name = "hobby")
public class Hobby {

	/** Latest first: by assessment date, then by when it was entered. */
	public static final Comparator<HobbyLevelAssessment> LATEST_FIRST = Comparator
		.comparing(HobbyLevelAssessment::getAssessedOn)
		.thenComparing(HobbyLevelAssessment::getCreatedAt)
		.thenComparing(HobbyLevelAssessment::getId)
		.reversed();

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String name;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private int priority;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private HobbyStatus status;

	private String desiredOutcome;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer targetLevel;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer targetSessionsPerWeek;

	private String timeWindows;

	private UUID goalId;

	private UUID nodeId;

	private String notes;

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
	@JoinColumn(name = "hobby_id", nullable = false, updatable = false)
	private List<HobbyLevelAssessment> assessments = new ArrayList<>();

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected Hobby() {
	}

	public Hobby(UUID ownerId, Values values, Instant now) {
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

	public int getPriority() {
		return priority;
	}

	public HobbyStatus getStatus() {
		return status;
	}

	public String getDesiredOutcome() {
		return desiredOutcome;
	}

	public Integer getTargetLevel() {
		return targetLevel;
	}

	public Integer getTargetSessionsPerWeek() {
		return targetSessionsPerWeek;
	}

	public String getTimeWindows() {
		return timeWindows;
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
	public List<HobbyLevelAssessment> getAssessments() {
		return assessments.stream().sorted(LATEST_FIRST).toList();
	}

	/** The latest assessment, if any; its level is the current level. */
	public Optional<HobbyLevelAssessment> latestAssessment() {
		return assessments.stream().min(LATEST_FIRST);
	}

	/** {@code targetLevel - currentLevel} (negative above the target); {@code null} unless both are known. */
	public Integer levelGap() {
		return latestAssessment().map(latest -> targetLevel == null ? null : targetLevel - latest.getLevel())
			.orElse(null);
	}

	public int assessmentCount() {
		return assessments.size();
	}

	public HobbyLevelAssessment assess(int level, LocalDate assessedOn, String note, Instant now) {
		HobbyLevelAssessment assessment = new HobbyLevelAssessment(ownerId, level, assessedOn, note, now);
		assessments.add(assessment);
		touch(now);
		return assessment;
	}

	/** Removes the assessment; {@code false} if the hobby has no such assessment. */
	public boolean removeAssessment(UUID assessmentId, Instant now) {
		boolean removed = assessments.removeIf(assessment -> assessment.getId().equals(assessmentId));
		if (removed) {
			touch(now);
		}
		return removed;
	}

	public void edit(Values values, Instant now) {
		apply(values);
		touch(now);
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
		this.priority = values.priority();
		this.status = values.status();
		this.desiredOutcome = values.desiredOutcome();
		this.targetLevel = values.targetLevel();
		this.targetSessionsPerWeek = values.targetSessionsPerWeek();
		this.timeWindows = values.timeWindows();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.notes = values.notes();
	}

	private void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	/** The editable state of a hobby. */
	public record Values(String name, int priority, HobbyStatus status, String desiredOutcome, Integer targetLevel,
			Integer targetSessionsPerWeek, String timeWindows, GoalLink link, String notes) {
	}

}
