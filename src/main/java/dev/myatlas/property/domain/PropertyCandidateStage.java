package dev.myatlas.property.domain;

import io.swagger.v3.oas.annotations.media.Schema;

/** Where the owner is with a candidate; changes are free and never create finance data. */
@Schema(name = "PropertyCandidateStage", enumAsRef = true)
public enum PropertyCandidateStage {

	IDEA, RESEARCHING, VIEWED, OFFER_MADE, PURCHASED, RENTED_OUT, REJECTED

}
