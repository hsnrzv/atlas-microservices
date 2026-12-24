package dev.myatlas.shared.security;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ReturnToTest {

	@ParameterizedTest
	@ValueSource(strings = { "/", "/goals", "/goals/7?tab=open", "/goals#top", "/api-docs-page", "/apiary",
			"/finance/%E2%82%AC" })
	void aRelativeSpaPathIsKept(String path) {
		assertThat(ReturnTo.sanitize(path)).isEqualTo(path);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "https://evil.example/", "//evil.example/", "/\\evil.example", "\\\\evil.example",
			"javascript:alert(1)", "goals", "/api", "/api/v1/profile", "/api?x", "/api#x", "/a b", "/a\tb",
			"/a\nb", "/a\u00a0b", "/a\u2028b", "/%zz%", "/a^b" })
	void anythingElseBecomesTheStart(String returnTo) {
		assertThat(ReturnTo.sanitize(returnTo)).isEqualTo("/");
	}

	@ParameterizedTest
	@ValueSource(ints = { 512, 513 })
	void longPathsAreCapped(int length) {
		String path = "/" + "a".repeat(length - 1);

		assertThat(ReturnTo.sanitize(path)).isEqualTo((length <= ReturnTo.MAX_LENGTH) ? path : "/");
	}

}
