package dev.myatlas.fitness.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.shared.Ids;
import dev.myatlas.shared.money.CurrencyCode;
import dev.myatlas.shared.money.Money;

/**
 * A supplement, piece of equipment or nutrition product the owner notes, with an optional cost. The cost is
 * information only and never reaches finance (O-4).
 */
@Entity
@Table(name = "fitness_product_note")
public class FitnessProductNote {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private FitnessProductKind kind;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private FitnessProductStatus status;

	private BigDecimal costAmount;

	private String costCurrency;

	@Enumerated(EnumType.STRING)
	private FitnessCostFrequency costFrequency;

	private String note;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected FitnessProductNote() {
	}

	public FitnessProductNote(UUID ownerId, Values values, Instant now) {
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

	public FitnessProductKind getKind() {
		return kind;
	}

	public FitnessProductStatus getStatus() {
		return status;
	}

	public Money getCost() {
		return costAmount == null ? null : new Money(costAmount, CurrencyCode.of(costCurrency));
	}

	public FitnessCostFrequency getCostFrequency() {
		return costFrequency;
	}

	public String getNote() {
		return note;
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
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	private void apply(Values values) {
		this.name = values.name();
		this.kind = values.kind();
		this.status = values.status();
		this.costAmount = values.cost() == null ? null : values.cost().amount();
		this.costCurrency = values.cost() == null ? null : values.cost().currency().value();
		this.costFrequency = values.costFrequency();
		this.note = values.note();
	}

	/** The editable state of a product note; {@code costFrequency} is set exactly when there is a cost. */
	public record Values(String name, FitnessProductKind kind, FitnessProductStatus status, Money cost,
			FitnessCostFrequency costFrequency, String note) {
	}

}
