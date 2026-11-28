package dev.myatlas.shared.time;

/** How precise a {@link PlannedDate} is (API-CONTRACT §5, PLAN-DATABASE D-3). */
public enum DatePrecision {
	DAY, MONTH, QUARTER, YEAR, APPROXIMATE
}
