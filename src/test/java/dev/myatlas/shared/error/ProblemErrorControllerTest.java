package dev.myatlas.shared.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;

import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.jwt.JwtDecoderInitializationException;

class ProblemErrorControllerTest {

	private final ProblemErrorController controller = new ProblemErrorController();

	@Test
	void filterFailuresBecomeInternalErrorsWithATraceId() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/error");
		request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 500);
		request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, "/api/v1/goals");
		request.setAttribute(RequestDispatcher.ERROR_EXCEPTION,
				new JwtDecoderInitializationException("Failed to lazily resolve the supplied JwtDecoder instance",
						new IllegalArgumentException("discovery failed")));

		ResponseEntity<ProblemDetail> response = controller.error(request);

		assertThat(response.getStatusCode().value()).isEqualTo(500);
		assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
		ProblemDetail problem = response.getBody();
		assertThat(problem).isNotNull();
		assertThat(problem.getType()).isEqualTo(ErrorCode.INTERNAL_ERROR.type());
		assertThat(problem.getDetail()).isEqualTo("An unexpected error occurred.");
		assertThat(problem.getInstance()).isEqualTo(URI.create("/api/v1/goals"));
		assertThat(problem.getProperties()).containsEntry("code", "INTERNAL_ERROR").containsKey("traceId");
	}

	@Test
	void clientErrorsKeepTheirStatusAndGetTheCatalogueCode() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/error");
		request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 413);
		request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, "/api/v1/goals");

		ResponseEntity<ProblemDetail> response = controller.error(request);

		assertThat(response.getStatusCode().value()).isEqualTo(413);
		ProblemDetail problem = response.getBody();
		assertThat(problem).isNotNull();
		assertThat(problem.getStatus()).isEqualTo(413);
		assertThat(problem.getDetail()).isEqualTo("Content Too Large.");
		assertThat(problem.getProperties()).containsEntry("code", "MALFORMED_REQUEST").doesNotContainKey("traceId");
	}

	@Test
	void directCallsWithoutAnErrorAreInternalErrors() {
		ResponseEntity<ProblemDetail> response = controller.error(new MockHttpServletRequest("GET", "/error"));

		assertThat(response.getStatusCode().value()).isEqualTo(500);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().getInstance()).isNull();
	}

}
