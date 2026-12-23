package dev.myatlas.property.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.property.domain.PropertyCandidate;
import dev.myatlas.property.domain.PropertyCandidateStage;

/** A candidate property with the owner's assumptions. */
@Schema(name = "PropertyCandidate")
public record PropertyCandidateView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String locationLabel,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String listingUrl,
		@Schema(requiredMode = RequiredMode.REQUIRED) PropertyCandidateStage stage,
		@Schema(requiredMode = RequiredMode.REQUIRED) String currency,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal purchasePrice,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal livingAreaSqm,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal expectedMonthlyRent,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal vacancyPercent,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate estimateDate,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static PropertyCandidateView of(PropertyCandidate candidate) {
		String currency = candidate.getCurrency();
		return new PropertyCandidateView(candidate.getId(), candidate.getTitle(), candidate.getLocationLabel(),
				candidate.getListingUrl(), candidate.getStage(), currency,
				Decimals.display(candidate.getPurchasePrice(), currency), candidate.getLivingAreaSqm(),
				Decimals.display(candidate.getExpectedMonthlyRent(), currency), candidate.getVacancyPercent(),
				candidate.getEstimateDate(), candidate.getGoalLink().goalId(), candidate.getGoalLink().nodeId(),
				candidate.getNotes(), candidate.getCreatedAt(), candidate.getUpdatedAt(), candidate.getVersion());
	}

}
