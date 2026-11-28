package dev.myatlas.goals.application;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.ProgressPolicy;
import dev.myatlas.shared.time.PlannedDate;
import dev.myatlas.shared.validation.Range;
import dev.myatlas.shared.web.MergePatch;

/**
 * {@code PATCH /goals/{goalId}/nodes/{nodeId}} (merge patch). {@code parentId}/{@code sortOrder} move the node:
 * {@code sortOrder} is the 0-based position among the new siblings.
 */
@Schema(name = "NodePatch")
public class NodePatch extends MergePatch {

	@Size(min = 1, max = 200)
	@Schema(maxLength = 200)
	private String title;

	@Size(max = 2000)
	@Schema(nullable = true, maxLength = 2000)
	private String outcome;

	@Size(max = 2000)
	@Schema(nullable = true, maxLength = 2000)
	private String description;

	private NodeType nodeType;

	private SettableNodeStatus status;

	@Valid
	@Schema(nullable = true)
	private PlannedDate startDate;

	@Valid
	@Schema(nullable = true)
	private PlannedDate dueDate;

	@Min(0)
	@Schema(nullable = true)
	private Integer effortEstimateMinutes;

	@Range(min = "0", minInclusive = false, max = "9999.999", maxScale = 3)
	private BigDecimal progressWeight;

	private ProgressPolicy progressPolicy;

	@Range(min = "0", max = "100", maxScale = 1)
	@Schema(nullable = true)
	private BigDecimal manualProgressPercent;

	@Schema(nullable = true, description = "New parent; null moves the node to the top level")
	private UUID parentId;

	@Min(0)
	@Max(500)
	private Integer sortOrder;

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		mark("title");
		this.title = title;
	}

	public String getOutcome() {
		return outcome;
	}

	public void setOutcome(String outcome) {
		mark("outcome");
		this.outcome = outcome;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		mark("description");
		this.description = description;
	}

	public NodeType getNodeType() {
		return nodeType;
	}

	public void setNodeType(NodeType nodeType) {
		mark("nodeType");
		this.nodeType = nodeType;
	}

	public SettableNodeStatus getStatus() {
		return status;
	}

	public void setStatus(SettableNodeStatus status) {
		mark("status");
		this.status = status;
	}

	public PlannedDate getStartDate() {
		return startDate;
	}

	public void setStartDate(PlannedDate startDate) {
		mark("startDate");
		this.startDate = startDate;
	}

	public PlannedDate getDueDate() {
		return dueDate;
	}

	public void setDueDate(PlannedDate dueDate) {
		mark("dueDate");
		this.dueDate = dueDate;
	}

	public Integer getEffortEstimateMinutes() {
		return effortEstimateMinutes;
	}

	public void setEffortEstimateMinutes(Integer effortEstimateMinutes) {
		mark("effortEstimateMinutes");
		this.effortEstimateMinutes = effortEstimateMinutes;
	}

	public BigDecimal getProgressWeight() {
		return progressWeight;
	}

	public void setProgressWeight(BigDecimal progressWeight) {
		mark("progressWeight");
		this.progressWeight = progressWeight;
	}

	public ProgressPolicy getProgressPolicy() {
		return progressPolicy;
	}

	public void setProgressPolicy(ProgressPolicy progressPolicy) {
		mark("progressPolicy");
		this.progressPolicy = progressPolicy;
	}

	public BigDecimal getManualProgressPercent() {
		return manualProgressPercent;
	}

	public void setManualProgressPercent(BigDecimal manualProgressPercent) {
		mark("manualProgressPercent");
		this.manualProgressPercent = manualProgressPercent;
	}

	public UUID getParentId() {
		return parentId;
	}

	public void setParentId(UUID parentId) {
		mark("parentId");
		this.parentId = parentId;
	}

	public Integer getSortOrder() {
		return sortOrder;
	}

	public void setSortOrder(Integer sortOrder) {
		mark("sortOrder");
		this.sortOrder = sortOrder;
	}

}
