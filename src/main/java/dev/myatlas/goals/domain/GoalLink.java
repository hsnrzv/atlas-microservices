package dev.myatlas.goals.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.shared.Ids;

/** A typed link between two goals of the same owner. */
@Entity
@Table(name = "goal_link")
public class GoalLink {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false, updatable = false)
	private UUID sourceGoalId;

	@Column(nullable = false, updatable = false)
	private UUID targetGoalId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private LinkType linkType;

	private String description;

	private LocalDate effectiveFrom;

	private LocalDate effectiveTo;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected GoalLink() {
	}

	public GoalLink(UUID ownerId, UUID sourceGoalId, UUID targetGoalId, LinkType linkType, String description,
			LocalDate effectiveFrom, LocalDate effectiveTo, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.sourceGoalId = sourceGoalId;
		this.targetGoalId = targetGoalId;
		this.linkType = linkType;
		this.description = description;
		this.effectiveFrom = effectiveFrom;
		this.effectiveTo = effectiveTo;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getSourceGoalId() {
		return sourceGoalId;
	}

	public UUID getTargetGoalId() {
		return targetGoalId;
	}

	public LinkType getLinkType() {
		return linkType;
	}

	public String getDescription() {
		return description;
	}

	public LocalDate getEffectiveFrom() {
		return effectiveFrom;
	}

	public LocalDate getEffectiveTo() {
		return effectiveTo;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public long getVersion() {
		return version == null ? 0 : version;
	}

}
