package dev.myatlas.goals.application;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.domain.Note;
import dev.myatlas.goals.domain.NoteFormat;

/** A note on a goal ({@code nodeId: null}) or node (FQ-9). */
@Schema(name = "GoalNote")
public record NoteView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED) String body,
		@Schema(requiredMode = RequiredMode.REQUIRED) NoteFormat format,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static NoteView of(Note note) {
		return new NoteView(note.getId(), note.getGoalId(), note.getNodeId(), note.getBody(), note.getFormat(),
				note.getCreatedAt(), note.getUpdatedAt(), note.getVersion());
	}

}
