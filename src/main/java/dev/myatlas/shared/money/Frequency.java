package dev.myatlas.shared.money;

/** How often a recurring amount occurs (API-CONTRACT §5); {@code CUSTOM} carries an explicit schedule. */
public enum Frequency {
	ONE_TIME, WEEKLY, MONTHLY, QUARTERLY, YEARLY, CUSTOM
}
