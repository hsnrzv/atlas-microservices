package dev.myatlas.goals.application;

import java.math.BigDecimal;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import dev.myatlas.goals.ProgressPolicy;
import dev.myatlas.goals.domain.GoalPriority;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.time.PlannedDate;
import dev.myatlas.shared.validation.Range;
import dev.myatlas.shared.web.MergePatch;

/**
 * {@code PATCH /goals/{goalId}} (merge patch); {@code null} clears an optional field. {@code title}, {@code status},
 * {@code progressPolicy} and {@code primaryAreaKey} cannot be cleared.
 */
@Schema(name = "GoalPatch")
public class GoalPatch extends MergePatch {

	@Size(min = 1, max = 200)
	@Schema(maxLength = 200)
	private String title;

	@Size(max = 2000)
	@Schema(nullable = true, maxLength = 2000)
	private String outcome;

	@Size(max = 2000)
	@Schema(nullable = true, maxLength = 2000)
	private String description;

	private IkigaiAreaKey primaryAreaKey;

	@Size(max = 6)
	@Schema(nullable = true)
	private List<@Valid SecondaryArea> secondaryAreas;

	@Schema(nullable = true)
	private GoalPriority priority;

	private SettableGoalStatus status;

	@Valid
	@Schema(nullable = true)
	private PlannedDate startDate;

	@Valid
	@Schema(nullable = true)
	private PlannedDate targetDate;

	@Min(0)
	@Max(10080)
	@Schema(nullable = true)
	private Integer expectedWeeklyEffortMinutes;

	private ProgressPolicy progressPolicy;

	@Range(min = "0", max = "100", maxScale = 1)
	@Schema(nullable = true)
	private BigDecimal manualProgressPercent;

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

	public IkigaiAreaKey getPrimaryAreaKey() {
		return primaryAreaKey;
	}

	public void setPrimaryAreaKey(IkigaiAreaKey primaryAreaKey) {
		mark("primaryAreaKey");
		this.primaryAreaKey = primaryAreaKey;
	}

	public List<SecondaryArea> getSecondaryAreas() {
		return secondaryAreas;
	}

	public void setSecondaryAreas(List<SecondaryArea> secondaryAreas) {
		mark("secondaryAreas");
		this.secondaryAreas = secondaryAreas;
	}

	public GoalPriority getPriority() {
		return priority;
	}

	public void setPriority(GoalPriority priority) {
		mark("priority");
		this.priority = priority;
	}

	public SettableGoalStatus getStatus() {
		return status;
	}

	public void setStatus(SettableGoalStatus status) {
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

	public PlannedDate getTargetDate() {
		return targetDate;
	}

	public void setTargetDate(PlannedDate targetDate) {
		mark("targetDate");
		this.targetDate = targetDate;
	}

	public Integer getExpectedWeeklyEffortMinutes() {
		return expectedWeeklyEffortMinutes;
	}

	public void setExpectedWeeklyEffortMinutes(Integer expectedWeeklyEffortMinutes) {
		mark("expectedWeeklyEffortMinutes");
		this.expectedWeeklyEffortMinutes = expectedWeeklyEffortMinutes;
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

}
