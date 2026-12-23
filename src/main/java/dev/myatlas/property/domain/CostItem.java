package dev.myatlas.property.domain;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A cost of a {@link PropertyCandidate} in its currency; part of the candidate, which owns the version. */
@Entity
@Table(name = "property_cost_item")
public class CostItem {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private int position;

	@Column(nullable = false)
	private String label;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CostItemKind kind;

	@Column(nullable = false)
	private BigDecimal amount;

	protected CostItem() {
	}

	CostItem(UUID id, UUID ownerId) {
		this.id = id;
		this.ownerId = ownerId;
	}

	public UUID getId() {
		return id;
	}

	public int getPosition() {
		return position;
	}

	public String getLabel() {
		return label;
	}

	public CostItemKind getKind() {
		return kind;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	void set(int position, Values values) {
		this.position = position;
		this.label = values.label();
		this.kind = values.kind();
		this.amount = values.amount();
	}

	/** The editable state of a cost item; {@code id} is {@code null} for a new item. */
	public record Values(UUID id, String label, CostItemKind kind, BigDecimal amount) {
	}

}
