package dev.myatlas.goals.application;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code POST …/lock-override}: the mandatory reason is recorded in the change log. */
@Schema(name = "LockOverrideRequest")
public record LockOverrideRequest(@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 1000,
		example = "Admission confirmed by e-mail") @NotBlank @Size(max = 1000) String reason) {
}
