package dev.myatlas.finance.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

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

import dev.myatlas.finance.ImpactCategory;
import dev.myatlas.finance.ImpactState;
import dev.myatlas.shared.money.CurrencyCode;
import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.Money;
import dev.myatlas.shared.time.DatePrecision;
import dev.myatlas.shared.time.PlannedDate;

/**
 * A planned money effect of a goal (project-instruction §7.2). The values are validated as a whole by the
 * application service before {@link #update}; the database checks repeat the invariants.
 */
@Entity
@Table(name = "finance_goal_impact")
public class GoalImpact {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false, updatable = false)
	private UUID goalId;

	private UUID nodeId;

	@Column(nullable = false)
	private String title;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ImpactCategory category;

	@Column(nullable = false)
	private BigDecimal amount;

	@Column(nullable = false)
	private String currency;

	private BigDecimal amountLow;

	private BigDecimal amountHigh;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Frequency frequency;

	@Column(nullable = false)
	private LocalDate effectiveFrom;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private DatePrecision effectiveFromPrecision;

	private LocalDate effectiveTo;

	@Enumerated(EnumType.STRING)
	private DatePrecision effectiveToPrecision;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ImpactState state;

	private Instant realizedAt;

	private String notes;

	private String accountCategory;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	// Not part of the version check itself: update() always touches the impact, which increments the version once.
	@ElementCollection
	@OptimisticLock(excluded = true)
	@CollectionTable(name = "finance_goal_impact_schedule_item", joinColumns = @JoinColumn(name = "impact_id"))
	private List<ScheduleItem> schedule = new ArrayList<>();

	protected GoalImpact() {
	}

	public GoalImpact(UUID id, UUID ownerId, UUID goalId, Instant now) {
		this.id = id;
		this.ownerId = ownerId;
		this.goalId = goalId;
		this.createdAt = now;
		this.updatedAt = now;
	}

	/** The editable values, validated together. */
	public record Values(UUID nodeId, String title, ImpactCategory category, Money money, Money low, Money high,
			Frequency frequency, List<ScheduleItem> schedule, PlannedDate effectiveFrom, PlannedDate effectiveTo,
			ImpactState state, String notes, String accountCategory) {
	}

	public Values values() {
		return new Values(nodeId, title, category, getMoney(), money(amountLow), money(amountHigh), frequency,
				getSchedule(), getEffectiveFrom(), getEffectiveTo(), state, notes, accountCategory);
	}

	public void update(Values values, Instant now) {
		this.nodeId = values.nodeId();
		this.title = values.title();
		this.category = values.category();
		this.amount = values.money().amount();
		this.currency = values.money().currency().value();
		this.amountLow = values.low() == null ? null : values.low().amount();
		this.amountHigh = values.high() == null ? null : values.high().amount();
		this.frequency = values.frequency();
		if (!sameSchedule(values.schedule())) {
			this.schedule.clear();
			this.schedule.addAll(values.schedule());
		}
		this.effectiveFrom = values.effectiveFrom().date();
		this.effectiveFromPrecision = values.effectiveFrom().precision();
		this.effectiveTo = values.effectiveTo() == null ? null : values.effectiveTo().date();
		this.effectiveToPrecision = values.effectiveTo() == null ? null : values.effectiveTo().precision();
		this.state = values.state();
		this.notes = values.notes();
		this.accountCategory = values.accountCategory();
		touch(now);
	}

	public void realize(Instant now) {
		this.state = ImpactState.REALIZED;
		this.realizedAt = now;
		touch(now);
	}

	/** The node was deleted from the goal; the impact stays on the goal. */
	public void detachNode(Instant now) {
		this.nodeId = null;
		touch(now);
	}

	private void touch(Instant now) {
		this.updatedAt = updatedAt == null || now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	private boolean sameSchedule(List<ScheduleItem> other) {
		List<ScheduleItem> current = getSchedule();
		if (current.size() != other.size()) {
			return false;
		}
		for (int i = 0; i < current.size(); i++) {
			ScheduleItem a = current.get(i);
			ScheduleItem b = other.get(i);
			if (!a.getDueDate().equals(b.getDueDate()) || a.getMoney().amount().compareTo(b.getMoney().amount()) != 0
					|| !a.getMoney().currency().equals(b.getMoney().currency())) {
				return false;
			}
		}
		return true;
	}

	private Money money(BigDecimal value) {
		return value == null ? null : new Money(value, CurrencyCode.of(currency));
	}

	public UUID getId() {
		return id;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public UUID getGoalId() {
		return goalId;
	}

	public UUID getNodeId() {
		return nodeId;
	}

	public String getTitle() {
		return title;
	}

	public ImpactCategory getCategory() {
		return category;
	}

	public Money getMoney() {
		return new Money(amount, CurrencyCode.of(currency));
	}

	public Money getLow() {
		return money(amountLow);
	}

	public Money getHigh() {
		return money(amountHigh);
	}

	public Frequency getFrequency() {
		return frequency;
	}

	/** By due date. */
	public List<ScheduleItem> getSchedule() {
		return schedule.stream().sorted(Comparator.comparing(ScheduleItem::getDueDate)).toList();
	}

	public PlannedDate getEffectiveFrom() {
		return PlannedDate.of(effectiveFrom, effectiveFromPrecision);
	}

	public PlannedDate getEffectiveTo() {
		return PlannedDate.ofNullable(effectiveTo, effectiveToPrecision);
	}

	public ImpactState getState() {
		return state;
	}

	public Instant getRealizedAt() {
		return realizedAt;
	}

	public String getNotes() {
		return notes;
	}

	public String getAccountCategory() {
		return accountCategory;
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

}
