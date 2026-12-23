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

/**
 * A loan the owner considers for a {@link PropertyCandidate}, in its currency; part of the candidate, which owns the
 * version. At most one option of a candidate is selected.
 */
@Entity
@Table(name = "property_financing_option")
public class FinancingOption {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private int position;

	@Column(nullable = false)
	private String label;

	@Column(nullable = false)
	private BigDecimal principal;

	@Column(nullable = false)
	private BigDecimal annualInterestPercent;

	@Column(nullable = false)
	private int termMonths;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RepaymentType repayment;

	@Column(nullable = false)
	private boolean selected;

	protected FinancingOption() {
	}

	FinancingOption(UUID id, UUID ownerId) {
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

	public BigDecimal getPrincipal() {
		return principal;
	}

	public BigDecimal getAnnualInterestPercent() {
		return annualInterestPercent;
	}

	public int getTermMonths() {
		return termMonths;
	}

	public RepaymentType getRepayment() {
		return repayment;
	}

	public boolean isSelected() {
		return selected;
	}

	void set(int position, Values values) {
		this.position = position;
		this.label = values.label();
		this.principal = values.principal();
		this.annualInterestPercent = values.annualInterestPercent();
		this.termMonths = values.termMonths();
		this.repayment = values.repayment();
		this.selected = values.selected();
	}

	void deselect() {
		this.selected = false;
	}

	/** The editable state of a financing option; {@code id} is {@code null} for a new option. */
	public record Values(UUID id, String label, BigDecimal principal, BigDecimal annualInterestPercent,
			int termMonths, RepaymentType repayment, boolean selected) {
	}

}
