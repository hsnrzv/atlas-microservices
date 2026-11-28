package dev.myatlas.shared.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import dev.myatlas.shared.time.PlannedDate;
import dev.myatlas.shared.validation.Range;
import dev.myatlas.shared.web.DecimalStringModule;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

class ProblemDetailsAdviceTest {

	private MockMvc mvc;

	@BeforeEach
	void setUp() {
		JsonMapper mapper = JsonMapper.builder()
			.addModule(new DecimalStringModule())
			.enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
			.addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)
			.build();
		mvc = MockMvcBuilders.standaloneSetup(new TestController())
			.setControllerAdvice(new ProblemDetailsAdvice())
			.setMessageConverters(new JacksonJsonHttpMessageConverter(mapper))
			.build();
	}

	@Test
	void beanValidationErrorsAreFieldViolations() throws Exception {
		post("{\"title\":\" \",\"weight\":\"2\"}").andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.type").value("urn:problem:atlas:validation-failed"))
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.detail").value("2 fields are invalid."))
			.andExpect(jsonPath("$.errors[?(@.field=='title')].code").value("NotBlank"))
			.andExpect(jsonPath("$.errors[?(@.field=='weight')].code").value("Range"));
	}

	@Test
	void nestedValidationErrorsUseTheJsonPath() throws Exception {
		post("{\"title\":\"t\",\"targetDate\":{\"date\":\"2027-01-01\"}}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("targetDate.precision"))
			.andExpect(jsonPath("$.errors[0].code").value("NotNull"));
	}

	@Test
	void invalidEnumIsAValidationError() throws Exception {
		post("{\"title\":\"t\",\"targetDate\":{\"date\":\"2027-01-01\",\"precision\":\"SEASON\"}}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[0].field").value("targetDate.precision"))
			.andExpect(jsonPath("$.errors[0].code").value("InvalidEnum"))
			.andExpect(jsonPath("$.errors[0].message").value("must be one of DAY, MONTH, QUARTER, YEAR, APPROXIMATE"));
	}

	@Test
	void invalidDateIsAValidationError() throws Exception {
		post("{\"title\":\"t\",\"targetDate\":{\"date\":\"2027-13-01\",\"precision\":\"DAY\"}}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("targetDate.date"))
			.andExpect(jsonPath("$.errors[0].code").value("InvalidFormat"));
	}

	@Test
	void unknownPropertiesAreMalformed() throws Exception {
		post("{\"title\":\"t\",\"ownerId\":\"x\"}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
			.andExpect(jsonPath("$.errors[0].field").value("ownerId"))
			.andExpect(jsonPath("$.errors[0].code").value("Unknown"));
	}

	@Test
	void decimalsMustBeStrings() throws Exception {
		post("{\"title\":\"t\",\"weight\":0.5}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
			.andExpect(jsonPath("$.errors[0].field").value("weight"))
			.andExpect(jsonPath("$.errors[0].code").value("InvalidFormat"));
		post("{\"title\":\"t\",\"weight\":\"1e3\"}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[0].code").value("InvalidFormat"));
	}

	@Test
	void unparseableJsonIsMalformedWithoutFieldErrors() throws Exception {
		post("{\"title\":").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
			.andExpect(jsonPath("$.errors").doesNotExist());
	}

	@Test
	void validBodiesPass() throws Exception {
		post("{\"title\":\"t\",\"weight\":\"0.25\",\"targetDate\":{\"date\":\"2027-05-17\",\"precision\":\"MONTH\"}}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.weight").value("0.25"))
			.andExpect(jsonPath("$.targetDate.date").value("2027-05-01"));
	}

	@Test
	void atlasExceptionsUseTheirCodeAndEtag() throws Exception {
		mvc.perform(get("/test/conflict")).andExpect(status().isPreconditionFailed())
			.andExpect(header().string("ETag", "\"7\""))
			.andExpect(jsonPath("$.code").value("VERSION_CONFLICT"))
			.andExpect(jsonPath("$.title").value("Version conflict"))
			.andExpect(jsonPath("$.instance").value("/test/conflict"));
	}

	@Test
	void unexpectedErrorsCarryATraceIdButNoInternals() throws Exception {
		mvc.perform(get("/test/boom")).andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
			.andExpect(jsonPath("$.traceId").isNotEmpty())
			.andExpect(jsonPath("$.detail").value("An unexpected error occurred."));
	}

	@Test
	void pathAndQueryTypeMismatchesAreFieldErrors() throws Exception {
		mvc.perform(get("/test/items/not-a-uuid")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("id"))
			.andExpect(jsonPath("$.errors[0].code").value("InvalidFormat"));
		mvc.perform(get("/test/filter").param("precision", "WEEK")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("precision"))
			.andExpect(jsonPath("$.errors[0].code").value("InvalidEnum"));
		mvc.perform(get("/test/required")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("q"))
			.andExpect(jsonPath("$.errors[0].code").value("NotNull"));
	}

	@Test
	void persistenceAndSecurityExceptionsAreMapped() throws Exception {
		mvc.perform(get("/test/stale")).andExpect(status().isPreconditionFailed())
			.andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
		mvc.perform(get("/test/constraint")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("title"))
			.andExpect(jsonPath("$.errors[0].code").value("NotBlank"));
		mvc.perform(get("/test/unauthenticated")).andExpect(status().isUnauthorized())
			.andExpect(header().string("WWW-Authenticate", "Bearer"))
			.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		mvc.perform(get("/test/forbidden")).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("FORBIDDEN"));
	}

	private org.springframework.test.web.servlet.ResultActions post(String json) throws Exception {
		return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/test/body")
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	record Body(@NotBlank String title, @Range(min = "0", minInclusive = false, max = "1", maxScale = 3) BigDecimal weight,
			@Valid PlannedDate targetDate) {
	}

	record Titled(@NotBlank String title) {
	}

	@RestController
	static class TestController {

		@PostMapping("/test/body")
		Body body(@Valid @RequestBody Body body) {
			return body;
		}

		@GetMapping("/test/conflict")
		void conflict() {
			throw new AtlasException(ErrorCode.VERSION_CONFLICT, "stale", null, "\"7\"");
		}

		@GetMapping("/test/boom")
		void boom() {
			throw new IllegalStateException("secret internals");
		}

		@GetMapping("/test/items/{id}")
		void item(@PathVariable UUID id) {
		}

		@GetMapping("/test/filter")
		void filter(@RequestParam dev.myatlas.shared.time.DatePrecision precision) {
		}

		@GetMapping("/test/required")
		void required(@RequestParam String q) {
		}

		@GetMapping("/test/stale")
		void stale() {
			throw new OptimisticLockingFailureException("stale");
		}

		@GetMapping("/test/constraint")
		void constraint() {
			Set<jakarta.validation.ConstraintViolation<Titled>> violations = Validation.buildDefaultValidatorFactory()
				.getValidator()
				.validate(new Titled(""));
			throw new ConstraintViolationException(violations);
		}

		@GetMapping("/test/unauthenticated")
		void unauthenticated() {
			throw new InsufficientAuthenticationException("none");
		}

		@GetMapping("/test/forbidden")
		void forbidden() {
			throw new AccessDeniedException("no");
		}

	}

}
