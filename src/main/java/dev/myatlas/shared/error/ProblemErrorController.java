package dev.myatlas.shared.error;

import java.net.URI;
import java.util.UUID;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Replaces Boot's {@code /error} body with Problem Details for errors raised outside the dispatcher, for example in
 * a servlet filter when the identity provider's discovery document cannot be loaded (API-CONTRACT §4). Like
 * {@link ProblemDetailsAdvice}, the status is kept and the catalogue code added; server errors carry a logged
 * {@code traceId}.
 */
@RestController
class ProblemErrorController implements ErrorController {

	private static final Logger LOG = LoggerFactory.getLogger(ProblemErrorController.class);

	@RequestMapping("${server.error.path:${error.path:/error}}")
	ResponseEntity<ProblemDetail> error(HttpServletRequest request) {
		HttpStatusCode status = (request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer value)
				? HttpStatusCode.valueOf(value) : HttpStatus.INTERNAL_SERVER_ERROR;
		ErrorCode code = ErrorCode.forStatus(status.value());
		HttpStatus known = HttpStatus.resolve(status.value());
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status,
				status.is5xxServerError() ? "An unexpected error occurred."
						: (known != null ? known.getReasonPhrase() : code.title()) + ".");
		problem.setType(code.type());
		problem.setTitle(code.title());
		problem.setProperty("code", code.name());
		if (status.is5xxServerError()) {
			String traceId = UUID.randomUUID().toString();
			LOG.error("Request failed [traceId={}]", traceId, request.getAttribute(RequestDispatcher.ERROR_EXCEPTION));
			problem.setProperty("traceId", traceId);
		}
		if (request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI) instanceof String uri) {
			try {
				problem.setInstance(URI.create(uri));
			}
			catch (IllegalArgumentException ignored) {
				// The raw request URI is not a valid URI reference; omit the optional member.
			}
		}
		return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
	}

}
