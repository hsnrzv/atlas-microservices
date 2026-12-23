package dev.myatlas.career.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.OptimisticLock;

import dev.myatlas.shared.Ids;
import dev.myatlas.shared.money.CurrencyCode;
import dev.myatlas.shared.money.Money;
import dev.myatlas.shared.time.DatePrecision;
import dev.myatlas.shared.time.PlannedDate;

/**
 * A book, course, article, video, certification, practice project or other learning item, with the link, provider,
 * cost estimate and prerequisites the owner entered and the skills it builds.
 */
@Entity
@Table(name = "career_learning_item")
public class LearningItem {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private LearningItemKind kind;

	@Column(nullable = false)
	private String title;

	private String provider;

	private String url;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private LearningItemStatus status;

	private UUID goalId;

	private UUID nodeId;

	private LocalDate targetDate;

	@Enumerated(EnumType.STRING)
	private DatePrecision targetDatePrecision;

	private LocalDate completedOn;

	private BigDecimal costAmount;

	private String costCurrency;

	private String prerequisites;

	private String notes;

	// edit() always touches the item, which increments the version once.
	@ElementCollection
	@OptimisticLock(excluded = true)
	@CollectionTable(name = "career_learning_item_skill", joinColumns = @JoinColumn(name = "item_id"))
	private Set<LearningItemSkill> skills = new HashSet<>();

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected LearningItem() {
	}

	public LearningItem(UUID ownerId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.createdAt = now;
		this.updatedAt = now;
		apply(values);
	}

	public UUID getId() {
		return id;
	}

	public LearningItemKind getKind() {
		return kind;
	}

	public String getTitle() {
		return title;
	}

	public String getProvider() {
		return provider;
	}

	public String getUrl() {
		return url;
	}

	public LearningItemStatus getStatus() {
		return status;
	}

	public GoalLink getGoalLink() {
		return new GoalLink(goalId, nodeId);
	}

	public PlannedDate getTargetDate() {
		return PlannedDate.ofNullable(targetDate, targetDatePrecision);
	}

	public LocalDate getCompletedOn() {
		return completedOn;
	}

	public Money getCost() {
		return costAmount == null ? null : new Money(costAmount, CurrencyCode.of(costCurrency));
	}

	public String getPrerequisites() {
		return prerequisites;
	}

	public String getNotes() {
		return notes;
	}

	public Set<UUID> getSkillIds() {
		return skills.stream().map(LearningItemSkill::getSkillId).collect(Collectors.toSet());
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

	public Values values() {
		return new Values(kind, title, provider, url, status, getGoalLink(), getTargetDate(), completedOn, getCost(),
				prerequisites, notes, getSkillIds());
	}

	public void edit(Values values, Instant now) {
		apply(values);
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	/** Clears the goal (and node) link when the goal is deleted. */
	public void detachGoal(Instant now) {
		Values current = values();
		edit(new Values(kind, title, provider, url, status, GoalLink.NONE, current.targetDate(), completedOn,
				current.cost(), prerequisites, notes, current.skillIds()), now);
	}

	/** Clears the node link when the node is deleted; the goal link stays. */
	public void detachNode(Instant now) {
		Values current = values();
		edit(new Values(kind, title, provider, url, status, new GoalLink(goalId, null), current.targetDate(),
				completedOn, current.cost(), prerequisites, notes, current.skillIds()), now);
	}

	private void apply(Values values) {
		this.kind = values.kind();
		this.title = values.title();
		this.provider = values.provider();
		this.url = values.url();
		this.status = values.status();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.targetDate = values.targetDate() == null ? null : values.targetDate().date();
		this.targetDatePrecision = values.targetDate() == null ? null : values.targetDate().precision();
		this.completedOn = values.completedOn();
		this.costAmount = values.cost() == null ? null : values.cost().amount();
		this.costCurrency = values.cost() == null ? null : values.cost().currency().value();
		this.prerequisites = values.prerequisites();
		this.notes = values.notes();
		Set<LearningItemSkill> wanted = values.skillIds()
			.stream()
			.map(skillId -> new LearningItemSkill(skillId, ownerId))
			.collect(Collectors.toSet());
		skills.retainAll(wanted);
		skills.addAll(wanted);
	}

	/** The editable state of a learning item. */
	public record Values(LearningItemKind kind, String title, String provider, String url, LearningItemStatus status,
			GoalLink link, PlannedDate targetDate, LocalDate completedOn, Money cost, String prerequisites,
			String notes, Set<UUID> skillIds) {

		public Values {
			skillIds = Set.copyOf(skillIds);
		}

	}

}
