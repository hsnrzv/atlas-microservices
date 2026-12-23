package dev.myatlas.fitness.domain;

/** Which way the owner wants a metric to move; {@code MAINTAIN} has no "reached" state. */
public enum FitnessMetricDirection {

	INCREASE, DECREASE, MAINTAIN

}
