package dev.myatlas.capacity.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import dev.myatlas.capacity.AvailabilityMode;
import dev.myatlas.shared.Ids;

/**
 * Available time from {@code effectiveFrom} on, until the next entry: a weekly total ({@code WEEKLY_TOTAL}) or
 * minutes for each of the seven weekdays ({@code PER_WEEKDAY}). Immutable; a replace writes new entries.
 */
@Entity
@Table(name = "capacity_weekly_availability")
public class WeeklyAvailability {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false, updatable = false)
	private LocalDate effectiveFrom;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private AvailabilityMode mode;

	@Column(updatable = false)
	private Integer totalMinutes;

	@Column(updatable = false)
	private Integer mondayMinutes;

	@Column(updatable = false)
	private Integer tuesdayMinutes;

	@Column(updatable = false)
	private Integer wednesdayMinutes;

	@Column(updatable = false)
	private Integer thursdayMinutes;

	@Column(updatable = false)
	private Integer fridayMinutes;

	@Column(updatable = false)
	private Integer saturdayMinutes;

	@Column(updatable = false)
	private Integer sundayMinutes;

	protected WeeklyAvailability() {
	}

	/** {@code weekdayMinutes} for {@code PER_WEEKDAY} (all seven days), {@code totalMinutes} otherwise. */
	public WeeklyAvailability(UUID ownerId, LocalDate effectiveFrom, AvailabilityMode mode, Integer totalMinutes,
			Map<DayOfWeek, Integer> weekdayMinutes) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.effectiveFrom = effectiveFrom;
		this.mode = mode;
		if (mode == AvailabilityMode.WEEKLY_TOTAL) {
			this.totalMinutes = totalMinutes;
		}
		else {
			this.mondayMinutes = weekdayMinutes.get(DayOfWeek.MONDAY);
			this.tuesdayMinutes = weekdayMinutes.get(DayOfWeek.TUESDAY);
			this.wednesdayMinutes = weekdayMinutes.get(DayOfWeek.WEDNESDAY);
			this.thursdayMinutes = weekdayMinutes.get(DayOfWeek.THURSDAY);
			this.fridayMinutes = weekdayMinutes.get(DayOfWeek.FRIDAY);
			this.saturdayMinutes = weekdayMinutes.get(DayOfWeek.SATURDAY);
			this.sundayMinutes = weekdayMinutes.get(DayOfWeek.SUNDAY);
		}
	}

	public UUID getId() {
		return id;
	}

	public LocalDate getEffectiveFrom() {
		return effectiveFrom;
	}

	public AvailabilityMode getMode() {
		return mode;
	}

	public Integer getTotalMinutes() {
		return totalMinutes;
	}

	/** Minutes per weekday, Monday first, or {@code null} for {@code WEEKLY_TOTAL}. */
	public Map<DayOfWeek, Integer> getWeekdayMinutes() {
		if (mode != AvailabilityMode.PER_WEEKDAY) {
			return null;
		}
		Map<DayOfWeek, Integer> minutes = new EnumMap<>(DayOfWeek.class);
		minutes.put(DayOfWeek.MONDAY, mondayMinutes);
		minutes.put(DayOfWeek.TUESDAY, tuesdayMinutes);
		minutes.put(DayOfWeek.WEDNESDAY, wednesdayMinutes);
		minutes.put(DayOfWeek.THURSDAY, thursdayMinutes);
		minutes.put(DayOfWeek.FRIDAY, fridayMinutes);
		minutes.put(DayOfWeek.SATURDAY, saturdayMinutes);
		minutes.put(DayOfWeek.SUNDAY, sundayMinutes);
		return minutes;
	}

	/** The available minutes of a whole week: the total, or the sum of the seven days. */
	public int weeklyMinutes() {
		if (mode == AvailabilityMode.WEEKLY_TOTAL) {
			return totalMinutes;
		}
		return getWeekdayMinutes().values().stream().mapToInt(Integer::intValue).sum();
	}

}
