package dev.myatlas.finance.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * The owner's actual financial baseline (§6.1): one aggregate with a single version, so a {@code PUT} replaces it
 * consistently and realising an impact (BE-6.03) makes a held baseline ETag stale. The row is created on the first
 * write.
 */
@Entity
@Table(name = "finance_baseline")
public class FinanceBaseline {

	@Id
	private UUID ownerId;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
	@JoinColumn(name = "owner_id", nullable = false, updatable = false)
	@OrderBy("sortOrder")
	private List<IncomeSource> incomeSources = new ArrayList<>();

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
	@JoinColumn(name = "owner_id", nullable = false, updatable = false)
	@OrderBy("sortOrder")
	private List<Expense> expenses = new ArrayList<>();

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
	@JoinColumn(name = "owner_id", nullable = false, updatable = false)
	@OrderBy("sortOrder")
	private List<SavingPosition> savingPositions = new ArrayList<>();

	protected FinanceBaseline() {
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public long getVersion() {
		return version == null ? 0 : version;
	}

	/** The live collection (add or remove items, then {@link #touch}); in list order when loaded. */
	public List<IncomeSource> incomeSources() {
		return incomeSources;
	}

	public List<Expense> expenses() {
		return expenses;
	}

	public List<SavingPosition> savingPositions() {
		return savingPositions;
	}

	/** Marks the aggregate as changed, so its version increments even if only items changed. */
	public void touch(Instant now) {
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

}
