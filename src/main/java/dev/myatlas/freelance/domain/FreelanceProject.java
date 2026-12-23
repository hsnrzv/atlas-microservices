package dev.myatlas.freelance.domain;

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

import org.hibernate.annotations.Formula;
import org.hibernate.annotations.OptimisticLock;

import dev.myatlas.shared.Ids;
import dev.myatlas.shared.money.CurrencyCode;
import dev.myatlas.shared.money.Money;

/** A side-business project in the owner's pipeline. */
@Entity
@Table(name = "freelance_project")
public class FreelanceProject {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String name;

	private String clientLabel;

	private String kind;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private FreelanceProjectStage stage;

	/** Pipeline position of {@link #stage}, for sorting only. */
	@Formula("case stage when 'LEAD' then 0 when 'PROPOSED' then 1 when 'ACTIVE' then 2 when 'PAUSED' then 3 "
			+ "when 'COMPLETED' then 4 else 5 end")
	private int stageOrder;

	private LocalDate closedOn;

	private BigDecimal estimatedValueAmount;

	private String estimatedValueCurrency;

	private LocalDate expectedStart;

	private LocalDate expectedEnd;

	private UUID goalId;

	private UUID nodeId;

	private String notes;

	@ElementCollection
	@OptimisticLock(excluded = true)
	@CollectionTable(name = "freelance_project_income", joinColumns = @JoinColumn(name = "project_id"))
	private Set<FreelanceProjectIncome> incomes = new HashSet<>();

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected FreelanceProject() {
	}

	public FreelanceProject(UUID ownerId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.createdAt = now;
		this.updatedAt = now;
		apply(values);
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

	public String getClientLabel() {
		return clientLabel;
	}

	public String getKind() {
		return kind;
	}

	public FreelanceProjectStage getStage() {
		return stage;
	}

	public LocalDate getClosedOn() {
		return closedOn;
	}

	public Money getEstimatedValue() {
		return estimatedValueAmount == null ? null
				: new Money(estimatedValueAmount, CurrencyCode.of(estimatedValueCurrency));
	}

	public LocalDate getExpectedStart() {
		return expectedStart;
	}

	public LocalDate getExpectedEnd() {
		return expectedEnd;
	}

	public GoalLink getGoalLink() {
		return new GoalLink(goalId, nodeId);
	}

	public String getNotes() {
		return notes;
	}

	/** The linked finance impacts as stored, including links whose impact no longer exists. */
	public Set<UUID> getIncomeImpactIds() {
		return incomes.stream().map(FreelanceProjectIncome::getImpactId).collect(Collectors.toSet());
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

	private void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	private void apply(Values values) {
		this.name = values.name();
		this.clientLabel = values.clientLabel();
		this.kind = values.kind();
		this.stage = values.stage();
		this.closedOn = values.closedOn();
		this.estimatedValueAmount = values.estimatedValue() == null ? null : values.estimatedValue().amount();
		this.estimatedValueCurrency = values.estimatedValue() == null ? null
				: values.estimatedValue().currency().value();
		this.expectedStart = values.expectedStart();
		this.expectedEnd = values.expectedEnd();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.notes = values.notes();
		Set<FreelanceProjectIncome> wanted = values.incomeImpactIds()
			.stream()
			.map(impactId -> new FreelanceProjectIncome(impactId, ownerId))
			.collect(Collectors.toSet());
		incomes.retainAll(wanted);
		incomes.addAll(wanted);
	}

	/** The editable state of a project. */
	public record Values(String name, String clientLabel, String kind, FreelanceProjectStage stage,
			LocalDate closedOn, Money estimatedValue, LocalDate expectedStart, LocalDate expectedEnd, GoalLink link,
			String notes, Set<UUID> incomeImpactIds) {
	}

}
