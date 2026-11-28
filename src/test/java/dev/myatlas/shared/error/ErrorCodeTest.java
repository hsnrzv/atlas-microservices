package dev.myatlas.shared.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ErrorCodeTest {

	@Test
	void typeIsAKebabCaseUrn() {
		assertThat(ErrorCode.GOAL_TOO_LARGE.type()).hasToString("urn:problem:atlas:goal-too-large");
	}

	@Test
	void frameworkStatusesMapToCatalogueCodes() {
		assertThat(ErrorCode.forStatus(400)).isEqualTo(ErrorCode.MALFORMED_REQUEST);
		assertThat(ErrorCode.forStatus(401)).isEqualTo(ErrorCode.UNAUTHENTICATED);
		assertThat(ErrorCode.forStatus(403)).isEqualTo(ErrorCode.FORBIDDEN);
		assertThat(ErrorCode.forStatus(404)).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
		assertThat(ErrorCode.forStatus(405)).isEqualTo(ErrorCode.METHOD_NOT_ALLOWED);
		assertThat(ErrorCode.forStatus(406)).isEqualTo(ErrorCode.NOT_ACCEPTABLE);
		assertThat(ErrorCode.forStatus(409)).isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATED);
		assertThat(ErrorCode.forStatus(412)).isEqualTo(ErrorCode.VERSION_CONFLICT);
		assertThat(ErrorCode.forStatus(415)).isEqualTo(ErrorCode.UNSUPPORTED_MEDIA_TYPE);
		assertThat(ErrorCode.forStatus(422)).isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATED);
		assertThat(ErrorCode.forStatus(428)).isEqualTo(ErrorCode.PRECONDITION_REQUIRED);
		assertThat(ErrorCode.forStatus(503)).isEqualTo(ErrorCode.INTERNAL_ERROR);
		assertThat(ErrorCode.forStatus(418)).isEqualTo(ErrorCode.MALFORMED_REQUEST);
	}

	@Test
	void exceptionFactories() {
		assertThat(AtlasException.notFound("Goal").getMessage()).isEqualTo("Goal not found.");
		assertThat(AtlasException.validation("title", "NotBlank", "m").getMessage()).isEqualTo("1 field is invalid.");
		assertThat(AtlasException.rule("x").code()).isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATED);
		assertThat(FieldViolation.of("date", "NotNull", "m").prefixed("payload").field()).isEqualTo("payload.date");
		assertThat(FieldViolation.of("", "NotNull", "m").prefixed("payload").field()).isEqualTo("payload");
	}

}
