package dev.myatlas.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import dev.myatlas.shared.error.AtlasException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class PageRequestsTest {

	private static final Map<String, String> ALLOWED = Map.of("title", "title", "targetDate", "targetDateValue");

	private static final Sort FALLBACK = Sort.by("createdAt").descending();

	@Test
	void defaults() {
		Pageable pageable = PageRequests.of(null, null, null, ALLOWED, FALLBACK);
		assertThat(pageable.getPageNumber()).isZero();
		assertThat(pageable.getPageSize()).isEqualTo(20);
		assertThat(pageable.getSort()).isEqualTo(FALLBACK.and(Sort.by("id")));
	}

	@Test
	void parsesSplitAndJoinedSortTokens() {
		Pageable split = PageRequests.of(1, 50, List.of("targetDate", "desc", "title"), ALLOWED, FALLBACK);
		assertThat(split.getSort()).containsExactly(Sort.Order.desc("targetDateValue"), Sort.Order.asc("title"),
				Sort.Order.asc("id"));
		Pageable joined = PageRequests.of(0, 10, List.of("targetDate,asc", "title,DESC"), ALLOWED, FALLBACK);
		assertThat(joined.getSort()).containsExactly(Sort.Order.asc("targetDateValue"), Sort.Order.desc("title"),
				Sort.Order.asc("id"));
	}

	@Test
	void rejectsInvalidValues() {
		assertThatThrownBy(() -> PageRequests.of(-1, 101, List.of("owner", "asc"), ALLOWED, FALLBACK))
			.isInstanceOfSatisfying(AtlasException.class, ex -> assertThat(ex.errors())
				.extracting(e -> e.field() + ":" + e.code())
				.containsExactly("page:Min", "size:Range", "sort:InvalidEnum", "sort:InvalidFormat"));
		assertThatThrownBy(() -> PageRequests.of(0, 0, null, ALLOWED, FALLBACK)).isInstanceOf(AtlasException.class);
	}

	@Test
	void pageResponseMapsContentAndMetadata() {
		PageResponse<String> page = PageResponse.of(new PageImpl<>(List.of(1, 2), PageRequests.of(0, 2, null, ALLOWED,
				FALLBACK), 5), String::valueOf);
		assertThat(page.content()).containsExactly("1", "2");
		assertThat(page.page()).isEqualTo(new PageResponse.PageMetadata(2, 0, 5, 3));
	}

}
