package dev.myatlas.goals.application;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import dev.myatlas.goals.domain.NoteFormat;
import dev.myatlas.shared.web.MergePatch;

/** {@code PATCH /goals/{goalId}/notes/{noteId}} (merge patch). */
@Schema(name = "NotePatch")
public class NotePatch extends MergePatch {

	@Size(min = 1, max = 20000)
	@Pattern(regexp = "(?s).*\\S.*")
	@Schema(maxLength = 20000)
	private String body;

	private NoteFormat format;

	public String getBody() {
		return body;
	}

	public void setBody(String body) {
		mark("body");
		this.body = body;
	}

	public NoteFormat getFormat() {
		return format;
	}

	public void setFormat(NoteFormat format) {
		mark("format");
		this.format = format;
	}

}
