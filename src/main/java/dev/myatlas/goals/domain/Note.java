package dev.myatlas.goals.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.goals.NoteFormat;
import dev.myatlas.shared.Ids;

/** A free-text note on a goal ({@code nodeId} {@code null}) or a node; never written to the change log. */
@Entity
@Table(name = "goal_note")
public class Note {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID goalId;

	@Column(updatable = false)
	private UUID nodeId;

	@Column(nullable = false)
	private String body;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private NoteFormat format;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected Note() {
	}

	public Note(UUID goalId, UUID nodeId, String body, NoteFormat format, Instant now) {
		this.id = Ids.newId();
		this.goalId = goalId;
		this.nodeId = nodeId;
		this.body = body;
		this.format = format;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getGoalId() {
		return goalId;
	}

	public UUID getNodeId() {
		return nodeId;
	}

	public String getBody() {
		return body;
	}

	public NoteFormat getFormat() {
		return format;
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

	public void edit(String body, NoteFormat format, Instant now) {
		this.body = body;
		this.format = format;
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

}
