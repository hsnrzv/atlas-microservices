package dev.myatlas.capacity.application;

import java.time.DayOfWeek;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import dev.myatlas.capacity.domain.CommitmentRecurrence;
import dev.myatlas.shared.web.MergePatch;

/** {@code PATCH /capacity/commitments/{commitmentId}} (merge patch). */
@Schema(name = "CapacityCommitmentPatch")
public class CommitmentPatch extends MergePatch {

	@Size(min = 1, max = 200)
	@Pattern(regexp = "(?s).*\\S.*")
	@Schema(maxLength = 200)
	private String title;

	private CommitmentRecurrence recurrence;

	@Schema(nullable = true)
	private DayOfWeek dayOfWeek;

	@Min(1)
	@Max(CommitmentService.MAX_WEEK_MINUTES)
	private Integer minutes;

	private LocalDate effectiveFrom;

	@Schema(nullable = true)
	private LocalDate effectiveTo;

	@Size(max = 2000)
	@Schema(nullable = true, maxLength = 2000)
	private String notes;

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		mark("title");
		this.title = title;
	}

	public CommitmentRecurrence getRecurrence() {
		return recurrence;
	}

	public void setRecurrence(CommitmentRecurrence recurrence) {
		mark("recurrence");
		this.recurrence = recurrence;
	}

	public DayOfWeek getDayOfWeek() {
		return dayOfWeek;
	}

	public void setDayOfWeek(DayOfWeek dayOfWeek) {
		mark("dayOfWeek");
		this.dayOfWeek = dayOfWeek;
	}

	public Integer getMinutes() {
		return minutes;
	}

	public void setMinutes(Integer minutes) {
		mark("minutes");
		this.minutes = minutes;
	}

	public LocalDate getEffectiveFrom() {
		return effectiveFrom;
	}

	public void setEffectiveFrom(LocalDate effectiveFrom) {
		mark("effectiveFrom");
		this.effectiveFrom = effectiveFrom;
	}

	public LocalDate getEffectiveTo() {
		return effectiveTo;
	}

	public void setEffectiveTo(LocalDate effectiveTo) {
		mark("effectiveTo");
		this.effectiveTo = effectiveTo;
	}

	public String getNotes() {
		return notes;
	}

	public void setNotes(String notes) {
		mark("notes");
		this.notes = notes;
	}

}
