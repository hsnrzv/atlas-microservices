package dev.myatlas;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps the committed OpenAPI snapshot {@code docs/api/openapi.json} (BE-3.05, API-CONTRACT §11) equal to the
 * document the application serves. The generated file is also written to {@code target/openapi/openapi.json} (CI
 * artifact). After an intended API change, refresh the snapshot with {@code ./mvnw verify -Dopenapi.update=true}.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
class OpenApiSnapshotIT {

	static final Path SNAPSHOT = Path.of("docs/api/openapi.json");

	static final Path GENERATED = Path.of("target/openapi/openapi.json");

	private static final JsonMapper MAPPER = JsonMapper.builder()
		.enable(SerializationFeature.INDENT_OUTPUT)
		.enable(JsonNodeFeature.WRITE_PROPERTIES_SORTED)
		.build();

	private static final Pattern SCHEMA_REF = Pattern.compile("\"#/components/schemas/([^\"]+)\"");

	@Autowired
	private RestTestClient http;

	@Test
	void committedSnapshotMatchesTheServedDocument() throws IOException {
		String generated = normalise(served());
		Files.createDirectories(GENERATED.getParent());
		Files.writeString(GENERATED, generated);
		if (Boolean.getBoolean("openapi.update")) {
			Files.createDirectories(SNAPSHOT.getParent());
			Files.writeString(SNAPSHOT, generated);
		}
		assertThat(Files.exists(SNAPSHOT)).as("%s exists; create it with -Dopenapi.update=true", SNAPSHOT).isTrue();
		assertThat(Files.readString(SNAPSHOT))
			.as("docs/api/openapi.json is outdated; run ./mvnw verify -Dopenapi.update=true and review the diff")
			.isEqualTo(generated);
	}

	@Test
	void everySchemaReferenceResolves() {
		String served = served();
		JsonNode schemas = MAPPER.readTree(served).path("components").path("schemas");
		Set<String> missing = new TreeSet<>();
		Matcher refs = SCHEMA_REF.matcher(served);
		while (refs.find()) {
			if (!schemas.has(refs.group(1))) {
				missing.add(refs.group(1));
			}
		}
		assertThat(missing).as("$ref targets missing from components.schemas").isEmpty();
	}

	private String served() {
		byte[] body = http.get().uri("/v3/api-docs").exchange()
			.expectStatus().isOk()
			.expectBody().returnResult().getResponseBody();
		return new String(body, StandardCharsets.UTF_8);
	}

	static String normalise(String json) {
		JsonNode tree = MAPPER.readTree(json);
		return MAPPER.writeValueAsString(tree).replace("\r\n", "\n") + "\n";
	}

}
