package dev.myatlas.finance;

import dev.myatlas.shared.money.Frequency;

/** The frequencies of actual baseline items: {@link Frequency} without {@code CUSTOM} schedules. */
public enum BaselineFrequency {

	ONE_TIME, WEEKLY, MONTHLY, QUARTERLY, YEARLY;

	public Frequency toFrequency() {
		return Frequency.valueOf(name());
	}

	/** The baseline frequency of a goal impact's frequency, or {@code null} for {@code CUSTOM}. */
	public static BaselineFrequency of(Frequency frequency) {
		return frequency == Frequency.CUSTOM ? null : valueOf(frequency.name());
	}

}
