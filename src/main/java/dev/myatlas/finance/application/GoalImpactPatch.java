package dev.myatlas.finance.application;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import dev.myatlas.finance.ImpactCategory;
import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.MoneyJson;
import dev.myatlas.shared.time.PlannedDate;
import dev.myatlas.shared.web.MergePatch;

/** {@code PATCH /finance/goal-impacts/{impactId}} (merge patch); the result is validated as a whole. */
@Schema(name = "GoalImpactPatch")
public class GoalImpactPatch extends MergePatch {

	private UUID nodeId;

	@Size(max = 200)
	@Pattern(regexp = "(?s).*\\S.*")
	@Schema(maxLength = 200)
	private String title;

	private ImpactCategory category;

	@Valid
	private MoneyJson money;

	@Valid
	private MoneyRangeJson confidence;

	private Frequency frequency;

	@Size(max = GoalImpactRules.MAX_SCHEDULE_ITEMS)
	private List<@Valid @NotNull ScheduleItemJson> schedule;

	@Valid
	private PlannedDate effectiveFrom;

	@Valid
	private PlannedDate effectiveTo;

	private SettableImpactState state;

	@Size(max = 2000)
	@Schema(maxLength = 2000)
	private String notes;

	@Size(max = 40)
	@Schema(maxLength = 40, description = GoalImpactRules.ACCOUNT_CATEGORY)
	private String accountCategory;

	public UUID getNodeId() {
		return nodeId;
	}

	public void setNodeId(UUID nodeId) {
		mark("nodeId");
		this.nodeId = nodeId;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		mark("title");
		this.title = title;
	}

	public ImpactCategory getCategory() {
		return category;
	}

	public void setCategory(ImpactCategory category) {
		mark("category");
		this.category = category;
	}

	public MoneyJson getMoney() {
		return money;
	}

	public void setMoney(MoneyJson money) {
		mark("money");
		this.money = money;
	}

	public MoneyRangeJson getConfidence() {
		return confidence;
	}

	public void setConfidence(MoneyRangeJson confidence) {
		mark("confidence");
		this.confidence = confidence;
	}

	public Frequency getFrequency() {
		return frequency;
	}

	public void setFrequency(Frequency frequency) {
		mark("frequency");
		this.frequency = frequency;
	}

	public List<ScheduleItemJson> getSchedule() {
		return schedule;
	}

	public void setSchedule(List<ScheduleItemJson> schedule) {
		mark("schedule");
		this.schedule = schedule;
	}

	public PlannedDate getEffectiveFrom() {
		return effectiveFrom;
	}

	public void setEffectiveFrom(PlannedDate effectiveFrom) {
		mark("effectiveFrom");
		this.effectiveFrom = effectiveFrom;
	}

	public PlannedDate getEffectiveTo() {
		return effectiveTo;
	}

	public void setEffectiveTo(PlannedDate effectiveTo) {
		mark("effectiveTo");
		this.effectiveTo = effectiveTo;
	}

	public SettableImpactState getState() {
		return state;
	}

	public void setState(SettableImpactState state) {
		mark("state");
		this.state = state;
	}

	public String getNotes() {
		return notes;
	}

	public void setNotes(String notes) {
		mark("notes");
		this.notes = notes;
	}

	public String getAccountCategory() {
		return accountCategory;
	}

	public void setAccountCategory(String accountCategory) {
		mark("accountCategory");
		this.accountCategory = accountCategory;
	}

}
