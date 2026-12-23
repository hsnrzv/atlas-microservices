package dev.myatlas.career.domain;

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

/** A dated self-assessment of a skill on the 1 (beginner) to 5 (expert) scale; immutable. */
@Entity
@Table(name = "career_skill_assessment")
public class SkillAssessment {

	@Id
	private UUID id;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false, updatable = false)
	private int level;

	@Column(nullable = false, updatable = false)
	private LocalDate assessedOn;

	@Column(updatable = false)
	private String notes;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected SkillAssessment() {
	}

	SkillAssessment(int level, LocalDate assessedOn, String notes, Instant now) {
		this.id = Ids.newId();
		this.level = level;
		this.assessedOn = assessedOn;
		this.notes = notes;
		this.createdAt = now;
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

	public String getNotes() {
		return notes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
