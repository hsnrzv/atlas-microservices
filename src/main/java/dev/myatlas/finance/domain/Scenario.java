package dev.myatlas.finance.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.OptimisticLock;

/**
 * A named selection of goal impacts with assumption notes (§7.3 scenario switch). Deleting a selected impact removes
 * it from the scenario in the database without changing the scenario's version.
 */
@Entity
@Table(name = "finance_scenario")
public class Scenario {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String name;

	private String assumptionNotes;

	// update() always touches the scenario, which increments the version once.
	@ElementCollection
	@OptimisticLock(excluded = true)
	@CollectionTable(name = "finance_scenario_impact", joinColumns = @JoinColumn(name = "scenario_id"))
	private Set<ScenarioImpact> impacts = new HashSet<>();

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected Scenario() {
	}

	public Scenario(UUID id, UUID ownerId, Instant now) {
		this.id = id;
		this.ownerId = ownerId;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public void update(String name, String assumptionNotes, Collection<UUID> impactIds, Instant now) {
		this.name = name;
		this.assumptionNotes = assumptionNotes;
		Set<ScenarioImpact> selected = new HashSet<>();
		impactIds.forEach(impactId -> selected.add(new ScenarioImpact(impactId, ownerId)));
		if (!selected.equals(impacts)) {
			impacts.retainAll(selected);
			impacts.addAll(selected);
		}
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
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

	public String getAssumptionNotes() {
		return assumptionNotes;
	}

	/** The selected impact IDs, sorted. */
	public List<UUID> getImpactIds() {
		return impacts.stream().map(ScenarioImpact::getImpactId).sorted().toList();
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
