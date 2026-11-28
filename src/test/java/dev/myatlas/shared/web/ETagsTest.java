package dev.myatlas.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;
import org.junit.jupiter.api.Test;

class ETagsTest {

	@Test
	void formatsAStrongEtag() {
		assertThat(ETags.of(3)).isEqualTo("\"3\"");
	}

	@Test
	void missingIfMatchIsPreconditionRequired() {
		assertThatThrownBy(() -> ETags.requireMatch(null, 1)).isInstanceOfSatisfying(AtlasException.class,
				ex -> assertThat(ex.code()).isEqualTo(ErrorCode.PRECONDITION_REQUIRED));
		assertThatThrownBy(() -> ETags.requireMatch(" ", 1)).isInstanceOf(AtlasException.class);
	}

	@Test
	void staleIfMatchIsAVersionConflictWithTheCurrentEtag() {
		assertThatThrownBy(() -> ETags.requireMatch("\"1\"", 2)).isInstanceOfSatisfying(AtlasException.class, ex -> {
			assertThat(ex.code()).isEqualTo(ErrorCode.VERSION_CONFLICT);
			assertThat(ex.etag()).isEqualTo("\"2\"");
		});
		assertThatThrownBy(() -> ETags.requireMatch("W/\"2\"", 2)).isInstanceOf(AtlasException.class);
	}

	@Test
	void matchingListsAndWildcardPass() {
		assertThatNoException().isThrownBy(() -> ETags.requireMatch("\"2\"", 2));
		assertThatNoException().isThrownBy(() -> ETags.requireMatch("\"1\", \"2\"", 2));
		assertThatNoException().isThrownBy(() -> ETags.requireMatch("*", 9));
	}

}
