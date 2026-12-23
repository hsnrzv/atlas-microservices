package dev.myatlas.hobbies.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import dev.myatlas.shared.Ids;

/** A dated self-assessment of a hobby on the 1 (beginner) to 5 (expert) scale; immutable. */
@Entity
@Table(name = "hobby_level_assessment")
public class HobbyLevelAssessment {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false, updatable = false)
	private LocalDate assessedOn;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false, updatable = false)
	private int level;

	@Column(updatable = false)
	private String note;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false, updatable = false)
	private Instant updatedAt;

	protected HobbyLevelAssessment() {
	}

	HobbyLevelAssessment(UUID ownerId, int level, LocalDate assessedOn, String note, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.level = level;
		this.assessedOn = assessedOn;
		this.note = note;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public int getLevel() {
		return level;
	}

	public LocalDate getAssessedOn() {
		return assessedOn;
	}

	public String getNote() {
		return note;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
