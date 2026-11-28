package dev.myatlas.ikigai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import dev.myatlas.ApiIntegrationTest;

class IkigaiIT extends ApiIntegrationTest {

	@Test
	void listsTheSevenCanonicalAreasWithDefaults() {
		get("/api/v1/ikigai/areas").exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.length()").isEqualTo(7)
			.jsonPath("$[0].key").isEqualTo("CAREER")
			.jsonPath("$[0].label").isEqualTo("Career / Profession")
			.jsonPath("$[0].colorToken").isEqualTo("area-career")
			.jsonPath("$[0].sortOrder").isEqualTo(1)
			.jsonPath("$[0].hidden").isEqualTo(false)
			.jsonPath("$[0].focused").isEqualTo(false)
			.jsonPath("$[0].version").isEqualTo(0)
			.jsonPath("$[6].key").isEqualTo("FAMILY");
		get("/api/v1/ikigai/areas").exchange().expectStatus().isOk();
		Integer rows = jdbc.queryForObject("select count(*) from atlas.ikigai_area where owner_id = ?", Integer.class,
				ownerId());
		assertThat(rows).isEqualTo(7);
	}

	@Test
	void patchRenamesRecoloursReordersHidesAndFocuses() {
		patch("/api/v1/ikigai/areas/HEALTH").header(IF_MATCH, ifMatch(0)).body("""
				{ "label": " Body & mind ", "colorToken": "area-love", "sortOrder": 0, "hidden": true, "focused": true }""")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().valueEquals("ETag", "\"1\"")
			.expectBody()
			.jsonPath("$.label").isEqualTo("Body & mind")
			.jsonPath("$.colorToken").isEqualTo("area-love")
			.jsonPath("$.sortOrder").isEqualTo(0)
			.jsonPath("$.hidden").isEqualTo(true)
			.jsonPath("$.focused").isEqualTo(true);
		get("/api/v1/ikigai/areas").exchange()
			.expectBody().jsonPath("$[0].key").isEqualTo("HEALTH");

		patch("/api/v1/ikigai/areas/HEALTH").header(IF_MATCH, ifMatch(1)).body("""
				{ "label": null, "colorToken": null }""")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.label").isEqualTo("Health")
			.jsonPath("$.colorToken").isEqualTo("area-health");
	}

	@Test
	void patchRequiresIfMatch() {
		patch("/api/v1/ikigai/areas/CAREER").body("{ \"hidden\": true }").exchange()
			.expectStatus().isEqualTo(428);
		patch("/api/v1/ikigai/areas/CAREER").header(IF_MATCH, ifMatch(7)).body("{ \"hidden\": true }").exchange()
			.expectStatus().isEqualTo(412);
	}

	@Test
	void invalidPatchesAreFieldErrors() {
		patch("/api/v1/ikigai/areas/CAREER").header(IF_MATCH, ifMatch(0)).body("""
				{ "label": "   ", "colorToken": "#ff0000", "sortOrder": -1 }""")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody()
			.jsonPath("$.errors[?(@.field == 'label')].code").isEqualTo("Pattern")
			.jsonPath("$.errors[?(@.field == 'colorToken')].code").isEqualTo("Pattern")
			.jsonPath("$.errors[?(@.field == 'sortOrder')].code").isEqualTo("Min");
		patch("/api/v1/ikigai/areas/CAREER").header(IF_MATCH, ifMatch(0)).body("{ \"hidden\": null }")
			.exchange()
			.expectStatus().isBadRequest()
			.expectBody().jsonPath("$.errors[0].code").isEqualTo("NotNull");
	}

	@Test
	void unknownAreaKeyIsRejected() {
		patch("/api/v1/ikigai/areas/SPORT").header(IF_MATCH, ifMatch(0)).body("{ \"hidden\": true }").exchange()
			.expectStatus().is4xxClientError();
	}

}
