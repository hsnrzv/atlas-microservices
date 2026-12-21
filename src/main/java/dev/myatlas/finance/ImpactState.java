package dev.myatlas.finance;

/**
 * How certain a goal impact is: {@code PLANNED} and {@code SCENARIO} only count in a selected scenario,
 * {@code COMMITTED} counts in every projection, {@code REALIZED} is part of the actual baseline (and never counted
 * twice).
 */
public enum ImpactState {
	PLANNED, SCENARIO, COMMITTED, REALIZED
}
