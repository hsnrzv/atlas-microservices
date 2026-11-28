package dev.myatlas.goals.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.ProgressPolicy;
import dev.myatlas.shared.Ids;
import dev.myatlas.shared.time.DatePrecision;
import dev.myatlas.shared.time.PlannedDate;

/** A node of a goal tree (UI: Waypoint for {@code MILESTONE}/{@code CHECKPOINT}, Step for {@code TASK}). */
@Entity
@Table(name = "goal_node")
public class GoalNode {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID goalId;

	private UUID parentId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private NodeType nodeType;

	@Column(nullable = false)
	private String title;

	private String outcome;

	private String description;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private NodeStatus status;

	private LocalDate startDate;

	@Enumerated(EnumType.STRING)
	private DatePrecision startDatePrecision;

	private LocalDate dueDate;

	@Enumerated(EnumType.STRING)
	private DatePrecision dueDatePrecision;

	private Integer effortEstimateMinutes;

	@Column(nullable = false)
	private BigDecimal progressWeight;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ProgressPolicy progressPolicy;

	private BigDecimal manualProgressPercent;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private UnlockCondition unlockCondition;

	@Column(nullable = false)
	private int sortOrder;

	private Instant completedAt;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected GoalNode() {
	}

	public GoalNode(UUID goalId, UUID parentId, NodeType nodeType, String title, int sortOrder, Instant now) {
		this.id = Ids.newId();
		this.goalId = goalId;
		this.parentId = parentId;
		this.nodeType = nodeType;
		this.title = title;
		this.status = NodeStatus.NOT_STARTED;
		this.progressWeight = BigDecimal.ONE;
		this.progressPolicy = ProgressPolicy.DERIVED;
		this.unlockCondition = UnlockCondition.ALL;
		this.sortOrder = sortOrder;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getGoalId() {
		return goalId;
	}

	public UUID getParentId() {
		return parentId;
	}

	public NodeType getNodeType() {
		return nodeType;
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

	public NodeStatus getStatus() {
		return status;
	}

	public PlannedDate getStartDate() {
		return PlannedDate.ofNullable(startDate, startDatePrecision);
	}

	public PlannedDate getDueDate() {
		return PlannedDate.ofNullable(dueDate, dueDatePrecision);
	}

	public Integer getEffortEstimateMinutes() {
		return effortEstimateMinutes;
	}

	public BigDecimal getProgressWeight() {
		return progressWeight.stripTrailingZeros();
	}

	public ProgressPolicy getProgressPolicy() {
		return progressPolicy;
	}

	public BigDecimal getManualProgressPercent() {
		return manualProgressPercent;
	}

	public UnlockCondition getUnlockCondition() {
		return unlockCondition;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	public Instant getCompletedAt() {
		return completedAt;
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

	public void setNodeType(NodeType nodeType) {
		this.nodeType = nodeType;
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

	public void setStartDate(PlannedDate date) {
		this.startDate = date == null ? null : date.date();
		this.startDatePrecision = date == null ? null : date.precision();
	}

	public void setDueDate(PlannedDate date) {
		this.dueDate = date == null ? null : date.date();
		this.dueDatePrecision = date == null ? null : date.precision();
	}

	public void setEffortEstimateMinutes(Integer minutes) {
		this.effortEstimateMinutes = minutes;
	}

	public void setProgressWeight(BigDecimal weight) {
		this.progressWeight = weight;
	}

	/** Sets the policy; a manual percentage is kept only with the {@code MANUAL} policy. */
	public void setProgress(ProgressPolicy policy, BigDecimal manualPercent) {
		this.progressPolicy = policy;
		this.manualProgressPercent = policy == ProgressPolicy.MANUAL ? manualPercent : null;
	}

	public void setUnlockCondition(UnlockCondition condition) {
		this.unlockCondition = condition;
	}

	/** Places the node under {@code parentId} (same goal, checked by the caller) at {@code sortOrder}. */
	public void place(UUID parentId, int sortOrder) {
		this.parentId = parentId;
		this.sortOrder = sortOrder;
	}

	/** Sets the work status; {@code completedAt} is kept in step ({@code ck_goal_node_completed}). */
	public void changeStatus(NodeStatus next, Instant now) {
		if (next == status) {
			return;
		}
		this.status = next;
		this.completedAt = next == NodeStatus.COMPLETED ? now : null;
		touch(now);
	}

	/** Records a change; increments the version. */
	public void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

}
