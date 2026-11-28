package dev.myatlas.goals.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import dev.myatlas.goals.domain.NoteFormat;

/** {@code POST /goals/{goalId}/notes}: a goal note, or a node note with {@code nodeId} (FQ-9). */
@Schema(name = "NoteCreateRequest")
public record NoteCreateRequest(@Schema(nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 20000) @NotBlank @Size(max = 20000) String body,
		@Schema(nullable = true, description = "Default PLAIN") NoteFormat format) {
}
