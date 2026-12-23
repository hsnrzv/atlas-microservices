package dev.myatlas.relationship.domain;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A requirement of a {@link LivingPlan} at its position; the owner column backs the composite foreign key to the
 * plan.
 */
@Embeddable
public class Requirement {

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private int position;

	@Column(nullable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private String text;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RequirementCategory category;

	@Column(nullable = false)
	private boolean met;

	protected Requirement() {
	}

	Requirement(int position, UUID ownerId, Item item) {
		this.position = position;
		this.ownerId = ownerId;
		this.text = item.text();
		this.category = item.category();
		this.met = item.met();
	}

	public int getPosition() {
		return position;
	}

	public Item item() {
		return new Item(text, category, met);
	}

	/** The editable state of a requirement. */
	public record Item(String text, RequirementCategory category, boolean met) {
	}

}
