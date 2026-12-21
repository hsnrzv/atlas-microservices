package dev.myatlas.finance.application;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import dev.myatlas.finance.domain.ScheduleItem;
import dev.myatlas.shared.money.MoneyJson;

/** A due amount of a {@code CUSTOM} impact. */
@Schema(name = "ScheduleItem")
public record ScheduleItemJson(
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "2027-03-01") @NotNull LocalDate date,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid MoneyJson money) {

	static ScheduleItemJson of(ScheduleItem item) {
		return new ScheduleItemJson(item.getDueDate(), MoneyJson.of(item.getMoney()));
	}

}
