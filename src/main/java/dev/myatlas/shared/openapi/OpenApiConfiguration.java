package dev.myatlas.shared.openapi;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.JsonSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The OpenAPI 3.1 document at {@code /v3/api-docs} (API-CONTRACT §11): decimals as strings, bearer security,
 * and the Problem Details responses every operation can return. The committed snapshot is
 * {@code docs/api/openapi.json} ({@code OpenApiSnapshotIT}).
 */
@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

	static final String PROBLEM = "Problem";

	static final String BEARER = "bearerAuth";

	static {
		SpringDocUtils.getConfig()
			.replaceWithSchema(BigDecimal.class,
					new StringSchema().pattern("^-?\\d{1,13}(\\.\\d{1,4})?$")
						.description("Decimal in plain notation, sent as a JSON string")
						.example("1250.00"));
	}

	@Bean
	OpenAPI atlasOpenApi() {
		return new OpenAPI()
			.info(new Info().title("Atlas API")
				.version("v1")
				.description("Atlas backend REST API. Conventions: docs/architecture/API-CONTRACT.md.")
				.license(new License().name("Proprietary")))
			.servers(List.of(new Server().url("/")))
			.components(new Components().addSecuritySchemes(BEARER,
					new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
			.addSecurityItem(new SecurityRequirement().addList(BEARER));
	}

	/**
	 * Adds the Problem Details responses to every operation (API-CONTRACT §3, §4, §7). The {@code Problem} schema is
	 * registered here, next to its references: springdoc drops schemas from the base document that no operation
	 * references yet.
	 */
	@Bean
	OpenApiCustomizer problemResponses() {
		return openApi -> {
			if (openApi.getPaths() == null) {
				return;
			}
			if (openApi.getComponents() == null) {
				openApi.setComponents(new Components());
			}
			openApi.getComponents().addSchemas(PROBLEM, problemSchema());
			openApi.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) -> {
				ApiResponses responses = operation.getResponses();
				add(responses, "400", "Malformed request or validation failed");
				add(responses, "401", "Authentication required");
				if (path.contains("{")) {
					add(responses, "404", "Resource not found");
				}
				if (hasHeader(operation, "If-Match")) {
					add(responses, "412", "Stale If-Match (VERSION_CONFLICT); the current ETag is returned");
					add(responses, "428", "Missing If-Match (PRECONDITION_REQUIRED)");
				}
				if (method != io.swagger.v3.oas.models.PathItem.HttpMethod.GET) {
					add(responses, "409", "Conflict with the current state");
					add(responses, "422", "Business rule violated");
				}
				add(responses, "500", "Unexpected error (INTERNAL_ERROR, with traceId)");
			}));
		};
	}

	/**
	 * springdoc renders a nullable reference as {@code $ref} next to {@code type: "null"}, which OpenAPI 3.1 reads
	 * as "both at once"; rewrites it to {@code anyOf: [{$ref}, {type: "null"}]} so generated clients get
	 * {@code T | null}.
	 */
	@Bean
	OpenApiCustomizer nullableReferences() {
		return openApi -> {
			if (openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
				return;
			}
			openApi.getComponents().getSchemas().values().forEach(OpenApiConfiguration::rewriteNullableReferences);
		};
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	static void rewriteNullableReferences(Schema<?> schema) {
		Map<String, Schema> properties = schema.getProperties();
		if (properties == null) {
			return;
		}
		properties.replaceAll((name, property) -> isNullableReference(property) ? nullableReference(property)
				: property);
	}

	static boolean isNullableReference(Schema<?> schema) {
		if (schema.get$ref() == null) {
			return false;
		}
		return "null".equals(schema.getType()) || (schema.getTypes() != null && schema.getTypes().contains("null"))
				|| Boolean.TRUE.equals(schema.getNullable());
	}

	@SuppressWarnings("rawtypes")
	static Schema<?> nullableReference(Schema<?> schema) {
		Schema<?> reference = new JsonSchema().$ref(schema.get$ref());
		Schema<?> nullType = new JsonSchema().types(Set.of("null"));
		return new JsonSchema().anyOf(List.<Schema>of(reference, nullType)).description(schema.getDescription());
	}

	private static boolean hasHeader(Operation operation, String name) {
		List<Parameter> parameters = operation.getParameters();
		return parameters != null && parameters.stream()
			.anyMatch(parameter -> "header".equals(parameter.getIn()) && name.equalsIgnoreCase(parameter.getName()));
	}

	private static void add(ApiResponses responses, String status, String description) {
		if (responses.containsKey(status)) {
			return;
		}
		responses.addApiResponse(status, new ApiResponse().description(description)
			.content(new Content().addMediaType("application/problem+json",
					new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM)))));
	}

	@SuppressWarnings("rawtypes")
	private static Schema<?> problemSchema() {
		Schema<?> fieldError = new ObjectSchema()
			.properties(new LinkedHashMap<>(Map.<String, Schema>of("field", new StringSchema(), "code", new StringSchema(), "message",
					new StringSchema())))
			.required(List.of("field", "code", "message"));
		return new ObjectSchema().description("RFC 9457 Problem Details with Atlas extension members")
			.properties(new LinkedHashMap<>(Map.<String, Schema>of("type", new StringSchema().format("uri-reference"), "title",
					new StringSchema(), "status", new IntegerSchema(), "detail", new StringSchema(), "instance",
					new StringSchema().format("uri-reference"), "code",
					new StringSchema().description("Stable error code (API-CONTRACT §4)"), "errors",
					new ArraySchema().items(fieldError), "traceId",
					new StringSchema().description("Correlation ID, only on 5xx"))))
			.required(List.of("type", "title", "status", "code"));
	}

}
