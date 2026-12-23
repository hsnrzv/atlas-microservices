package dev.myatlas.property.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.OptimisticLock;

import dev.myatlas.shared.Ids;

/**
 * A property the owner considers, with their own assumptions: price, area, expected rent, vacancy, cost items and
 * financing options, all amounts in {@link #getCurrency() one currency} and dated by the estimate date. The cost
 * items and financing options are part of the candidate and replaced with it. Information only; never part of
 * finance.
 */
@Entity
@Table(name = "property_candidate")
public class PropertyCandidate {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String title;

	private String locationLabel;

	private String listingUrl;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PropertyCandidateStage stage;

	@Column(nullable = false)
	private String currency;

	private BigDecimal purchasePrice;

	private BigDecimal livingAreaSqm;

	private BigDecimal expectedMonthlyRent;

	private BigDecimal vacancyPercent;

	private LocalDate estimateDate;

	private UUID goalId;

	private UUID nodeId;

	private String notes;

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
	@OptimisticLock(excluded = true)
	@JoinColumn(name = "candidate_id", nullable = false, updatable = false)
	@OrderBy("position")
	private List<CostItem> costItems = new ArrayList<>();

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
	@OptimisticLock(excluded = true)
	@JoinColumn(name = "candidate_id", nullable = false, updatable = false)
	@OrderBy("position")
	private List<FinancingOption> financingOptions = new ArrayList<>();

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected PropertyCandidate() {
	}

	public PropertyCandidate(UUID ownerId, Values values, Instant now) {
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

	public String getTitle() {
		return title;
	}

	public String getLocationLabel() {
		return locationLabel;
	}

	public String getListingUrl() {
		return listingUrl;
	}

	public PropertyCandidateStage getStage() {
		return stage;
	}

	public String getCurrency() {
		return currency;
	}

	public BigDecimal getPurchasePrice() {
		return purchasePrice;
	}

	public BigDecimal getLivingAreaSqm() {
		return livingAreaSqm;
	}

	public BigDecimal getExpectedMonthlyRent() {
		return expectedMonthlyRent;
	}

	public BigDecimal getVacancyPercent() {
		return vacancyPercent;
	}

	public LocalDate getEstimateDate() {
		return estimateDate;
	}

	public GoalLink getGoalLink() {
		return new GoalLink(goalId, nodeId);
	}

	public String getNotes() {
		return notes;
	}

	/** In list order. */
	public List<CostItem> getCostItems() {
		return costItems.stream().sorted(Comparator.comparingInt(CostItem::getPosition)).toList();
	}

	/** In list order. */
	public List<FinancingOption> getFinancingOptions() {
		return financingOptions.stream().sorted(Comparator.comparingInt(FinancingOption::getPosition)).toList();
	}

	/** The ids of the cost items, to check the ids of a replacement. */
	public Set<UUID> costItemIds() {
		Set<UUID> ids = new HashSet<>();
		costItems.forEach(item -> ids.add(item.getId()));
		return ids;
	}

	/** The ids of the financing options, to check the ids of a replacement. */
	public Set<UUID> financingOptionIds() {
		Set<UUID> ids = new HashSet<>();
		financingOptions.forEach(option -> ids.add(option.getId()));
		return ids;
	}

	/**
	 * Whether {@link #edit} would move the selection away from the option that is selected now (to another option or
	 * none). The selection is then cleared and flushed first, because the partial unique index
	 * {@code ux_property_financing_option_selected} is checked per row and cannot be deferred.
	 */
	public boolean selectionChanges(Values values) {
		UUID current = financingOptions.stream()
			.filter(FinancingOption::isSelected)
			.map(FinancingOption::getId)
			.findFirst()
			.orElse(null);
		if (current == null) {
			return false;
		}
		return values.financingOptions()
			.stream()
			.noneMatch(option -> option.selected() && current.equals(option.id()));
	}

	/** Deselects every financing option; see {@link #selectionChanges}. */
	public void clearSelection() {
		financingOptions.forEach(FinancingOption::deselect);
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

	/** Marks the candidate as changed, so its version increments once per write. */
	private void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	private void apply(Values values) {
		this.title = values.title();
		this.locationLabel = values.locationLabel();
		this.listingUrl = values.listingUrl();
		this.stage = values.stage();
		this.currency = values.currency();
		this.purchasePrice = values.purchasePrice();
		this.livingAreaSqm = values.livingAreaSqm();
		this.expectedMonthlyRent = values.expectedMonthlyRent();
		this.vacancyPercent = values.vacancyPercent();
		this.estimateDate = values.estimateDate();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.notes = values.notes();
		replace(costItems, values.costItems(), CostItem.Values::id, CostItem::getId,
				(id, owner) -> new CostItem(id, owner), (item, position, value) -> item.set(position, value));
		replace(financingOptions, values.financingOptions(), FinancingOption.Values::id, FinancingOption::getId,
				(id, owner) -> new FinancingOption(id, owner),
				(option, position, value) -> option.set(position, value));
	}

	private interface Setter<T, V> {

		void set(T child, int position, V values);

	}

	/** Updates the children with a listed id, adds those without and removes those left out. */
	private <T, V> void replace(List<T> children, List<V> wanted, Function<V, UUID> idOfValues,
			Function<T, UUID> idOfChild, BiFunction<UUID, UUID, T> factory, Setter<T, V> setter) {
		Map<UUID, T> existing = new HashMap<>();
		children.forEach(child -> existing.put(idOfChild.apply(child), child));
		Set<UUID> kept = new HashSet<>();
		List<T> added = new ArrayList<>();
		for (int i = 0; i < wanted.size(); i++) {
			V values = wanted.get(i);
			UUID id = idOfValues.apply(values);
			T child = id == null ? null : existing.get(id);
			if (child == null) {
				child = factory.apply(Ids.newId(), ownerId);
				added.add(child);
			}
			else {
				kept.add(id);
			}
			setter.set(child, i, values);
		}
		children.removeIf(child -> !kept.contains(idOfChild.apply(child)));
		children.addAll(added);
	}

	/** The editable state of a candidate. */
	public record Values(String title, String locationLabel, String listingUrl, PropertyCandidateStage stage,
			String currency, BigDecimal purchasePrice, BigDecimal livingAreaSqm, BigDecimal expectedMonthlyRent,
			BigDecimal vacancyPercent, LocalDate estimateDate, GoalLink link, String notes,
			List<CostItem.Values> costItems, List<FinancingOption.Values> financingOptions) {

		public Values {
			costItems = List.copyOf(costItems);
			financingOptions = List.copyOf(financingOptions);
		}

	}

}
