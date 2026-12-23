package dev.myatlas.property.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import dev.myatlas.property.domain.PropertyCandidateStage;
import dev.myatlas.shared.validation.IsoCurrency;

/**
 * {@code POST /property/candidates} and {@code PUT /property/candidates/{propertyCandidateId}} (full replacement).
 * Every amount is a decimal string in {@code currency}; all values are the owner's own assumptions.
 */
@Schema(name = "PropertyCandidateRequest")
public record PropertyCandidateRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 160,
				example = "Two-room flat near the park") @NotBlank @Size(max = 160) String title,
		@Schema(nullable = true, maxLength = 200, example = "Leipzig, Gohlis") @Size(max = 200) String locationLabel,
		@Schema(nullable = true, maxLength = 2000, pattern = PropertyCandidateRequest.URL_PATTERN,
				description = "A listing link the owner entered (http or https); never fetched") @Size(
						max = 2000) @Pattern(regexp = PropertyCandidateRequest.URL_PATTERN) String listingUrl,
		@Schema(nullable = true, description = "Default IDEA") PropertyCandidateStage stage,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "EUR", pattern = "^[A-Z]{3}$",
				description = "ISO 4217 code of every amount of the candidate") @NotNull @IsoCurrency String currency,
		@Schema(nullable = true, example = "240000.00",
				description = "In currency, at most its minor-unit decimals") @DecimalMin("0") BigDecimal purchasePrice,
		@Schema(nullable = true, example = "62.50") @DecimalMin(value = "0",
				inclusive = false) @Digits(integer = 7, fraction = 2) BigDecimal livingAreaSqm,
		@Schema(nullable = true, example = "850.00",
				description = "Cold rent the owner expects per month, in currency") @DecimalMin("0") BigDecimal expectedMonthlyRent,
		@Schema(nullable = true, example = "4.00",
				description = "Share of the year without rent, 0-100") @DecimalMin("0") @DecimalMax("100") @Digits(
						integer = 3, fraction = 2) BigDecimal vacancyPercent,
		@Schema(nullable = true, description = "The date of these assumptions") LocalDate estimateDate,
		@Schema(nullable = true) UUID goalId,
		@Schema(nullable = true, description = "A node of goalId, e.g. the purchase milestone") UUID nodeId,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String notes) {

	static final String URL_PATTERN = "^https?://\\S+$";

}
