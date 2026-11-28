package dev.myatlas.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class MergePatchTest {

	static class Patch extends MergePatch {

		private String title;

		private String outcome;

		public String getTitle() {
			return title;
		}

		public void setTitle(String title) {
			mark("title");
			this.title = title;
		}

		public String getOutcome() {
			return outcome;
		}

		public void setOutcome(String outcome) {
			mark("outcome");
			this.outcome = outcome;
		}

	}

	@Test
	void distinguishesAbsentFromNull() {
		Patch patch = JsonMapper.builder().build().readValue("{\"outcome\":null}", Patch.class);
		assertThat(patch.has("outcome")).isTrue();
		assertThat(patch.getOutcome()).isNull();
		assertThat(patch.has("title")).isFalse();
		assertThat(patch.isEmpty()).isFalse();
		assertThat(new Patch().isEmpty()).isTrue();
	}

}
