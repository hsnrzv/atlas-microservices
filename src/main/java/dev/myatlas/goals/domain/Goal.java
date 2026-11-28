package dev.myatlas.goals.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.hibernate.annotations.Formula;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.ProgressPolicy;
import dev.myatlas.shared.Ids;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;
import dev.myatlas.shared.time.DatePrecision;
import dev.myatlas.shared.time.PlannedDate;

/** Goal aggregate root (UI: Destination). Its nodes, dependencies and rewards reference it by id. */
@Entity
@Table(name = "goal")
public class Goal {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String title;

	private String outcome;

	private String description;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private GoalStatus status;

	@Enumerated(EnumType.STRING)
	private GoalStatus statusBeforeArchive;

	@Enumerated(EnumType.STRING)
	private GoalPriority priority;

	/** Sort key of {@code priority} ({@code LOW} &lt; {@code MEDIUM} &lt; {@code HIGH}); read-only. */
	@Formula("case priority when 'LOW' then 1 when 'MEDIUM' then 2 when 'HIGH' then 3 end")
	private Integer priorityRank;

	private LocalDate startDate;

	@Enumerated(EnumType.STRING)
	private DatePrecision startDatePrecision;

	private LocalDate targetDate;

	@Enumerated(EnumType.STRING)
	private DatePrecision targetDatePrecision;

	private Integer expectedWeeklyEffortMinutes;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ProgressPolicy progressPolicy;

	private BigDecimal manualProgressPercent;

	private Instant completedAt;

	private Instant archivedAt;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected Goal() {
	}

	public Goal(UUID ownerId, String title, GoalStatus status, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.title = title;
		this.status = status;
		this.progressPolicy = ProgressPolicy.DERIVED;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public String getTitle() {
		return title;
	}

	public String getOutcome() {
		return outcome;
	}

	public String getDescription() {
		return description;
	}

	public GoalStatus getStatus() {
		return status;
	}

	public GoalPriority getPriority() {
		return priority;
	}

	public PlannedDate getStartDate() {
		return PlannedDate.ofNullable(startDate, startDatePrecision);
	}

	public PlannedDate getTargetDate() {
		return PlannedDate.ofNullable(targetDate, targetDatePrecision);
	}

	public Integer getExpectedWeeklyEffortMinutes() {
		return expectedWeeklyEffortMinutes;
	}

	public ProgressPolicy getProgressPolicy() {
		return progressPolicy;
	}

	public BigDecimal getManualProgressPercent() {
		return manualProgressPercent;
	}

	public Instant getCompletedAt() {
		return completedAt;
	}

	public Instant getArchivedAt() {
		return archivedAt;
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

	public boolean isArchived() {
		return status == GoalStatus.ARCHIVED;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public void setOutcome(String outcome) {
		this.outcome = outcome;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public void setPriority(GoalPriority priority) {
		this.priority = priority;
	}

	public void setStartDate(PlannedDate date) {
		this.startDate = date == null ? null : date.date();
		this.startDatePrecision = date == null ? null : date.precision();
	}

	public void setTargetDate(PlannedDate date) {
		this.targetDate = date == null ? null : date.date();
		this.targetDatePrecision = date == null ? null : date.precision();
	}

	public void setExpectedWeeklyEffortMinutes(Integer minutes) {
		this.expectedWeeklyEffortMinutes = minutes;
	}

	/** Sets the policy; a manual percentage is kept only with the {@code MANUAL} policy. */
	public void setProgress(ProgressPolicy policy, BigDecimal manualPercent) {
		this.progressPolicy = policy;
		this.manualProgressPercent = policy == ProgressPolicy.MANUAL ? manualPercent : null;
	}

	/** Sets {@code DRAFT}, {@code ACTIVE} or {@code PAUSED}; an archived goal must be restored first. */
	public void changeStatus(GoalStatus next) {
		if (isArchived()) {
			throw AtlasException.of(ErrorCode.INVALID_STATUS_TRANSITION, "Restore the archived goal first.");
		}
		this.status = next;
		this.completedAt = null;
	}

	/** {@code false} if the goal was archived already (state-idempotent). */
	public boolean archive(Instant now) {
		if (isArchived()) {
			return false;
		}
		this.statusBeforeArchive = status;
		this.status = GoalStatus.ARCHIVED;
		this.archivedAt = now;
		return true;
	}

	/** Returns to the status before archiving; {@code false} if the goal was not archived. */
	public boolean restore() {
		if (!isArchived()) {
			return false;
		}
		this.status = statusBeforeArchive;
		this.statusBeforeArchive = null;
		this.archivedAt = null;
		return true;
	}

	/** Records a change of the goal or its tree; increments the version (optimistic locking, PLAN-DATABASE §8.2). */
	public void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

}
