package dev.myatlas.property.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.property.domain.CostItem;
import dev.myatlas.property.domain.CostItemKind;
import dev.myatlas.property.domain.FinancingOption;
import dev.myatlas.property.domain.PropertyCandidate;
import dev.myatlas.property.domain.PropertyCandidateStage;
import dev.myatlas.property.domain.RepaymentType;

/** A candidate property with the owner's assumptions, cost items and financing options (in list order). */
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
		@Schema(requiredMode = RequiredMode.REQUIRED) List<PropertyCostItemView> costItems,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<PropertyFinancingOptionView> financingOptions,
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
				candidate.getNotes(),
				candidate.getCostItems().stream().map(item -> PropertyCostItemView.of(item, currency)).toList(),
				candidate.getFinancingOptions()
					.stream()
					.map(option -> PropertyFinancingOptionView.of(option, currency))
					.toList(),
				candidate.getCreatedAt(), candidate.getUpdatedAt(), candidate.getVersion());
	}

	/** A cost item in the candidate's currency. */
	@Schema(name = "PropertyCostItem")
	public record PropertyCostItemView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) String label,
			@Schema(requiredMode = RequiredMode.REQUIRED) CostItemKind kind,
			@Schema(requiredMode = RequiredMode.REQUIRED) BigDecimal amount) {

		static PropertyCostItemView of(CostItem item, String currency) {
			return new PropertyCostItemView(item.getId(), item.getLabel(), item.getKind(),
					Decimals.display(item.getAmount(), currency));
		}

	}

	/** A loan option in the candidate's currency. */
	@Schema(name = "PropertyFinancingOption")
	public record PropertyFinancingOptionView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) String label,
			@Schema(requiredMode = RequiredMode.REQUIRED) BigDecimal principal,
			@Schema(requiredMode = RequiredMode.REQUIRED) BigDecimal annualInterestPercent,
			@Schema(requiredMode = RequiredMode.REQUIRED) int termMonths,
			@Schema(requiredMode = RequiredMode.REQUIRED) RepaymentType repayment,
			@Schema(requiredMode = RequiredMode.REQUIRED) boolean selected) {

		static PropertyFinancingOptionView of(FinancingOption option, String currency) {
			return new PropertyFinancingOptionView(option.getId(), option.getLabel(),
					Decimals.display(option.getPrincipal(), currency), option.getAnnualInterestPercent(),
					option.getTermMonths(), option.getRepayment(), option.isSelected());
		}

	}

}
