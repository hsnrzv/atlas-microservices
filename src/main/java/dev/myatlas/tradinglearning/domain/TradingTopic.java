package dev.myatlas.tradinglearning.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import dev.myatlas.shared.Ids;

/** A trading topic the owner studies, with one current self-assessed level (1–5, no history). */
@Entity
@Table(name = "trading_topic")
public class TradingTopic {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private TradingTopicArea area;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private TradingTopicStatus status;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer selfAssessedLevel;

	private UUID goalId;

	private UUID nodeId;

	private String notes;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected TradingTopic() {
	}

	public TradingTopic(UUID ownerId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.createdAt = now;
		this.updatedAt = now;
		apply(values);
	}

	public UUID getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public TradingTopicArea getArea() {
		return area;
	}

	public TradingTopicStatus getStatus() {
		return status;
	}

	public Integer getSelfAssessedLevel() {
		return selfAssessedLevel;
	}

	public GoalLink getGoalLink() {
		return new GoalLink(goalId, nodeId);
	}

	public String getNotes() {
		return notes;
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

	/** Clears the goal (and node) link when the goal is deleted. */
	public void detachGoal(Instant now) {
		edit(new Values(name, area, status, selfAssessedLevel, GoalLink.NONE, notes), now);
	}

	/** Clears the node link when the node is deleted; the goal link stays. */
	public void detachNode(Instant now) {
		edit(new Values(name, area, status, selfAssessedLevel, new GoalLink(goalId, null), notes), now);
	}

	private void apply(Values values) {
		this.name = values.name();
		this.area = values.area();
		this.status = values.status();
		this.selfAssessedLevel = values.selfAssessedLevel();
		this.goalId = values.link().goalId();
		this.nodeId = values.link().nodeId();
		this.notes = values.notes();
	}

	/** The editable state of a topic. */
	public record Values(String name, TradingTopicArea area, TradingTopicStatus status, Integer selfAssessedLevel,
			GoalLink link, String notes) {
	}

}
