package dev.myatlas.relationship.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.OptimisticLock;

import dev.myatlas.shared.Ids;
import dev.myatlas.shared.time.DatePrecision;
import dev.myatlas.shared.time.PlannedDate;

/**
 * A planned change of the owner's living arrangement with the requirements that must be true first. The steps are
 * nodes of the linked goal and the money is finance impacts on that goal; the plan stores neither.
 */
@Entity
@Table(name = "relationship_living_plan")
public class LivingPlan {

	/** At most this many requirements per plan. */
	public static final int MAX_REQUIREMENTS = 50;

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String title;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private LivingArrangement currentArrangement;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private LivingArrangement targetArrangement;

	private LocalDate targetDate;

	@Enumerated(EnumType.STRING)
	private DatePrecision targetDatePrecision;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private LivingPlanStatus status;

	private UUID goalId;

	private UUID nodeId;

	private String notes;

	// edit() always touches the plan, which increments the version once.
	@ElementCollection
	@OptimisticLock(excluded = true)
	@OrderBy("position")
	@CollectionTable(name = "relationship_plan_requirement", joinColumns = @JoinColumn(name = "plan_id"))
	private List<Requirement> requirements = new ArrayList<>();

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected LivingPlan() {
	}

	public LivingPlan(UUID ownerId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.createdAt = now;
		this.updatedAt = now;
		apply(values);
	}

	public UUID getId() {
		return id;
	}

	public String getTitle() {
		return title;
	}

	public LivingArrangement getCurrentArrangement() {
		return currentArrangement;
	}

	public LivingArrangement getTargetArrangement() {
		return targetArrangement;
	}

	public PlannedDate getTargetDate() {
		return PlannedDate.ofNullable(targetDate, targetDatePrecision);
	}

	public LivingPlanStatus getStatus() {
		return status;
	}

	public GoalLink getGoalLink() {
		return new GoalLink(goalId, nodeId);
	}

	public String getNotes() {
		return notes;
	}

	/** The requirements in their order. */
	public List<Requirement.Item> getRequirements() {
		return requirements.stream().map(Requirement::item).toList();
	}

	public int requirementsMet() {
		return (int) requirements.stream().filter(requirement -> requirement.item().met()).count();
	}

	public int requirementsTotal() {
		return requirements.size();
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
		if (values.requirements().size() > MAX_REQUIREMENTS) {
			throw new IllegalArgumentException("At most " + MAX_REQUIREMENTS + " requirements per plan");
		}
		this.title = values.title();
		this.currentArrangement = values.currentArrangement();
		this.targetArrangement = values.targetArrangement();
		this.targetDate = values.targetDate() == null ? null : values.targetDate().date();
		this.targetDatePrecision = values.targetDate() == null ? null : values.targetDate().precision();
		this.status = values.status();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.notes = values.notes();
		List<Requirement.Item> items = values.requirements();
		if (!items.equals(getRequirements())) {
			requirements.clear();
			IntStream.range(0, items.size())
				.forEach(position -> requirements.add(new Requirement(position, ownerId, items.get(position))));
		}
	}

	private void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	/** The editable state of a living plan. */
	public record Values(String title, LivingArrangement currentArrangement, LivingArrangement targetArrangement,
			PlannedDate targetDate, LivingPlanStatus status, GoalLink link, String notes,
			List<Requirement.Item> requirements) {

		public Values {
			requirements = List.copyOf(requirements);
		}

	}

}
