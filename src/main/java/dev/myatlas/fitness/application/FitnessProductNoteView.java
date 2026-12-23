package dev.myatlas.fitness.application;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.fitness.domain.FitnessCostFrequency;
import dev.myatlas.fitness.domain.FitnessProductKind;
import dev.myatlas.fitness.domain.FitnessProductNote;
import dev.myatlas.fitness.domain.FitnessProductStatus;
import dev.myatlas.shared.money.MoneyJson;

/** A product note; its cost is information only. */
@Schema(name = "FitnessProductNote")
public record FitnessProductNoteView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED) FitnessProductKind kind,
		@Schema(requiredMode = RequiredMode.REQUIRED) FitnessProductStatus status,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) MoneyJson cost,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) FitnessCostFrequency costFrequency,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String note,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static FitnessProductNoteView of(FitnessProductNote product) {
		return new FitnessProductNoteView(product.getId(), product.getName(), product.getKind(), product.getStatus(),
				MoneyJson.of(product.getCost()), product.getCostFrequency(), product.getNote(), product.getCreatedAt(),
				product.getUpdatedAt(), product.getVersion());
	}

}
