package dev.myatlas.profile.domain;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import dev.myatlas.profile.Height;
import dev.myatlas.profile.LengthUnit;
import dev.myatlas.profile.MassUnit;
import dev.myatlas.profile.PersonalContext;
import dev.myatlas.profile.RelationshipStatus;
import dev.myatlas.profile.Weight;

/** Row of {@code profile_personal_context}; absent when the owner shared nothing. */
@Entity
@Table(name = "profile_personal_context")
public class StoredPersonalContext {

	@Id
	private UUID ownerId;

	private BigDecimal heightValue;

	@Enumerated(EnumType.STRING)
	private LengthUnit heightUnit;

	private BigDecimal weightValue;

	@Enumerated(EnumType.STRING)
	private MassUnit weightUnit;

	@Enumerated(EnumType.STRING)
	private RelationshipStatus relationshipStatus;

	protected StoredPersonalContext() {
	}

	public StoredPersonalContext(UUID ownerId, PersonalContext context) {
		this.ownerId = ownerId;
		replace(context);
	}

	public final void replace(PersonalContext context) {
		this.heightValue = context.height() == null ? null : context.height().value();
		this.heightUnit = context.height() == null ? null : context.height().unit();
		this.weightValue = context.weight() == null ? null : context.weight().value();
		this.weightUnit = context.weight() == null ? null : context.weight().unit();
		this.relationshipStatus = context.relationshipStatus();
	}

	public PersonalContext toPersonalContext() {
		return new PersonalContext(heightValue == null ? null : new Height(heightValue.stripTrailingZeros(), heightUnit),
				weightValue == null ? null : new Weight(weightValue.stripTrailingZeros(), weightUnit),
				relationshipStatus);
	}

}
