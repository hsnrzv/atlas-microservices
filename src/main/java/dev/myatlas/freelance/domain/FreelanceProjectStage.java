package dev.myatlas.freelance.domain;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Where a project is in the pipeline, in pipeline order; {@code COMPLETED} and {@code LOST} are closed and carry the
 * closing date.
 */
@Schema(name = "FreelanceProjectStage")
public enum FreelanceProjectStage {

	LEAD, PROPOSED, ACTIVE, PAUSED, COMPLETED, LOST;

	public boolean isClosed() {
		return this == COMPLETED || this == LOST;
	}

}
