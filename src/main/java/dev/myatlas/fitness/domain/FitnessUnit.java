package dev.myatlas.fitness.domain;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Units of a fitness metric. Fitness-local on purpose: the shared {@code MeasurementUnit} is not extended. Values are
 * never converted between units.
 */
@Schema(name = "FitnessUnit", enumAsRef = true)
public enum FitnessUnit {

	KG, LB, CM, IN, PERCENT, REPETITIONS, SECONDS, METERS

}
